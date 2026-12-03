package ru.pogosian.kazik.games.infrastructure.outbox

import org.apache.kafka.clients.admin.NewTopic
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.kafka.config.TopicBuilder
import org.springframework.kafka.core.KafkaTemplate
import ru.pogosian.kazik.common.infrastructure.outbox.OutboxProperties
import ru.pogosian.kazik.common.infrastructure.outbox.OutboxRelay
import ru.pogosian.kazik.common.infrastructure.outbox.OutboxRepository
import ru.pogosian.kazik.contracts.events.EVENT_PARTITIONS
import ru.pogosian.kazik.contracts.events.JACKPOT_WON_TOPIC
import java.time.Clock

@Configuration
@EnableConfigurationProperties(OutboxProperties::class)
class GamesMessagingConfiguration {
    @Bean
    fun outboxRepository(jdbcClient: JdbcClient): OutboxRepository = OutboxRepository(jdbcClient)

    @Bean
    fun outboxRelay(
        outboxRepository: OutboxRepository,
        kafkaTemplate: KafkaTemplate<String, String>,
        properties: OutboxProperties,
        clock: Clock,
    ): OutboxRelay = OutboxRelay(outboxRepository, kafkaTemplate, properties.toRelayProperties(), clock)

    @Bean
    fun jackpotWonTopic(): NewTopic = TopicBuilder.name(JACKPOT_WON_TOPIC).partitions(EVENT_PARTITIONS).replicas(1).build()
}
