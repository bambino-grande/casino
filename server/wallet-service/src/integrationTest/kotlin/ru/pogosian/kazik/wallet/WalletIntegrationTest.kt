package ru.pogosian.kazik.wallet

import io.grpc.ManagedChannel
import io.grpc.ManagedChannelBuilder
import io.grpc.Status
import io.grpc.StatusException
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.testcontainers.kafka.KafkaContainer
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.common.business.naeBallsOf
import ru.pogosian.kazik.common.infrastructure.grpc.GrpcServerLifecycle
import ru.pogosian.kazik.common.infrastructure.messaging.deadLetterTopic
import ru.pogosian.kazik.common.testing.KazikTestContainers
import ru.pogosian.kazik.common.testing.eventually
import ru.pogosian.kazik.common.testing.newUser
import ru.pogosian.kazik.common.testing.readTopic
import ru.pogosian.kazik.common.testing.userJwt
import ru.pogosian.kazik.contracts.events.PAYMENT_SUCCEEDED_TOPIC
import ru.pogosian.kazik.contracts.events.PaymentSucceededEvent
import ru.pogosian.kazik.contracts.wallet.v1.BetRejection
import ru.pogosian.kazik.contracts.wallet.v1.DebitBetResponse
import ru.pogosian.kazik.contracts.wallet.v1.WalletGrpcKt
import ru.pogosian.kazik.contracts.wallet.v1.creditWinRequest
import ru.pogosian.kazik.contracts.wallet.v1.debitBetRequest
import ru.pogosian.kazik.contracts.wallet.v1.getBalanceRequest
import ru.pogosian.kazik.wallet.api.AccountRef
import ru.pogosian.kazik.wallet.api.Leg
import ru.pogosian.kazik.wallet.api.SystemAccount
import ru.pogosian.kazik.wallet.api.TransferCommand
import ru.pogosian.kazik.wallet.api.TransferKind
import ru.pogosian.kazik.wallet.business.services.TransferService
import tools.jackson.databind.ObjectMapper
import java.time.Instant
import java.util.UUID

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(KazikTestContainers::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class WalletIntegrationTest(
    private val mockMvc: MockMvc,
    private val transferService: TransferService,
    private val jdbcTemplate: JdbcTemplate,
    private val kafkaTemplate: KafkaTemplate<String, String>,
    private val objectMapper: ObjectMapper,
    grpcServer: GrpcServerLifecycle,
    private val kafka: KafkaContainer,
) {
    private val channel: ManagedChannel = ManagedChannelBuilder.forAddress("localhost", grpcServer.port()).usePlaintext().build()
    private val wallet = WalletGrpcKt.WalletCoroutineStub(channel)

    @AfterAll
    fun closeChannel() {
        channel.shutdownNow()
    }

    private fun fund(userId: UserId, amount: Long) {
        transferService.transfer(
            TransferCommand(
                reference = "test-funding:${UUID.randomUUID()}",
                kind = TransferKind.TOP_UP,
                legs = listOf(Leg(AccountRef.System(SystemAccount.GATEWAY), naeBallsOf(-amount)), Leg(AccountRef.User(userId), naeBallsOf(amount))),
            ),
        )
    }

    private fun balanceOf(userId: UserId): Long =
        jdbcTemplate.queryForList("SELECT balance_minor FROM accounts WHERE owner_id = ?", Long::class.java, userId.value).singleOrNull() ?: 0L

    private fun ledgerRows(reference: String): Long =
        jdbcTemplate.queryForObject("SELECT count(*) FROM ledger_transactions WHERE reference = ?", Long::class.java, reference)!!

    private suspend fun debit(user: UserId, amount: Long, reference: String): DebitBetResponse = wallet.debitBet(
        debitBetRequest {
            userId = user.toString()
            amountMinor = naeBallsOf(amount).minor
            this.reference = reference
        },
    )

    @Test
    fun repeatedDebitWithTheSameReferenceChargesOnce() = runBlocking {
        val user = newUser()
        fund(user, 100)
        val reference = "round:${UUID.randomUUID()}:bet"

        val first = debit(user, 10, reference)
        val repeat = debit(user, 10, reference)

        assertEquals(naeBallsOf(90).minor, first.balanceMinor)
        assertEquals(naeBallsOf(90).minor, repeat.balanceMinor)
        assertEquals(naeBallsOf(90).minor, balanceOf(user))
        assertEquals(1, ledgerRows(reference))
    }

    @Test
    fun notEnoughNaeBallsIsAnswerNotError() = runBlocking {
        val user = newUser()
        fund(user, 5)
        val reference = "round:${UUID.randomUUID()}:bet"

        val response = debit(user, 10, reference)

        assertEquals(DebitBetResponse.OutcomeCase.REJECTED, response.outcomeCase)
        assertEquals(BetRejection.BET_REJECTION_INSUFFICIENT_FUNDS, response.rejected)
        assertEquals(naeBallsOf(5).minor, balanceOf(user))
        assertEquals(0, ledgerRows(reference))
    }

    @Test
    fun sameReferenceWithAnotherAmountIsAlreadyExists() = runBlocking {
        val user = newUser()
        fund(user, 100)
        val reference = "round:${UUID.randomUUID()}:bet"
        debit(user, 10, reference)

        val error = assertThrows<StatusException> { runBlocking { debit(user, 20, reference) } }

        assertEquals(Status.Code.ALREADY_EXISTS, error.status.code)
    }

    @Test
    fun malformedRequestIsInvalidArgument() = runBlocking {
        val error = assertThrows<StatusException> { runBlocking { wallet.getBalance(getBalanceRequest { userId = "not-a-uuid" }) } }
        assertEquals(Status.Code.INVALID_ARGUMENT, error.status.code)

        val negative = assertThrows<StatusException> { runBlocking { debit(newUser(), -1, "round:x:bet") } }
        assertEquals(Status.Code.INVALID_ARGUMENT, negative.status.code)
    }

    @Test
    fun winIsCreditedOnceAndVisibleInRest() = runBlocking {
        val user = newUser()
        val reference = "round:${UUID.randomUUID()}:win"
        val request = creditWinRequest {
            userId = user.toString()
            amountMinor = naeBallsOf(80).minor
            this.reference = reference
        }

        wallet.creditWin(request)
        wallet.creditWin(request)

        assertEquals(naeBallsOf(80).minor, wallet.getBalance(getBalanceRequest { userId = user.toString() }).balanceMinor)
        mockMvc.get("/api/v1/wallet") { with(userJwt(user)) }.andExpect {
            status { isOk() }
            jsonPath("$.balance") { value(80.0) }
        }
        mockMvc.get("/api/v1/wallet/transactions") { with(userJwt(user)) }.andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(1) }
            jsonPath("$[0].kind") { value("WIN") }
        }
        Unit
    }

    @Test
    fun paymentEventIsCreditedExactlyOnceEvenIfDeliveredTwice() {
        val user = newUser()
        val paymentId = UUID.randomUUID()
        val event = PaymentSucceededEvent(UUID.randomUUID(), paymentId, user.value, "WALLET_TOP_UP", 50_000, Instant.now())
        val payload = objectMapper.writeValueAsString(event)

        kafkaTemplate.send(PAYMENT_SUCCEEDED_TOPIC, paymentId.toString(), payload).get()
        kafkaTemplate.send(PAYMENT_SUCCEEDED_TOPIC, paymentId.toString(), payload).get()
        kafkaTemplate.send(PAYMENT_SUCCEEDED_TOPIC, paymentId.toString(), objectMapper.writeValueAsString(event.copy(eventId = UUID.randomUUID()))).get()

        eventually { assertEquals(naeBallsOf(500).minor, balanceOf(user)) }
        eventually {
            assertEquals(1L, jdbcTemplate.queryForObject("SELECT count(*) FROM inbox_messages WHERE event_id = ?", Long::class.java, event.eventId))
        }
        Thread.sleep(1500)
        assertEquals(naeBallsOf(500).minor, balanceOf(user))
        assertEquals(1, ledgerRows("payment:$paymentId"))
    }

    @Test
    fun donationEventsDoNotTouchTheWallet() {
        val user = newUser()
        val event = PaymentSucceededEvent(UUID.randomUUID(), UUID.randomUUID(), user.value, "AUTHOR_DONATION", 30_000, Instant.now())
        kafkaTemplate.send(PAYMENT_SUCCEEDED_TOPIC, event.paymentId.toString(), objectMapper.writeValueAsString(event)).get()

        val marker = PaymentSucceededEvent(UUID.randomUUID(), UUID.randomUUID(), user.value, "WALLET_TOP_UP", 100, Instant.now())
        kafkaTemplate.send(PAYMENT_SUCCEEDED_TOPIC, event.paymentId.toString(), objectMapper.writeValueAsString(marker)).get()

        eventually { assertEquals(100L, balanceOf(user)) }
    }

    @Test
    fun brokenEventGoesToDeadLetterTopicAndDoesNotBlockOthers() {
        val key = UUID.randomUUID().toString()
        kafkaTemplate.send(PAYMENT_SUCCEEDED_TOPIC, key, "{not json").get()
        val user = newUser()
        val good = PaymentSucceededEvent(UUID.randomUUID(), UUID.randomUUID(), user.value, "WALLET_TOP_UP", 700, Instant.now())
        kafkaTemplate.send(PAYMENT_SUCCEEDED_TOPIC, key, objectMapper.writeValueAsString(good)).get()

        eventually { assertEquals(700L, balanceOf(user)) }
        val dead = readTopic(kafka.bootstrapServers, deadLetterTopic(PAYMENT_SUCCEEDED_TOPIC)) { records ->
            records.any { it.key() == key }
        }
        assertEquals("{not json", dead.first { it.key() == key }.value())
    }
}
