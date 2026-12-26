package ru.pogosian.kazik.common.testing

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Bean
import org.springframework.security.oauth2.jwt.BadJwtException
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.testcontainers.kafka.KafkaContainer
import org.testcontainers.postgresql.PostgreSQLContainer

const val POSTGRES_IMAGE = "postgres:18"
const val KAFKA_IMAGE = "apache/kafka:4.1.0"

@TestConfiguration(proxyBeanMethods = false)
class KazikTestContainers {
    @Bean
    @ServiceConnection
    fun postgres(): PostgreSQLContainer = PostgreSQLContainer(POSTGRES_IMAGE)

    @Bean
    @ServiceConnection
    fun kafka(): KafkaContainer = KafkaContainer(KAFKA_IMAGE)

    @Bean
    fun jwtDecoder(): JwtDecoder = JwtDecoder { throw BadJwtException("tests authenticate with mock JWTs") }
}
