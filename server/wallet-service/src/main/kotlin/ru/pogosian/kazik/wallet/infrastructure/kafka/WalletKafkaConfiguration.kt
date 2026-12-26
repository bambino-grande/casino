package ru.pogosian.kazik.wallet.infrastructure.kafka

import org.apache.kafka.clients.admin.NewTopic
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.kafka.config.TopicBuilder
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.kafka.listener.CommonErrorHandler
import ru.pogosian.kazik.common.infrastructure.messaging.KafkaRetryProperties
import ru.pogosian.kazik.common.infrastructure.messaging.deadLetterErrorHandler
import ru.pogosian.kazik.common.infrastructure.messaging.deadLetterTopic
import ru.pogosian.kazik.contracts.events.EVENT_PARTITIONS
import ru.pogosian.kazik.contracts.events.PAYMENT_SUCCEEDED_TOPIC
import kotlin.time.toKotlinDuration

@Configuration
@EnableConfigurationProperties(KafkaRetryProperties::class)
class WalletKafkaConfiguration {
    @Bean
    fun paymentSucceededTopic(): NewTopic = TopicBuilder.name(PAYMENT_SUCCEEDED_TOPIC).partitions(EVENT_PARTITIONS).replicas(1).build()

    @Bean
    fun paymentSucceededDeadLetterTopic(): NewTopic =
        TopicBuilder.name(deadLetterTopic(PAYMENT_SUCCEEDED_TOPIC)).partitions(EVENT_PARTITIONS).replicas(1).build()

    @Bean
    fun kafkaErrorHandler(kafkaTemplate: KafkaTemplate<String, String>, properties: KafkaRetryProperties): CommonErrorHandler = deadLetterErrorHandler(
        kafkaTemplate,
        properties.attempts,
        properties.initialInterval.toKotlinDuration(),
        properties.maxInterval.toKotlinDuration(),
    )
}
