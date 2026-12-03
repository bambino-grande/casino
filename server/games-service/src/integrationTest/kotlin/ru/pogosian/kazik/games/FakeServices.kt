package ru.pogosian.kazik.games

import io.grpc.Server
import io.grpc.Status
import io.grpc.StatusException
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder
import kotlinx.coroutines.delay
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.test.context.DynamicPropertyRegistrar
import ru.pogosian.kazik.contracts.rewards.v1.GetPrizeSummaryRequest
import ru.pogosian.kazik.contracts.rewards.v1.PrizeSummary
import ru.pogosian.kazik.contracts.rewards.v1.RewardsGrpcKt
import ru.pogosian.kazik.contracts.rewards.v1.prizeSummary
import ru.pogosian.kazik.contracts.wallet.v1.BalanceResponse
import ru.pogosian.kazik.contracts.wallet.v1.BetRejection
import ru.pogosian.kazik.contracts.wallet.v1.CreditWinRequest
import ru.pogosian.kazik.contracts.wallet.v1.DebitBetRequest
import ru.pogosian.kazik.contracts.wallet.v1.DebitBetResponse
import ru.pogosian.kazik.contracts.wallet.v1.GetBalanceRequest
import ru.pogosian.kazik.contracts.wallet.v1.WalletGrpcKt
import ru.pogosian.kazik.contracts.wallet.v1.balanceResponse
import ru.pogosian.kazik.contracts.wallet.v1.debitBetResponse
import ru.pogosian.kazik.games.business.providers.RandomSource
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

const val CHERRY_ROLL = 0
const val LEMON_ROLL = 7
const val BELL_ROLL = 13
const val CAPY_ROLL = 23

class ScriptedRandomSource : RandomSource {
    private val script = ConcurrentLinkedQueue<Int>()
    private val fallback = SecureRandom()

    fun willReturn(vararg rolls: Int) {
        script.addAll(rolls.toList())
    }

    fun reset() = script.clear()

    override fun nextInt(bound: Int): Int = script.poll() ?: fallback.nextInt(bound)
}

enum class FakeMode {
    UP,

    DOWN,

    SLOW,

    BROKEN,
}

private suspend fun behave(mode: FakeMode) {
    when (mode) {
        FakeMode.UP -> Unit
        FakeMode.DOWN -> throw StatusException(Status.UNAVAILABLE.withDescription("fake is down"))
        FakeMode.SLOW -> delay(2_000)
        FakeMode.BROKEN -> throw StatusException(Status.INTERNAL.withDescription("fake is broken"))
    }
}

class FakeWalletService : WalletGrpcKt.WalletCoroutineImplBase() {
    private val balances = ConcurrentHashMap<String, Long>()
    private val operations = ConcurrentHashMap<String, Long>()
    val debitCalls = AtomicInteger()
    val creditCalls = AtomicInteger()
    val debitMode = AtomicReference(FakeMode.UP)
    val creditMode = AtomicReference(FakeMode.UP)
    val balanceMode = AtomicReference(FakeMode.UP)

    fun fund(userId: String, minor: Long) {
        balances.merge(userId, minor, Long::plus)
    }

    fun balance(userId: String): Long = balances[userId] ?: 0

    fun operationsFor(reference: String): Int = if (operations.containsKey(reference)) 1 else 0

    fun reset() {
        debitMode.set(FakeMode.UP)
        creditMode.set(FakeMode.UP)
        balanceMode.set(FakeMode.UP)
    }

    override suspend fun debitBet(request: DebitBetRequest): DebitBetResponse {
        debitCalls.incrementAndGet()
        behave(debitMode.get())
        synchronized(this) {
            if (!operations.containsKey(request.reference)) {
                if (balance(request.userId) < request.amountMinor) return debitBetResponse { rejected = BetRejection.BET_REJECTION_INSUFFICIENT_FUNDS }
                balances.merge(request.userId, -request.amountMinor, Long::plus)
                operations[request.reference] = request.amountMinor
            }
            return debitBetResponse { balanceMinor = balance(request.userId) }
        }
    }

    override suspend fun creditWin(request: CreditWinRequest): BalanceResponse {
        creditCalls.incrementAndGet()
        behave(creditMode.get())
        synchronized(this) {
            if (operations.putIfAbsent(request.reference, request.amountMinor) == null) balances.merge(request.userId, request.amountMinor, Long::plus)
            return balanceResponse { balanceMinor = balance(request.userId) }
        }
    }

    override suspend fun getBalance(request: GetBalanceRequest): BalanceResponse {
        behave(balanceMode.get())
        return balanceResponse { balanceMinor = balance(request.userId) }
    }
}

class FakeRewardsService : RewardsGrpcKt.RewardsCoroutineImplBase() {
    val mode = AtomicReference(FakeMode.UP)

    override suspend fun getPrizeSummary(request: GetPrizeSummaryRequest): PrizeSummary {
        behave(mode.get())
        return prizeSummary { total = 2 }
    }
}

class FakeServers(val wallet: FakeWalletService, val rewards: FakeRewardsService) {
    private val walletServer: Server = NettyServerBuilder.forPort(0).addService(wallet).build().start()
    private val rewardsServer: Server = NettyServerBuilder.forPort(0).addService(rewards).build().start()

    val walletTarget get() = "localhost:${walletServer.port}"
    val rewardsTarget get() = "localhost:${rewardsServer.port}"

    fun stop() {
        walletServer.shutdownNow()
        rewardsServer.shutdownNow()
    }
}

@TestConfiguration(proxyBeanMethods = false)
class FakeNeighboursConfiguration {
    @Bean(destroyMethod = "stop")
    fun fakeServers(): FakeServers = FakeServers(FakeWalletService(), FakeRewardsService())

    @Bean
    fun fakeTargets(servers: FakeServers): DynamicPropertyRegistrar = DynamicPropertyRegistrar { registry ->
        registry.add("kazik.grpc.clients.wallet.target") { servers.walletTarget }
        registry.add("kazik.grpc.clients.rewards.target") { servers.rewardsTarget }
    }

    @Bean
    @Primary
    fun scriptedRandomSource(): ScriptedRandomSource = ScriptedRandomSource()
}
