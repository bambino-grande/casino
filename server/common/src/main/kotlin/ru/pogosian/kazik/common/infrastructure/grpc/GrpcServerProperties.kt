package ru.pogosian.kazik.common.infrastructure.grpc

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

@ConfigurationProperties(prefix = "kazik.grpc.server")
data class GrpcServerProperties(val port: Int, val shutdownTimeout: Duration)
