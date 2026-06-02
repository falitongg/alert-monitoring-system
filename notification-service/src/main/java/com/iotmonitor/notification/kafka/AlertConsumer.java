package com.iotmonitor.notification.kafka;

import com.iotmonitor.notification.model.Alert;
import com.iotmonitor.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Consumes AlertCreatedEvent from the {@code alerts} topic and triggers notification. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlertConsumer {

    private final NotificationService notificationService;
    private final JsonMapper objectMapper;

    @KafkaListener(topics = "${notification.kafka.topics.alerts}")
    public void consume(String payload) {
        try {
            notificationService.process(objectMapper.readValue(payload, Alert.class));
        } catch (JacksonException ex) {
            log.warn("Skipping invalid alerts payload: {}", payload, ex);
        }
    }
}