package ru.pogosian.kazik.e2e

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.MethodOrderer
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestMethodOrder
import java.io.File
import java.math.BigDecimal
import java.time.Duration
import java.util.concurrent.TimeUnit

private const val CARD_OK = "4000000000000002"
private const val CARD_DECLINED = "4000000000000069"

@TestMethodOrder(MethodOrderer.OrderAnnotation::class)
class CasinoScenarioE2eTest {
    private fun topUp(player: KazikClient, amount: Int, card: String, key: String = idempotencyKey()): Response = player.post(
        "/api/v1/payments/top-ups",
        """{"amount": $amount, "card": {"number": "$card", "expiryMonth": 10, "expiryYear": 2030, "cvv": "123"}}""",
        mapOf("Idempotency-Key" to key),
    )

    private fun spin(player: KazikClient, bet: Int, key: String): Response =
        player.post("/api/v1/games/slots/capy-classic/spins", """{"bet": $bet}""", mapOf("Idempotency-Key" to key))

    private fun balance(player: KazikClient): BigDecimal {
        val response = player.get("/api/v1/wallet")
        assertEquals(200, response.status, response.toString())
        return response.json["balance"].decimalValue()
    }

    private fun assertAmount(expected: BigDecimal, actual: BigDecimal) = assertEquals(0, expected.compareTo(actual), "expected $expected but was $actual")

    @Test
    @Order(1)
    fun playerRegistersTopsUpAndPlays() {
        val player = KazikClient.newPlayer()
        assertAmount(BigDecimal.ZERO, balance(player))

        val payment = topUp(player, 500, CARD_OK)
        assertEquals(201, payment.status, payment.toString())
        assertEquals("SUCCEEDED", payment.json["status"].asString())

        eventually { assertAmount(BigDecimal("500"), balance(player)) }

        val key = idempotencyKey()
        val round = spin(player, 10, key)
        assertEquals(200, round.status, round.toString())
        assertEquals("COMPLETED", round.json["status"].asString())
        val expected = BigDecimal("490") + round.json["win"].decimalValue()
        assertAmount(expected, round.json["balanceAfter"].decimalValue())
        assertAmount(expected, balance(player))

        val replay = spin(player, 10, key)
        assertEquals(200, replay.status, replay.toString())
        assertTrue(replay.json["replayed"].asBoolean())
        assertEquals(round.json["roundId"].asString(), replay.json["roundId"].asString())
        assertAmount(expected, balance(player))

        val lobby = player.get("/api/v1/games/lobby")
        assertEquals(200, lobby.status, lobby.toString())
        assertAmount(expected, lobby.json["balance"].decimalValue())
        assertEquals(0, lobby.json["prizes"]["total"].asInt())
        assertEquals(0, lobby.json["unavailable"].size())
    }

    @Test
    @Order(2)
    fun declinedCardAndEmptyWalletAreBusinessErrors() {
        val player = KazikClient.newPlayer()

        val declined = topUp(player, 300, CARD_DECLINED)
        assertEquals(422, declined.status, declined.toString())
        assertEquals("CARD_INSUFFICIENT_FUNDS", declined.json["code"].asString())

        val broke = spin(player, 10, idempotencyKey())
        assertEquals(422, broke.status, broke.toString())
        assertEquals("INSUFFICIENT_FUNDS", broke.json["code"].asString())

        Thread.sleep(1_000)
        assertAmount(BigDecimal.ZERO, balance(player))
    }

    @Test
    @Order(3)
    fun requestsWithoutTokenOrWithBadInputAreRejected() {
        assertEquals(401, KazikClient.anonymous.get("/api/v1/wallet").status)
        assertEquals(401, spin(KazikClient.anonymous, 10, idempotencyKey()).status)

        val player = KazikClient.newPlayer()
        val tooBig = spin(player, 1_000_000, idempotencyKey())
        assertEquals(400, tooBig.status, tooBig.toString())
        val noKey = player.post("/api/v1/games/slots/capy-classic/spins", """{"bet": 10}""")
        assertEquals(400, noKey.status, noKey.toString())
    }

    @Test
    @Order(4)
    fun walletOutageGives503AndTheRoundIsFinishedAfterRestart() {
        val player = KazikClient.newPlayer()
        assertEquals(201, topUp(player, 200, CARD_OK).status)
        eventually { assertAmount(BigDecimal("200"), balance(player)) }

        compose("stop", "wallet-service")
        try {
            val key = idempotencyKey()
            val failed = spin(player, 10, key)
            assertEquals(503, failed.status, failed.toString())
            assertEquals("WALLET_UNAVAILABLE", failed.json["code"].asString())

            val lobby = player.get("/api/v1/games/lobby")
            assertEquals(200, lobby.status, lobby.toString())
            assertTrue(lobby.json["balance"].isNull)
            assertTrue(lobby.json["unavailable"].any { it.asString() == "wallet" })

            assertEquals(503, player.get("/api/v1/wallet").status)

            compose("start", "wallet-service")
            eventually(Duration.ofSeconds(120)) { assertEquals(200, player.get("/api/v1/wallet").status) }

            val finished = eventually(Duration.ofSeconds(60)) {
                spin(player, 10, key).also { assertEquals(200, it.status, it.toString()) }
            }
            assertEquals("COMPLETED", finished.json["status"].asString())
            assertAmount(BigDecimal("190") + finished.json["win"].decimalValue(), balance(player))
        } finally {
            compose("start", "wallet-service")
        }
    }

    private fun compose(vararg args: String) {
        val dir = File(System.getProperty("kazik.compose.dir", ".."))
        val command = listOf("docker", "compose", "-f", "docker-compose.yml", "-f", "docker-compose.e2e.yml") + args
        val process = ProcessBuilder(command).directory(dir).inheritIO().start()
        check(process.waitFor(90, TimeUnit.SECONDS) && process.exitValue() == 0) { "command failed: $command" }
    }
}
