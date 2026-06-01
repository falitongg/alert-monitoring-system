package com.iotmonitor.alert.service;

import com.iotmonitor.alert.event.LimitChangeOperation;
import com.iotmonitor.alert.event.LimitChangedEvent;
import com.iotmonitor.alert.exception.InvalidAlertEventException;
import com.iotmonitor.alert.model.AlertLimitSnapshot;
import com.iotmonitor.alert.repository.AlertLimitSnapshotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AlertLimitService {

    private final AlertLimitSnapshotRepository limitRepository;

    @Transactional
    public void applyLimitChange(LimitChangedEvent event) {
        validate(event);
        LimitChangeOperation operation = event.operation() != null ? event.operation() : LimitChangeOperation.UPSERT;

        if (operation == LimitChangeOperation.DELETE) {
            limitRepository.deleteBySensorId(event.sensorId());
            log.info("Deleted alert limit snapshot for sensor {}", event.sensorId());
            return;
        }

        AlertLimitSnapshot limit = limitRepository.findBySensorId(event.sensorId())
                .orElseGet(() -> new AlertLimitSnapshot(event.sensorId(), event.type(), event.threshold()));
        limit.setType(event.type());
        limit.setThreshold(event.threshold());
        limitRepository.save(limit);
        log.info("Upserted alert limit snapshot for sensor {} with threshold {}", event.sensorId(), event.threshold());
    }

    private void validate(LimitChangedEvent event) {
        if (event == null || event.sensorId() == null || event.sensorId().isBlank()) {
            throw new InvalidAlertEventException("Limit change sensorId is required");
        }
        if (event.operation() == LimitChangeOperation.DELETE) {
            return;
        }
        if (event.type() == null) {
            throw new InvalidAlertEventException("Limit change type is required");
        }
        if (event.threshold() == null) {
            throw new InvalidAlertEventException("Limit change threshold is required");
        }
    }
}
