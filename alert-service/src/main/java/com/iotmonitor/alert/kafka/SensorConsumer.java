package com.iotmonitor.alert.kafka;

import com.iotmonitor.alert.event.SensorReadingEvent;
import com.iotmonitor.alert.exception.InvalidAlertEventException;
import com.iotmonitor.alert.service.AlertService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Component
@RequiredArgsConstructor
public class SensorConsumer {

    private final AlertService alertService;
    private final JsonMapper objectMapper;

    /** Handles new sensor readings and asks AlertService whether they exceed a limit. */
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
