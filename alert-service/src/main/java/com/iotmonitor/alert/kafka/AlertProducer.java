package com.iotmonitor.alert.kafka;

import com.iotmonitor.alert.event.AlertCreatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Component
@RequiredArgsConstructor
public class AlertProducer {

    private final KafkaTemplate<Object, Object> kafkaTemplate;
    private final JsonMapper objectMapper;

    @Value("${alert.kafka.topics.alerts}")
    private String alertsTopic;

    /** Publishes created alerts for Notification Service and other downstream consumers. */
    public void publish(AlertCreatedEvent event) {
        try {
            kafkaTemplate.send(alertsTopic, event.sensorId(), objectMapper.writeValueAsString(event));
        } catch (JacksonException ex) {
            log.warn("Failed to serialize alert event {}", event, ex);
        }
    }
}
