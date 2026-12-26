package ru.pogosian.kazik.games.infrastructure.grpc

import io.grpc.ManagedChannel
import io.grpc.Server
import io.grpc.Status
import io.grpc.StatusException
import io.grpc.inprocess.InProcessChannelBuilder
import io.grpc.inprocess.InProcessServerBuilder
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.common.business.naeBallsOf
import ru.pogosian.kazik.contracts.wallet.v1.BalanceResponse
import ru.pogosian.kazik.contracts.wallet.v1.BetRejection
import ru.pogosian.kazik.contracts.wallet.v1.DebitBetRequest
import ru.pogosian.kazik.contracts.wallet.v1.DebitBetResponse
import ru.pogosian.kazik.contracts.wallet.v1.GetBalanceRequest
import ru.pogosian.kazik.contracts.wallet.v1.WalletGrpcKt
import ru.pogosian.kazik.contracts.wallet.v1.balanceResponse
import ru.pogosian.kazik.contracts.wallet.v1.debitBetResponse
import ru.pogosian.kazik.games.business.exceptions.WalletReferenceConflictException
import ru.pogosian.kazik.games.business.exceptions.WalletUnavailableException
import ru.pogosian.kazik.games.business.providers.BetDebitResult
import java.time.Duration
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

class WalletGrpcGatewayTest {
    private val user = UserId(UUID.randomUUID())
    private val calls = AtomicInteger()
    private val resources = mutableListOf<AutoCloseable>()

    private val settings = GrpcClientSettings(
        target = "in-process",
        deadline = Duration.ofMillis(200),
        totalTimeout = Duration.ofSeconds(2),
        retryAttempts = 3,
        retryInitialDelay = Duration.ofMillis(10),
        retryMaxDelay = Duration.ofMillis(50),
    )

    @AfterEach
    fun close() = resources.forEach { it.close() }

    private fun gateway(service: WalletGrpcKt.WalletCoroutineImplBase): WalletGrpcGateway {
        val name = "wallet-" + UUID.randomUUID()
        val server: Server = InProcessServerBuilder.forName(name).directExecutor().addService(service).build().start()
        val channel: ManagedChannel = InProcessChannelBuilder.forName(name).build()
        resources += AutoCloseable { channel.shutdownNow() }
        resources += AutoCloseable { server.shutdownNow() }
        return WalletGrpcGateway(WalletGrpcKt.WalletCoroutineStub(channel), GrpcClientProperties(settings, settings))
    }

    @Test
    fun transientUnavailableIsRetried() = runBlocking {
        val gateway = gateway(
            object : WalletGrpcKt.WalletCoroutineImplBase() {
                override suspend fun debitBet(request: DebitBetRequest): DebitBetResponse {
                    if (calls.incrementAndGet() < 3) throw StatusException(Status.UNAVAILABLE)
                    return debitBetResponse { balanceMinor = 9000 }
                }
            },
        )

        val result = gateway.debitBet(user, naeBallsOf(10), "round:1:bet")

        assertEquals(BetDebitResult.Accepted(naeBallsOf(90)), result)
        assertEquals(3, calls.get())
    }

    @Test
    fun insufficientFundsIsAnExplicitOutcomeNotAnError() = runBlocking {
        val gateway = gateway(
            object : WalletGrpcKt.WalletCoroutineImplBase() {
                override suspend fun debitBet(request: DebitBetRequest): DebitBetResponse =
                    debitBetResponse { rejected = BetRejection.BET_REJECTION_INSUFFICIENT_FUNDS }
            },
        )

        assertEquals(BetDebitResult.Rejected, gateway.debitBet(user, naeBallsOf(10), "round:2:bet"))
    }

    @Test
    fun slowWalletHitsTheDeadlineAndBecomesUnavailable() = runBlocking {
        val gateway = gateway(
            object : WalletGrpcKt.WalletCoroutineImplBase() {
                override suspend fun getBalance(request: GetBalanceRequest): BalanceResponse {
                    calls.incrementAndGet()
                    delay(5.seconds)
                    return balanceResponse { balanceMinor = 1 }
                }
            },
        )

        val elapsed = measureTime { assertThrows<WalletUnavailableException> { runBlocking { gateway.getBalance(user) } } }

        assertEquals(3, calls.get())
        assertTrue(elapsed < 2.seconds, "took $elapsed")
    }

    @Test
    fun invalidArgumentIsNotRetried() = runBlocking {
        val gateway = gateway(
            object : WalletGrpcKt.WalletCoroutineImplBase() {
                override suspend fun getBalance(request: GetBalanceRequest): BalanceResponse {
                    calls.incrementAndGet()
                    throw StatusException(Status.INVALID_ARGUMENT.withDescription("bad user id"))
                }
            },
        )

        assertThrows<IllegalStateException> { runBlocking { gateway.getBalance(user) } }
        assertEquals(1, calls.get())
    }

    @Test
    fun walletThatIsDownIsReportedAsUnavailable() = runBlocking {
        val gateway = gateway(
            object : WalletGrpcKt.WalletCoroutineImplBase() {
                override suspend fun getBalance(request: GetBalanceRequest): BalanceResponse {
                    calls.incrementAndGet()
                    throw StatusException(Status.UNAVAILABLE)
                }
            },
        )

        assertThrows<WalletUnavailableException> { runBlocking { gateway.getBalance(user) } }
        assertEquals(3, calls.get())
    }

    @Test
    fun reusedReferenceIsAConflict() = runBlocking {
        val gateway = gateway(
            object : WalletGrpcKt.WalletCoroutineImplBase() {
                override suspend fun debitBet(request: DebitBetRequest): DebitBetResponse = throw StatusException(Status.ALREADY_EXISTS)
            },
        )

        assertThrows<WalletReferenceConflictException> { runBlocking { gateway.debitBet(user, naeBallsOf(10), "round:3:bet") } }
        Unit
    }
}
