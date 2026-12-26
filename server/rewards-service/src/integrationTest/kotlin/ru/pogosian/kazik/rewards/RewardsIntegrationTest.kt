package ru.pogosian.kazik.rewards

import io.grpc.ManagedChannel
import io.grpc.ManagedChannelBuilder
import io.grpc.Status
import io.grpc.StatusException
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistrar
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.testcontainers.kafka.KafkaContainer
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.common.infrastructure.grpc.GrpcServerLifecycle
import ru.pogosian.kazik.common.infrastructure.messaging.deadLetterTopic
import ru.pogosian.kazik.common.testing.KazikTestContainers
import ru.pogosian.kazik.common.testing.adminJwt
import ru.pogosian.kazik.common.testing.eventually
import ru.pogosian.kazik.common.testing.newUser
import ru.pogosian.kazik.common.testing.readTopic
import ru.pogosian.kazik.common.testing.userJwt
import ru.pogosian.kazik.contracts.events.JACKPOT_WON_TOPIC
import ru.pogosian.kazik.contracts.events.JackpotWonEvent
import ru.pogosian.kazik.contracts.rewards.v1.RewardsGrpcKt
import ru.pogosian.kazik.contracts.rewards.v1.getPrizeSummaryRequest
import tools.jackson.databind.ObjectMapper
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.util.Base64
import java.util.UUID

private const val ONE_PIXEL_PNG = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg=="

class PrizeImagesDirectory(val path: Path)

@TestConfiguration(proxyBeanMethods = false)
class PrizeImagesConfiguration {
    @Bean
    fun prizeImagesDirectory(): PrizeImagesDirectory {
        val dir = Files.createTempDirectory("kazik-prizes")
        Files.write(dir.resolve("prize-a.png"), Base64.getDecoder().decode(ONE_PIXEL_PNG))
        return PrizeImagesDirectory(dir)
    }

    @Bean
    fun prizeImagesDir(images: PrizeImagesDirectory): DynamicPropertyRegistrar =
        DynamicPropertyRegistrar { it.add("kazik.rewards.images-dir") { images.path.toString() } }
}

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(KazikTestContainers::class, PrizeImagesConfiguration::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RewardsIntegrationTest(
    private val mockMvc: MockMvc,
    private val jdbcTemplate: JdbcTemplate,
    private val kafkaTemplate: KafkaTemplate<String, String>,
    private val objectMapper: ObjectMapper,
    private val kafka: KafkaContainer,
    private val images: PrizeImagesDirectory,
    grpcServer: GrpcServerLifecycle,
) {
    private val channel: ManagedChannel = ManagedChannelBuilder.forAddress("localhost", grpcServer.port()).usePlaintext().build()
    private val rewards = RewardsGrpcKt.RewardsCoroutineStub(channel)

    @AfterAll
    fun closeChannel() {
        channel.shutdownNow()
    }

    private fun prizesOf(user: UserId): Long = jdbcTemplate.queryForObject("SELECT count(*) FROM prizes WHERE user_id = ?", Long::class.java, user.value)!!

    private fun sendJackpot(event: JackpotWonEvent) {
        kafkaTemplate.send(JACKPOT_WON_TOPIC, event.roundId.toString(), objectMapper.writeValueAsString(event)).get()
    }

    private fun jackpot(user: UserId, roundId: UUID = UUID.randomUUID()) = JackpotWonEvent(UUID.randomUUID(), roundId, user.value, 100_000, Instant.now())

    @Test
    fun jackpotEventGrantsExactlyOnePrizeEvenIfRedelivered() {
        val user = newUser()
        val event = jackpot(user)

        sendJackpot(event)
        sendJackpot(event)
        sendJackpot(event.copy(eventId = UUID.randomUUID()))

        eventually { assertEquals(1L, prizesOf(user)) }
        Thread.sleep(1500)
        assertEquals(1L, prizesOf(user))
        mockMvc.get("/api/v1/rewards/prizes") { with(userJwt(user)) }.andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(1) }
            jsonPath("$[0].roundId") { value(event.roundId.toString()) }
        }
    }

    @Test
    fun summaryOverGrpc() = runBlocking {
        val user = newUser()
        val empty = rewards.getPrizeSummary(getPrizeSummaryRequest { userId = user.toString() })
        assertEquals(0, empty.total)
        assertFalse(empty.hasLatestImageUrl())

        sendJackpot(jackpot(user))
        sendJackpot(jackpot(user))
        eventually { assertEquals(2L, prizesOf(user)) }

        val summary = rewards.getPrizeSummary(getPrizeSummaryRequest { userId = user.toString() })
        assertEquals(2, summary.total)
        assertTrue(summary.latestImageUrl.startsWith("/api/v1/rewards/prizes/"))
    }

    @Test
    fun malformedUserIdIsInvalidArgument() {
        val error = assertThrows<StatusException> { runBlocking { rewards.getPrizeSummary(getPrizeSummaryRequest { userId = "nope" }) } }
        assertEquals(Status.Code.INVALID_ARGUMENT, error.status.code)
    }

    @Test
    fun conflictingEventGoesToDeadLetterTopic() {
        val owner = newUser()
        val roundId = UUID.randomUUID()
        sendJackpot(jackpot(owner, roundId))
        eventually { assertEquals(1L, prizesOf(owner)) }

        val intruder = newUser()
        sendJackpot(jackpot(intruder, roundId))

        val dead = readTopic(kafka.bootstrapServers, deadLetterTopic(JACKPOT_WON_TOPIC)) { records -> records.any { it.key() == roundId.toString() } }
        assertTrue(dead.any { it.key() == roundId.toString() })
        assertEquals(0L, prizesOf(intruder))
        assertEquals(1L, prizesOf(owner))
    }

    @Test
    fun prizesRequireToken() {
        mockMvc.get("/api/v1/rewards/prizes").andExpect { status { isUnauthorized() } }
    }

    @Test
    fun jackpotWithoutPicturesIsKeptInTheDeadLetterTopic() {
        val picture = images.path.resolve("prize-a.png")
        val hidden = images.path.resolve("prize-a.hidden")
        val user = newUser()
        val event = jackpot(user)
        Files.move(picture, hidden)
        try {
            sendJackpot(event)
            val dead = readTopic(kafka.bootstrapServers, deadLetterTopic(JACKPOT_WON_TOPIC)) { records -> records.any { it.key() == event.roundId.toString() } }
            assertTrue(dead.any { it.key() == event.roundId.toString() })
        } finally {
            Files.move(hidden, picture)
        }
        assertEquals(0L, prizesOf(user))

        sendJackpot(event)
        eventually { assertEquals(1L, prizesOf(user)) }
    }

    @Test
    fun unknownPrizeIsNotFound() {
        mockMvc.get("/api/v1/rewards/prizes/${UUID.randomUUID()}") { with(adminJwt(newUser())) }.andExpect {
            status { isNotFound() }
            jsonPath("$.code") { value("PRIZE_NOT_FOUND") }
        }
    }
}
