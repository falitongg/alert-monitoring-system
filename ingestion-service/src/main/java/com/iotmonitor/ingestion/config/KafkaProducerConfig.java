package com.iotmonitor.ingestion.config;

import com.iotmonitor.ingestion.model.SensorReadingInterface;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.serializer.JacksonJsonSerializer;
import tools.jackson.databind.json.JsonMapper;

import java.util.HashMap;
import java.util.Map;

/**
 * Kafka producer wiring (Spring Boot 4 / Jackson 3).
 * Reuses the autoconfigured JsonMapper (ISO-8601 dates, JavaTime built in).
 */
@Configuration
public class KafkaProducerConfig {

    @Bean
    public ProducerFactory<String, SensorReadingInterface> producerFactory(
            @Value("${spring.kafka.bootstrap-servers}") String bootstrapServers,
            JsonMapper jsonMapper) {

        Map<String, Object> props = new HashMap<>();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ProducerConfig.ACKS_CONFIG, "all");
        props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        props.put(ProducerConfig.RETRIES_CONFIG, Integer.MAX_VALUE);
        props.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 5);
        props.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 120_000);

        var valueSerializer = new JacksonJsonSerializer<SensorReadingInterface>(jsonMapper);
        valueSerializer.setAddTypeInfo(false);

        return new DefaultKafkaProducerFactory<>(props, new StringSerializer(), valueSerializer);
    }

    @Bean
    public KafkaTemplate<String, SensorReadingInterface> kafkaTemplate(
            ProducerFactory<String, SensorReadingInterface> producerFactory) {
        return new KafkaTemplate<>(producerFactory);
    }

    /**
     * Declares the [sensor-data] topic so the service self-provisions it via KafkaAdmin.
     * Replication factor defaults to 1 for local/dev only; set to >= 3 in production.
     */
    @Bean
    public NewTopic sensorDataTopic(
            @Value("${app.kafka.topics.sensor-data}") String topic,
            @Value("${app.kafka.topics.sensor-data-partitions:3}") int partitions,
            @Value("${app.kafka.topics.sensor-data-replicas:1}") short replicas) {
        return TopicBuilder.name(topic)
                .partitions(partitions)
                .replicas(replicas)
                .build();
    }
}