package ru.pogosian.kazik.payments

import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.aResponse
import com.github.tomakehurst.wiremock.client.WireMock.get
import com.github.tomakehurst.wiremock.client.WireMock.post
import com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo
import com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig
import com.github.tomakehurst.wiremock.stubbing.Scenario
import kotlinx.coroutines.runBlocking
import org.apache.kafka.clients.producer.ProducerConfig
import org.apache.kafka.common.serialization.StringSerializer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.kafka.core.DefaultKafkaProducerFactory
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistrar
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.testcontainers.kafka.KafkaContainer
import ru.pogosian.kazik.common.business.Rub
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.common.infrastructure.outbox.OutboxRelay
import ru.pogosian.kazik.common.infrastructure.outbox.OutboxRelayProperties
import ru.pogosian.kazik.common.infrastructure.outbox.OutboxRepository
import ru.pogosian.kazik.common.testing.KazikTestContainers
import ru.pogosian.kazik.common.testing.adminJwt
import ru.pogosian.kazik.common.testing.idempotencyKey
import ru.pogosian.kazik.common.testing.newUser
import ru.pogosian.kazik.common.testing.readTopic
import ru.pogosian.kazik.common.testing.userJwt
import ru.pogosian.kazik.contracts.events.PAYMENT_SUCCEEDED_TOPIC
import ru.pogosian.kazik.contracts.events.PaymentSucceededEvent
import ru.pogosian.kazik.payments.business.exceptions.PaymentInstrumentRequiredException
import ru.pogosian.kazik.payments.business.exceptions.PaymentProviderNotConfiguredException
import ru.pogosian.kazik.payments.business.payments.PaymentMethod
import ru.pogosian.kazik.payments.business.providers.PaymentProviderRegistry
import ru.pogosian.kazik.payments.business.providers.ProviderPaymentRequest
import ru.pogosian.kazik.payments.business.services.PaymentReconciliationService
import tools.jackson.databind.ObjectMapper
import java.sql.Timestamp
import java.time.Clock
import java.time.Instant
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val MERCHANT_ACCOUNT = "22222222-2222-4222-8222-222222222222"
private const val PAYMENTS_PATH = "/api/partner/payments"
private const val ENTRIES_PATH = "/api/partner/entries"

@TestConfiguration(proxyBeanMethods = false)
class ZBankStubConfiguration {
    @Bean(destroyMethod = "stop")
    fun zBank(): WireMockServer = WireMockServer(wireMockConfig().dynamicPort()).apply { start() }

    @Bean
    fun zBankUrl(zBank: WireMockServer): DynamicPropertyRegistrar = DynamicPropertyRegistrar { it.add("kazik.payments.zbank.base-url") { zBank.baseUrl() } }
}

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(KazikTestContainers::class, ZBankStubConfiguration::class)
class PaymentsIntegrationTest(
    private val mockMvc: MockMvc,
    private val zBank: WireMockServer,
    private val jdbcTemplate: JdbcTemplate,
    private val objectMapper: ObjectMapper,
    private val outboxRelay: OutboxRelay,
    private val outboxRepository: OutboxRepository,
    private val kafka: KafkaContainer,
    private val clock: Clock,
    private val paymentReconciliationService: PaymentReconciliationService,
    private val providers: PaymentProviderRegistry,
) {
    @BeforeEach
    fun resetBank() {
        zBank.resetAll()
    }

    private fun operation(status: String, errorCode: String?, amount: Int = 500, id: String = UUID.randomUUID().toString()) =
        """{"id":"$id","kind":"PAYMENT","status":"$status","amountKopecks":${amount * 100},
           "sourceAccountId":null,"destinationAccountId":${if (status == "SUCCEEDED") "\"$MERCHANT_ACCOUNT\"" else "null"},
           "itemId":null,"errorCode":${errorCode?.let { "\"$it\"" }},"createdAt":"2026-10-28T12:00:00Z"}"""

    private fun stubBank(httpStatus: Int, body: String) {
        zBank.stubFor(
            post(urlEqualTo(PAYMENTS_PATH)).willReturn(aResponse().withStatus(httpStatus).withHeader("Content-Type", "application/json").withBody(body)),
        )
    }

    private fun stubStatement(vararg entries: String) {
        zBank.stubFor(
            get(
                urlPathEqualTo(ENTRIES_PATH),
            ).willReturn(aResponse().withHeader("Content-Type", "application/json").withBody(entries.joinToString(",", "[", "]"))),
        )
    }

    private fun entry(operationId: String, amount: Int, at: Instant) =
        """{"id":"${UUID.randomUUID()}","amountKopecks":${amount * 100},"balanceAfterKopecks":0,"kind":"PAYMENT","reference":"$operationId","createdAt":"$at"}"""

    private fun lostTopUp(user: UserId, amount: Int, createdAt: Instant): UUID {
        val key = idempotencyKey()
        zBank.stubFor(post(urlEqualTo(PAYMENTS_PATH)).willReturn(aResponse().withStatus(503)))
        createTopUp(user, key, amount).andExpect { status { isServiceUnavailable() } }
        return paymentIdOf(user, key).also { jdbcTemplate.update("UPDATE payments SET created_at = ? WHERE id = ?", Timestamp.from(createdAt), it) }
    }

    private fun statusOf(paymentId: UUID): String = jdbcTemplate.queryForObject("SELECT status FROM payments WHERE id = ?", String::class.java, paymentId)!!

    private fun createTopUp(user: UserId, key: String, amount: Int = 500, card: String = "4000000000000002") = mockMvc.post("/api/v1/payments/top-ups") {
        with(userJwt(user))
        header("Idempotency-Key", key)
        contentType = MediaType.APPLICATION_JSON
        content = """{"amount": $amount, "card": {"number": "$card", "expiryMonth": 10, "expiryYear": 2029, "cvv": "007"}}"""
    }

    private fun paymentIdOf(user: UserId, key: String): UUID =
        jdbcTemplate.queryForObject("SELECT id FROM payments WHERE user_id = ? AND idempotency_key = ?", UUID::class.java, user.value, key)!!

    private fun outboxRows(paymentId: UUID): List<Map<String, Any?>> =
        jdbcTemplate.queryForList("SELECT attempts, published_at, last_error FROM outbox_events WHERE aggregate_id = ?", paymentId)

    private fun publishOutbox() = runBlocking {
        repeat(5) { outboxRelay.runOnce() }
    }

    @Test
    fun successfulTopUpGoesThroughOutboxToKafkaOnce() {
        val user = newUser()
        val key = idempotencyKey()
        stubBank(200, operation("SUCCEEDED", null))

        createTopUp(user, key).andExpect {
            status { isCreated() }
            jsonPath("$.status") { value("SUCCEEDED") }
        }
        createTopUp(user, key).andExpect { status { isCreated() } }
        val paymentId = paymentIdOf(user, key)

        assertEquals(1, outboxRows(paymentId).size)
        assertEquals(null, outboxRows(paymentId).single()["published_at"])

        publishOutbox()

        assertNotNull(outboxRows(paymentId).single()["published_at"])
        val records = readTopic(kafka.bootstrapServers, PAYMENT_SUCCEEDED_TOPIC) { records -> records.any { it.key() == paymentId.toString() } }
        val ours = records.filter { it.key() == paymentId.toString() }
        assertEquals(1, ours.size)
        val event = objectMapper.readValue(ours.single().value(), PaymentSucceededEvent::class.java)
        assertEquals(user.value, event.userId)
        assertEquals("WALLET_TOP_UP", event.purpose)
        assertEquals(50_000, event.amountKopecks)
        assertNotNull(ours.single().headers().lastHeader("eventId"))
    }

    @Test
    fun transientBankFailureIsRetriedInsideOneRequest() {
        val user = newUser()
        zBank.stubFor(
            post(urlEqualTo(PAYMENTS_PATH)).inScenario("flaky").whenScenarioStateIs(Scenario.STARTED)
                .willReturn(aResponse().withStatus(503).withBody("busy")).willSetStateTo("recovered"),
        )
        zBank.stubFor(
            post(urlEqualTo(PAYMENTS_PATH)).inScenario("flaky").whenScenarioStateIs("recovered")
                .willReturn(aResponse().withStatus(200).withHeader("Content-Type", "application/json").withBody(operation("SUCCEEDED", null))),
        )

        createTopUp(user, idempotencyKey()).andExpect {
            status { isCreated() }
            jsonPath("$.status") { value("SUCCEEDED") }
        }
        zBank.verify(2, postRequestedFor(urlEqualTo(PAYMENTS_PATH)))
    }

    @Test
    fun bankTimeoutAfterAllRetriesGives503AndNoEvent() {
        val user = newUser()
        val key = idempotencyKey()
        zBank.stubFor(post(urlEqualTo(PAYMENTS_PATH)).willReturn(aResponse().withStatus(200).withFixedDelay(1500).withBody(operation("SUCCEEDED", null))))

        createTopUp(user, key).andExpect {
            status { isServiceUnavailable() }
            jsonPath("$.code") { value("PAYMENT_PROVIDER_UNAVAILABLE") }
        }

        zBank.verify(3, postRequestedFor(urlEqualTo(PAYMENTS_PATH)))
        assertTrue(outboxRows(paymentIdOf(user, key)).isEmpty())
    }

    @Test
    fun declinedCardGives422AndNoEvent() {
        val user = newUser()
        val key = idempotencyKey()
        stubBank(422, operation("DECLINED", "INSUFFICIENT_FUNDS"))

        createTopUp(user, key).andExpect {
            status { isUnprocessableContent() }
            jsonPath("$.code") { value("CARD_INSUFFICIENT_FUNDS") }
        }

        zBank.verify(1, postRequestedFor(urlEqualTo(PAYMENTS_PATH)))
        assertTrue(outboxRows(paymentIdOf(user, key)).isEmpty())
    }

    @Test
    fun eventStaysInOutboxWhileKafkaIsUnavailable() = runBlocking {
        val user = newUser()
        val key = idempotencyKey()
        stubBank(200, operation("SUCCEEDED", null))
        createTopUp(user, key).andExpect { status { isCreated() } }
        val paymentId = paymentIdOf(user, key)

        val deadBroker = DefaultKafkaProducerFactory<String, String>(
            mapOf(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG to "localhost:1",
                ProducerConfig.MAX_BLOCK_MS_CONFIG to 500,
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG to StringSerializer::class.java,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG to StringSerializer::class.java,
            ),
        )
        val brokenRelay = OutboxRelay(
            outboxRepository,
            KafkaTemplate(deadBroker),
            OutboxRelayProperties(false, 1.seconds, 500, 30.seconds, 700.milliseconds, 1.minutes, 1.seconds),
            clock,
        )
        try {
            brokenRelay.runOnce()
        } finally {
            deadBroker.destroy()
        }

        val failed = outboxRows(paymentId).single()
        assertEquals(null, failed["published_at"])
        assertEquals(1, failed["attempts"])
        assertNotNull(failed["last_error"])

        jdbcTemplate.update("UPDATE outbox_events SET available_at = now() WHERE aggregate_id = ?", paymentId)
        publishOutbox()
        assertNotNull(outboxRows(paymentId).single()["published_at"])
    }

    @Test
    fun topUpRequiresToken() {
        mockMvc.post("/api/v1/payments/top-ups") {
            header("Idempotency-Key", idempotencyKey())
            contentType = MediaType.APPLICATION_JSON
            content = """{"amount": 500}"""
        }.andExpect { status { isUnauthorized() } }
    }

    @Test
    fun lostBankAnswerIsFoundInTheStatement() {
        val chargedAt = clock.instant().minusSeconds(600)
        val paymentId = lostTopUp(newUser(), 611, chargedAt)
        stubStatement(entry("lost-611", 611, chargedAt.plusSeconds(3)))

        paymentReconciliationService.reconcile()
        assertEquals("SUCCEEDED", statusOf(paymentId))
        assertEquals(1, outboxRows(paymentId).size)

        paymentReconciliationService.reconcile()
        assertEquals(1, outboxRows(paymentId).size)
    }

    @Test
    fun expiredPaymentIsReconciledToo() {
        val chargedAt = clock.instant().minusSeconds(3600)
        val paymentId = lostTopUp(newUser(), 612, chargedAt)
        jdbcTemplate.update("UPDATE payments SET status = 'EXPIRED' WHERE id = ?", paymentId)
        stubStatement(entry("lost-612", 612, chargedAt))

        paymentReconciliationService.reconcile()

        assertEquals("SUCCEEDED", statusOf(paymentId))
    }

    @Test
    fun reconciliationDoesNotGuessBetweenTwoPlayers() {
        val chargedAt = clock.instant().minusSeconds(600)
        val first = lostTopUp(newUser(), 613, chargedAt)
        val second = lostTopUp(newUser(), 613, chargedAt.plusSeconds(5))
        stubStatement(entry("lost-613", 613, chargedAt.plusSeconds(6)))

        paymentReconciliationService.reconcile()

        assertEquals("CREATED", statusOf(first))
        assertEquals("CREATED", statusOf(second))
    }

    @Test
    fun reconciliationIgnoresMoneyThatBelongsToAnotherPayment() {
        val chargedAt = clock.instant().minusSeconds(600)
        stubBank(200, operation("SUCCEEDED", null, 614, "known-614"))
        createTopUp(newUser(), idempotencyKey(), 614).andExpect { status { isCreated() } }
        val lost = lostTopUp(newUser(), 614, chargedAt)
        stubStatement(entry("known-614", 614, chargedAt), entry("other-amount", 615, chargedAt), entry("too-old", 614, chargedAt.minusSeconds(400)))

        paymentReconciliationService.reconcile()

        assertEquals("CREATED", statusOf(lost))
        assertTrue(outboxRows(lost).isEmpty())
    }

    @Test
    fun finishedTopUpIsReplayedEvenWithAnotherCard() {
        val user = newUser()
        val key = idempotencyKey()
        stubBank(200, operation("SUCCEEDED", null))
        createTopUp(user, key).andExpect { status { isCreated() } }

        createTopUp(user, key, card = "4000000000000010").andExpect {
            status { isCreated() }
            jsonPath("$.id") { value(paymentIdOf(user, key).toString()) }
        }

        zBank.verify(1, postRequestedFor(urlEqualTo(PAYMENTS_PATH)))
        assertEquals(1, outboxRows(paymentIdOf(user, key)).size)
    }

    @Test
    fun anotherCardOrAmountIsAConflictWhileTheTopUpIsNotFinished() {
        val user = newUser()
        val key = idempotencyKey()
        stubBank(503, "busy")
        createTopUp(user, key).andExpect { status { isServiceUnavailable() } }
        stubBank(409, """{"code":"CONFLICT","message":"key was used with another card"}""")

        createTopUp(user, key, card = "4000000000000010").andExpect {
            status { isConflict() }
            jsonPath("$.code") { value("IDEMPOTENCY_KEY_REUSED") }
        }
        createTopUp(user, key, 700).andExpect {
            status { isConflict() }
            jsonPath("$.code") { value("IDEMPOTENCY_KEY_REUSED") }
        }
    }

    private fun donate(message: String, amount: Int = 300) = mockMvc.post("/api/v1/donations") {
        with(userJwt(newUser()))
        header("Idempotency-Key", idempotencyKey())
        contentType = MediaType.APPLICATION_JSON
        content = """{"amount": $amount, "donorName": "Капибарофил", "message": "$message", "showOnWall": true}"""
    }

    @Test
    fun donationOnTheWallIsMarkedAsNotConfirmed() {
        donate("на корм").andExpect { status { isCreated() } }

        mockMvc.get("/api/v1/donations").andExpect {
            status { isOk() }
            jsonPath("$[0].message") { value("на корм") }
            jsonPath("$[0].transferConfirmed") { value(false) }
        }
    }

    @Test
    fun invalidDonationIsRejected() {
        donate("а".repeat(501)).andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("INVALID_DONATION") }
        }
        donate("мало", 1).andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("INVALID_PAYMENT_AMOUNT") }
        }
    }

    @Test
    fun unknownPaymentIsNotFound() {
        mockMvc.get("/api/v1/payments/${UUID.randomUUID()}") { with(adminJwt(newUser())) }.andExpect {
            status { isNotFound() }
            jsonPath("$.code") { value("PAYMENT_NOT_FOUND") }
        }
    }

    @Test
    fun bankPaymentNeedsACard() {
        assertThrows<PaymentInstrumentRequiredException> {
            providers.get(PaymentMethod.Z_BANK).create(ProviderPaymentRequest(UUID.randomUUID(), Rub(50_000), "test", null))
        }
        assertThrows<PaymentProviderNotConfiguredException> { PaymentProviderRegistry(emptyList()).get(PaymentMethod.Z_BANK) }
    }

    @Test
    fun wrongContentTypeIs415() {
        mockMvc.post("/api/v1/payments/top-ups") {
            with(userJwt(newUser()))
            header("Idempotency-Key", idempotencyKey())
            contentType = MediaType.TEXT_PLAIN
            content = "500"
        }.andExpect {
            status { isUnsupportedMediaType() }
            jsonPath("$.code") { value("UNSUPPORTED_MEDIA_TYPE") }
        }
    }
}
