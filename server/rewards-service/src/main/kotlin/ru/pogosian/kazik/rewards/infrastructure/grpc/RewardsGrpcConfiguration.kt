package ru.pogosian.kazik.rewards.infrastructure.grpc

import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import ru.pogosian.kazik.common.infrastructure.grpc.GrpcServerLifecycle
import ru.pogosian.kazik.common.infrastructure.grpc.GrpcServerProperties
import kotlin.time.toKotlinDuration

@Configuration
@EnableConfigurationProperties(GrpcServerProperties::class)
class RewardsGrpcConfiguration {
    @Bean
    fun grpcServer(properties: GrpcServerProperties, rewardsGrpcService: RewardsGrpcService): GrpcServerLifecycle =
        GrpcServerLifecycle(properties.port, listOf(rewardsGrpcService), properties.shutdownTimeout.toKotlinDuration())
}
