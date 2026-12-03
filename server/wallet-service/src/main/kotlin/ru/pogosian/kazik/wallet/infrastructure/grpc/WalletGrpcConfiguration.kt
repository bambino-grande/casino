package ru.pogosian.kazik.wallet.infrastructure.grpc

import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import ru.pogosian.kazik.common.infrastructure.grpc.GrpcServerLifecycle
import ru.pogosian.kazik.common.infrastructure.grpc.GrpcServerProperties
import kotlin.time.toKotlinDuration

@Configuration
@EnableConfigurationProperties(GrpcServerProperties::class)
class WalletGrpcConfiguration {
    @Bean
    fun grpcServer(properties: GrpcServerProperties, walletGrpcService: WalletGrpcService): GrpcServerLifecycle =
        GrpcServerLifecycle(properties.port, listOf(walletGrpcService), properties.shutdownTimeout.toKotlinDuration())
}
