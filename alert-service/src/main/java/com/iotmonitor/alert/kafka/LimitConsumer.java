package com.iotmonitor.alert.kafka;

import com.iotmonitor.alert.event.LimitChangedEvent;
import com.iotmonitor.alert.exception.InvalidAlertEventException;
import com.iotmonitor.alert.service.AlertLimitService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Component
@RequiredArgsConstructor
public class LimitConsumer {

    private final AlertLimitService alertLimitService;
    private final JsonMapper objectMapper;

    /** Keeps Alert Service's local limit snapshots in sync with Sensor Service. */
    @KafkaListener(topics = "${alert.kafka.topics.limit-changes}")
    public void onMessage(String payload) {
        try {
            alertLimitService.applyLimitChange(objectMapper.readValue(payload, LimitChangedEvent.class));
        } catch (JacksonException ex) {
            log.warn("Skipping invalid limit-changes payload: {}", payload, ex);
        } catch (InvalidAlertEventException ex) {
            log.warn("Skipping invalid limit-changes event: {}", payload, ex);
        }
    }
}
