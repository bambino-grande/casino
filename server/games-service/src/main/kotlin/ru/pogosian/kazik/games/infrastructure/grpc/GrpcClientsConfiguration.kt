package ru.pogosian.kazik.games.infrastructure.grpc

import io.grpc.ManagedChannel
import io.grpc.ManagedChannelBuilder
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import ru.pogosian.kazik.contracts.rewards.v1.RewardsGrpcKt
import ru.pogosian.kazik.contracts.wallet.v1.WalletGrpcKt
import java.util.concurrent.TimeUnit

@Configuration
@EnableConfigurationProperties(GrpcClientProperties::class)
class GrpcClientsConfiguration {
    @Bean(destroyMethod = "shutdown")
    fun walletChannel(properties: GrpcClientProperties): ManagedChannel = channel(properties.wallet.target)

    @Bean(destroyMethod = "shutdown")
    fun rewardsChannel(properties: GrpcClientProperties): ManagedChannel = channel(properties.rewards.target)

    @Bean
    fun walletStub(walletChannel: ManagedChannel): WalletGrpcKt.WalletCoroutineStub = WalletGrpcKt.WalletCoroutineStub(walletChannel)

    @Bean
    fun rewardsStub(rewardsChannel: ManagedChannel): RewardsGrpcKt.RewardsCoroutineStub = RewardsGrpcKt.RewardsCoroutineStub(rewardsChannel)

    private fun channel(target: String): ManagedChannel = ManagedChannelBuilder.forTarget(target)
        .usePlaintext()
        .keepAliveTime(30, TimeUnit.SECONDS)
        .keepAliveTimeout(5, TimeUnit.SECONDS)
        .build()
}
