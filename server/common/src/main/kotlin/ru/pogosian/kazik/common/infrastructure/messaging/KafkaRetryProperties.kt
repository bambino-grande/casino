package ru.pogosian.kazik.common.infrastructure.messaging

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

@ConfigurationProperties(prefix = "kazik.kafka.retry")
data class KafkaRetryProperties(val attempts: Int, val initialInterval: Duration, val maxInterval: Duration)
