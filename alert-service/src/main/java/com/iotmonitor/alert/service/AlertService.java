package com.iotmonitor.alert.service;

import com.iotmonitor.alert.dto.AlertResponse;
import com.iotmonitor.alert.event.SensorReadingEvent;
import com.iotmonitor.alert.exception.InvalidAlertEventException;
import com.iotmonitor.alert.exception.NotFoundException;
import com.iotmonitor.alert.model.Alert;
import com.iotmonitor.alert.model.AlertLimitSnapshot;
import com.iotmonitor.alert.model.AlertStatus;
import com.iotmonitor.alert.observer.SensorEventPublisher;
import com.iotmonitor.alert.repository.AlertLimitSnapshotRepository;
import com.iotmonitor.alert.repository.AlertRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AlertService {

    private final AlertRepository alertRepository;
    private final AlertLimitSnapshotRepository limitRepository;
    private final AlertMapper mapper;
    private final SensorEventPublisher eventPublisher;

    @Transactional
    public Optional<AlertResponse> processReading(SensorReadingEvent event) {
        validate(event);
        AlertLimitSnapshot limit = limitRepository.findBySensorId(event.sensorId())
                .orElse(null);
        if (limit == null) {
            log.debug("No alert limit snapshot for sensor {}, skipping reading", event.sensorId());
            return Optional.empty();
        }
        if (limit.getType() != event.type()) {
            log.warn("Limit type {} does not match reading type {} for sensor {}",
                    limit.getType(), event.type(), event.sensorId());
            return Optional.empty();
        }
        if (event.value() <= limit.getThreshold()) {
            return Optional.empty();
        }

        Alert alert = new Alert(
                event.sensorId(),
                event.type(),
                event.value(),
                limit.getThreshold(),
                event.recordedAt() != null ? event.recordedAt() : Instant.now());
        Alert saved = alertRepository.save(alert);
        // Observer pattern: hand the alert to the Subject, which fans it out to all
        // observers (audit log, Kafka publish). AlertService no longer knows about Kafka.
        eventPublisher.notifyAlertCreated(saved);
        return Optional.of(mapper.toResponse(saved));
    }

    @Transactional(readOnly = true)
    public List<AlertResponse> listAlerts() {
        return alertRepository.findAll().stream().map(mapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<AlertResponse> listActiveAlerts() {
        return alertRepository.findByStatusOrderByCreatedAtDesc(AlertStatus.ACTIVE).stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional
    public AlertResponse resolveAlert(Long id) {
        Alert alert = alertRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Alert not found: " + id));
        alert.setStatus(AlertStatus.RESOLVED);
        alert.setResolvedAt(Instant.now());
        return mapper.toResponse(alert);
    }

    private void validate(SensorReadingEvent event) {
        if (event == null || event.sensorId() == null || event.sensorId().isBlank()) {
            throw new InvalidAlertEventException("Reading sensorId is required");
        }
        if (event.type() == null) {
            throw new InvalidAlertEventException("Reading type is required");
        }
        if (event.value() == null) {
            throw new InvalidAlertEventException("Reading value is required");
        }
    }
}