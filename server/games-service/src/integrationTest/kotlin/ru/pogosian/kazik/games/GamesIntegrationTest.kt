package ru.pogosian.kazik.games

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.testcontainers.kafka.KafkaContainer
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.common.business.naeBallsOf
import ru.pogosian.kazik.common.infrastructure.outbox.OutboxRelay
import ru.pogosian.kazik.common.testing.KazikTestContainers
import ru.pogosian.kazik.common.testing.adminJwt
import ru.pogosian.kazik.common.testing.idempotencyKey
import ru.pogosian.kazik.common.testing.newUser
import ru.pogosian.kazik.common.testing.readTopic
import ru.pogosian.kazik.common.testing.userJwt
import ru.pogosian.kazik.contracts.events.JACKPOT_WON_TOPIC
import ru.pogosian.kazik.contracts.events.JackpotWonEvent
import ru.pogosian.kazik.games.business.exceptions.DuplicateRoundException
import ru.pogosian.kazik.games.business.services.RoundRecoveryService
import ru.pogosian.kazik.games.infrastructure.repository.RoundRepository
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.util.UUID

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(KazikTestContainers::class, FakeNeighboursConfiguration::class)
class GamesIntegrationTest(
    private val mockMvc: MockMvc,
    private val jdbcTemplate: JdbcTemplate,
    private val objectMapper: ObjectMapper,
    private val random: ScriptedRandomSource,
    private val outboxRelay: OutboxRelay,
    private val roundRecoveryService: RoundRecoveryService,
    private val kafka: KafkaContainer,
    private val roundRepository: RoundRepository,
    servers: FakeServers,
) {
    private val wallet = servers.wallet
    private val rewards = servers.rewards

    @BeforeEach
    fun reset() {
        random.reset()
        wallet.reset()
        rewards.mode.set(FakeMode.UP)
    }

    private fun spin(user: UserId, key: String, bet: Int): ResultActionsDsl = mockMvc.post("/api/v1/games/slots/capy-classic/spins") {
        with(userJwt(user))
        header("Idempotency-Key", key)
        contentType = MediaType.APPLICATION_JSON
        content = """{"bet": $bet}"""
    }.asyncDispatch()

    private fun body(actions: ResultActionsDsl): JsonNode = objectMapper.readTree(actions.andReturn().response.contentAsString)

    private fun reels(response: JsonNode): List<String> = (0 until response["reels"].size()).map { response["reels"][it].asString() }

    private fun funded(amount: Long): UserId = newUser().also { wallet.fund(it.toString(), naeBallsOf(amount).minor) }

    private fun roundStatus(user: UserId, key: String): String =
        jdbcTemplate.queryForObject("SELECT status FROM rounds WHERE user_id = ? AND idempotency_key = ?", String::class.java, user.value, key)!!

    private fun roundId(user: UserId, key: String): UUID =
        jdbcTemplate.queryForObject("SELECT id FROM rounds WHERE user_id = ? AND idempotency_key = ?", UUID::class.java, user.value, key)!!

    @Test
    fun losingSpinDebitsTheBetThroughGrpc() {
        val user = funded(100)
        random.willReturn(LEMON_ROLL, BELL_ROLL, CHERRY_ROLL)

        val response = body(spin(user, idempotencyKey(), 10).andExpect { status { isOk() } })

        assertEquals("COMPLETED", response["status"].asString())
        assertEquals(listOf("LEMON", "BELL", "CHERRY"), reels(response))
        assertEquals(0, response["balanceAfter"].decimalValue().compareTo(90.toBigDecimal()))
        assertEquals(naeBallsOf(90).minor, wallet.balance(user.toString()))
    }

    @Test
    fun winningSpinCreditsTheWin() {
        val user = funded(100)
        random.willReturn(BELL_ROLL, BELL_ROLL, BELL_ROLL)

        val response = body(spin(user, idempotencyKey(), 10).andExpect { status { isOk() } })

        assertEquals(0, response["win"].decimalValue().compareTo(120.toBigDecimal()))
        assertEquals(naeBallsOf(210).minor, wallet.balance(user.toString()))
    }

    @Test
    fun repeatWithSameKeyReplaysTheRoundWithoutCallingWalletAgain() {
        val user = funded(100)
        val key = idempotencyKey()
        random.willReturn(LEMON_ROLL, BELL_ROLL, CHERRY_ROLL)
        spin(user, key, 10).andExpect { status { isOk() } }
        val debits = wallet.debitCalls.get()

        val replay = body(spin(user, key, 10).andExpect { status { isOk() } })

        assertTrue(replay["replayed"].asBoolean())
        assertEquals(debits, wallet.debitCalls.get())
        assertEquals(naeBallsOf(90).minor, wallet.balance(user.toString()))
        spin(user, key, 20).andExpect {
            status { isConflict() }
            jsonPath("$.code") { value("IDEMPOTENCY_KEY_REUSED") }
        }
    }

    @Test
    fun notEnoughNaeBallsRejectsTheRound() {
        val user = funded(5)
        val key = idempotencyKey()

        spin(user, key, 10).andExpect {
            status { isUnprocessableContent() }
            jsonPath("$.code") { value("INSUFFICIENT_FUNDS") }
        }

        assertEquals("REJECTED", roundStatus(user, key))
        spin(user, key, 10).andExpect { status { isUnprocessableContent() } }
        assertEquals(naeBallsOf(5).minor, wallet.balance(user.toString()))
    }

    @Test
    fun jackpotIsPublishedToKafkaThroughOutbox() {
        val user = funded(100)
        val key = idempotencyKey()
        random.willReturn(CAPY_ROLL, CAPY_ROLL, CAPY_ROLL)

        val response = body(spin(user, key, 10).andExpect { status { isOk() } })

        assertEquals("CAPYBARA_RAIN", response["animation"].asString())
        assertTrue(response["prizePending"].asBoolean())
        assertTrue(response["jackpotWin"].decimalValue().signum() > 0)
        val roundId = roundId(user, key)

        runBlocking { repeat(3) { outboxRelay.runOnce() } }

        val records = readTopic(kafka.bootstrapServers, JACKPOT_WON_TOPIC) { records -> records.any { it.key() == roundId.toString() } }
        val event = objectMapper.readValue(records.single { it.key() == roundId.toString() }.value(), JackpotWonEvent::class.java)
        assertEquals(user.value, event.userId)
        assertEquals(roundId, event.roundId)
    }

    @Test
    fun walletDownGives503AndRepeatWithSameKeyFinishesTheRoundOnce() {
        val user = funded(100)
        val key = idempotencyKey()
        random.willReturn(BELL_ROLL, BELL_ROLL, BELL_ROLL)
        wallet.debitMode.set(FakeMode.DOWN)
        val debitsBefore = wallet.debitCalls.get()

        spin(user, key, 10).andExpect {
            status { isServiceUnavailable() }
            jsonPath("$.code") { value("WALLET_UNAVAILABLE") }
        }
        assertTrue(wallet.debitCalls.get() - debitsBefore >= 2)
        assertEquals("PENDING", roundStatus(user, key))
        assertEquals(naeBallsOf(100).minor, wallet.balance(user.toString()))

        wallet.debitMode.set(FakeMode.UP)
        val response = body(spin(user, key, 10).andExpect { status { isOk() } })

        assertEquals("COMPLETED", response["status"].asString())
        assertEquals(listOf("BELL", "BELL", "BELL"), reels(response))
        assertEquals(naeBallsOf(210).minor, wallet.balance(user.toString()))
    }

    @Test
    fun slowWalletHitsDeadlineAndRoundIsRecoveredInBackground() {
        val user = funded(100)
        val key = idempotencyKey()
        random.willReturn(CHERRY_ROLL, CHERRY_ROLL, CHERRY_ROLL)
        wallet.debitMode.set(FakeMode.SLOW)

        spin(user, key, 10).andExpect { status { isServiceUnavailable() } }
        assertEquals("PENDING", roundStatus(user, key))

        wallet.debitMode.set(FakeMode.UP)
        Thread.sleep(50)
        val recovered = runBlocking { roundRecoveryService.recoverStuckRounds() }

        assertTrue(recovered >= 1)
        assertEquals("COMPLETED", roundStatus(user, key))
        assertEquals(1, wallet.operationsFor("round:${roundId(user, key)}:bet"))
        assertEquals(naeBallsOf(150).minor, wallet.balance(user.toString()))
    }

    @Test
    fun creditFailureAfterDebitIsFinishedByRecoveryWithoutDoubleCharge() {
        val user = funded(100)
        val key = idempotencyKey()
        random.willReturn(LEMON_ROLL, LEMON_ROLL, LEMON_ROLL)
        wallet.creditMode.set(FakeMode.BROKEN)

        spin(user, key, 10).andExpect { status { isServiceUnavailable() } }
        assertEquals("BET_PLACED", roundStatus(user, key))
        assertEquals(naeBallsOf(90).minor, wallet.balance(user.toString()))

        wallet.creditMode.set(FakeMode.UP)
        Thread.sleep(50)
        runBlocking { roundRecoveryService.recoverStuckRounds() }

        assertEquals("COMPLETED", roundStatus(user, key))
        assertEquals(naeBallsOf(170).minor, wallet.balance(user.toString()))
        val replay = body(spin(user, key, 10).andExpect { status { isOk() } })
        assertTrue(replay["replayed"].asBoolean())
    }

    @Test
    fun lobbyCollectsNeighboursInParallel() {
        val user = funded(42)

        mockMvc.get("/api/v1/games/lobby") { with(userJwt(user)) }.asyncDispatch().andExpect {
            status { isOk() }
            jsonPath("$.balance") { value(42.0) }
            jsonPath("$.prizes.total") { value(2) }
            jsonPath("$.unavailable.length()") { value(0) }
            jsonPath("$.machines[0].code") { value("capy-classic") }
        }
    }

    @Test
    fun lobbyDegradesWhenNeighboursFail() {
        val user = funded(42)
        rewards.mode.set(FakeMode.DOWN)
        wallet.balanceMode.set(FakeMode.SLOW)

        val started = System.nanoTime()
        mockMvc.get("/api/v1/games/lobby") { with(userJwt(user)) }.asyncDispatch().andExpect {
            status { isOk() }
            jsonPath("$.balance") { doesNotExist() }
            jsonPath("$.prizes") { doesNotExist() }
            jsonPath("$.unavailable") { value(org.hamcrest.Matchers.containsInAnyOrder("wallet", "rewards")) }
            jsonPath("$.jackpot") { exists() }
        }
        val tookMs = (System.nanoTime() - started) / 1_000_000
        assertTrue(tookMs < 2_500, "lobby must not wait longer than its timeout, took $tookMs ms")
    }

    @Test
    fun spinRequiresUserRole() {
        mockMvc.post("/api/v1/games/slots/capy-classic/spins") {
            header("Idempotency-Key", idempotencyKey())
            contentType = MediaType.APPLICATION_JSON
            content = """{"bet": 10}"""
        }.andExpect { status { isUnauthorized() } }
        mockMvc.post("/api/v1/games/slots/capy-classic/spins") {
            with(adminJwt(newUser()))
            header("Idempotency-Key", idempotencyKey())
            contentType = MediaType.APPLICATION_JSON
            content = """{"bet": 10}"""
        }.andExpect { status { isForbidden() } }
    }

    @Test
    fun badBetIsRejectedBeforeAnyRemoteCall() {
        val calls = wallet.debitCalls.get()
        spin(funded(100), idempotencyKey(), 100_000).andExpect { status { isBadRequest() } }
        assertEquals(calls, wallet.debitCalls.get())
    }

    @Test
    fun unknownRoundAndMachineAreNotFound() {
        mockMvc.get("/api/v1/games/rounds/${UUID.randomUUID()}") { with(adminJwt(newUser())) }.andExpect {
            status { isNotFound() }
            jsonPath("$.code") { value("ROUND_NOT_FOUND") }
        }
        mockMvc.post("/api/v1/games/slots/no-such-machine/spins") {
            with(userJwt(newUser()))
            header("Idempotency-Key", idempotencyKey())
            contentType = MediaType.APPLICATION_JSON
            content = """{"bet": 10}"""
        }.asyncDispatch().andExpect {
            status { isNotFound() }
            jsonPath("$.code") { value("SLOT_MACHINE_NOT_FOUND") }
        }
    }

    @Test
    fun secondRoundWithTheSameKeyIsADuplicate() {
        val user = funded(100)
        val key = idempotencyKey()
        spin(user, key, 10).andExpect { status { isOk() } }
        val round = requireNotNull(roundRepository.findById(roundId(user, key)))

        assertThrows<DuplicateRoundException> { roundRepository.insert(round.copy(id = UUID.randomUUID())) }
    }
}
