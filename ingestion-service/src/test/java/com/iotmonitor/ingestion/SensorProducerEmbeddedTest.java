package com.iotmonitor.ingestion;

import com.iotmonitor.ingestion.kafka.SensorProducer;
import com.iotmonitor.ingestion.model.SensorReading;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Boots an in-memory Kafka broker (no Docker) and verifies the reading is published. */
@SpringBootTest(properties = "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}")
@EmbeddedKafka(partitions = 3, topics = "sensor-data")
class SensorProducerEmbeddedTest {

    @Autowired SensorProducer producer;

    /** Registered by @EmbeddedKafka at runtime; IDE inspection flag is cosmetic. */
    @SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
    @Autowired EmbeddedKafkaBroker broker;

    @Value("${app.kafka.topics.sensor-data}") String topic;

    @Test
    void publishesReadingKeyedBySensorId() {
        Map<String, Object> props =
                KafkaTestUtils.consumerProps(broker.getBrokersAsString(), "test-grp", true);

        var cf = new DefaultKafkaConsumerFactory<>(
                props, new StringDeserializer(), new StringDeserializer());

        try (Consumer<String, String> consumer = cf.createConsumer()) {
            broker.consumeFromEmbeddedTopics(consumer, topic);

            producer.send(new SensorReading("temp-zone-1", "temp", 21.5, LocalDateTime.now()));

            ConsumerRecord<String, String> rec =
                    KafkaTestUtils.getSingleRecord(consumer, topic, Duration.ofSeconds(5));

            assertThat(rec.key()).isEqualTo("temp-zone-1");
            assertThat(rec.value()).contains("\"type\":\"temp\"");
        }
    }
}