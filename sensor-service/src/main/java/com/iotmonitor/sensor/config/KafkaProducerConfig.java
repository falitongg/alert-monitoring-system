package com.iotmonitor.sensor.config;

import com.iotmonitor.sensor.kafka.LimitChangedEvent;
import java.util.HashMap;
import java.util.Map;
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

@Configuration
public class KafkaProducerConfig {

    @Bean
    public ProducerFactory<String, LimitChangedEvent> limitChangeProducerFactory(
            @Value("${spring.kafka.bootstrap-servers}") String bootstrapServers,
            JsonMapper jsonMapper) {

        Map<String, Object> props = new HashMap<>();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ProducerConfig.ACKS_CONFIG, "all");
        props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        props.put(ProducerConfig.RETRIES_CONFIG, Integer.MAX_VALUE);
        props.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 5);
        props.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 120_000);

        var valueSerializer = new JacksonJsonSerializer<LimitChangedEvent>(jsonMapper);
        valueSerializer.setAddTypeInfo(false);

        return new DefaultKafkaProducerFactory<>(props, new StringSerializer(), valueSerializer);
    }

    @Bean
    public KafkaTemplate<String, LimitChangedEvent> limitChangeKafkaTemplate(
            ProducerFactory<String, LimitChangedEvent> limitChangeProducerFactory) {
        return new KafkaTemplate<>(limitChangeProducerFactory);
    }

    @Bean
    public NewTopic limitChangesTopic(
            @Value("${app.kafka.topics.limit-changes}") String topic,
            @Value("${app.kafka.topics.limit-changes-partitions:3}") int partitions,
            @Value("${app.kafka.topics.limit-changes-replicas:1}") short replicas) {
        return TopicBuilder.name(topic)
                .partitions(partitions)
                .replicas(replicas)
                .build();
    }
}
