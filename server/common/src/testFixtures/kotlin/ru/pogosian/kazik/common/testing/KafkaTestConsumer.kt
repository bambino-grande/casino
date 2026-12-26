package ru.pogosian.kazik.common.testing

import org.apache.kafka.clients.consumer.ConsumerConfig
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.apache.kafka.clients.consumer.KafkaConsumer
import org.apache.kafka.common.serialization.StringDeserializer
import java.time.Duration
import java.util.UUID

fun readTopic(bootstrapServers: String, topic: String, until: (List<ConsumerRecord<String, String>>) -> Boolean): List<ConsumerRecord<String, String>> {
    val properties = mapOf(
        ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG to bootstrapServers,
        ConsumerConfig.GROUP_ID_CONFIG to "test-" + UUID.randomUUID(),
        ConsumerConfig.AUTO_OFFSET_RESET_CONFIG to "earliest",
        ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG to StringDeserializer::class.java,
        ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG to StringDeserializer::class.java,
    )
    KafkaConsumer<String, String>(properties).use { consumer ->
        consumer.subscribe(listOf(topic))
        val records = mutableListOf<ConsumerRecord<String, String>>()
        val deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos()
        while (!until(records) && System.nanoTime() < deadline) {
            records += consumer.poll(Duration.ofMillis(500))
        }
        return records
    }
}
