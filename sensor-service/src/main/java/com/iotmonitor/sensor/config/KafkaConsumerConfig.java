package com.iotmonitor.sensor.config;

import com.iotmonitor.sensor.exception.InvalidReadingException;
import com.iotmonitor.sensor.exception.NotFoundException;
import com.iotmonitor.sensor.kafka.SensorDataMessage;
import java.util.HashMap;
import java.util.Map;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.JacksonJsonDeserializer;
import org.springframework.util.backoff.FixedBackOff;
import tools.jackson.databind.json.JsonMapper;

/**
 * Kafka consumer wiring for the [sensor-data] topic (Spring Boot 4 / Jackson 3).
 * Deserializes into a fixed type with no type headers to match the producer's addTypeInfo(false).
 */
@Configuration
@EnableKafka
public class KafkaConsumerConfig {

    @Bean
    public ConsumerFactory<String, SensorDataMessage> consumerFactory(
            @Value("${spring.kafka.bootstrap-servers}") String bootstrapServers,
            @Value("${spring.kafka.consumer.group-id}") String groupId,
            @Value("${spring.kafka.consumer.auto-offset-reset:earliest}") String autoOffsetReset,
            JsonMapper jsonMapper) {

        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, autoOffsetReset);

        var valueDeserializer = new JacksonJsonDeserializer<>(SensorDataMessage.class, jsonMapper);
        valueDeserializer.setUseTypeHeaders(false);

        return new DefaultKafkaConsumerFactory<>(props, new StringDeserializer(), valueDeserializer);
    }

    /**
     * Treats business errors (unknown/inactive/type-mismatch sensor) as non-retryable to avoid
     * poison-pill loops; transient errors fall back to the default short retry.
     */
    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, SensorDataMessage> kafkaListenerContainerFactory(
            ConsumerFactory<String, SensorDataMessage> consumerFactory) {

        var factory = new ConcurrentKafkaListenerContainerFactory<String, SensorDataMessage>();
        factory.setConsumerFactory(consumerFactory);

        var errorHandler = new DefaultErrorHandler(new FixedBackOff(1_000L, 2L));
        errorHandler.addNotRetryableExceptions(NotFoundException.class, InvalidReadingException.class);
        factory.setCommonErrorHandler(errorHandler);

        return factory;
    }
}