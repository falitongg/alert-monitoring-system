package com.iotmonitor.alert.kafka;

import com.iotmonitor.alert.event.SensorReadingEvent;
import com.iotmonitor.alert.exception.InvalidAlertEventException;
import com.iotmonitor.alert.service.AlertService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Component
@RequiredArgsConstructor
public class SensorConsumer {

    private final AlertService alertService;
    private final ObjectMapper objectMapper;

    // TODO: When Ingestion Service is ready, keep this consumer and align SensorReadingEvent with its published schema.
    @KafkaListener(topics = "${alert.kafka.topics.sensor-data}")
    public void consume(String payload) {
        try {
            alertService.processReading(objectMapper.readValue(payload, SensorReadingEvent.class));
        } catch (JacksonException ex) {
            log.warn("Skipping invalid sensor-data payload: {}", payload, ex);
        } catch (InvalidAlertEventException ex) {
            log.warn("Skipping invalid sensor-data event: {}", payload, ex);
        }
    }
}
