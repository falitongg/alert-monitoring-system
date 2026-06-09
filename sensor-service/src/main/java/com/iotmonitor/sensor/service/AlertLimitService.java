package com.iotmonitor.sensor.service;

import com.iotmonitor.sensor.dto.AlertLimitRequest;
import com.iotmonitor.sensor.dto.AlertLimitResponse;
import com.iotmonitor.sensor.dto.AlertLimitUpdateRequest;
import com.iotmonitor.sensor.exception.ConflictException;
import com.iotmonitor.sensor.exception.NotFoundException;
import com.iotmonitor.sensor.kafka.LimitProducer;
import com.iotmonitor.sensor.model.AlertLimit;
import com.iotmonitor.sensor.model.Sensor;
import com.iotmonitor.sensor.repository.AlertLimitRepository;
import com.iotmonitor.sensor.repository.SensorRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AlertLimitService {

    private final AlertLimitRepository alertLimitRepository;
    private final SensorRepository sensorRepository;
    private final SensorMapper mapper;
    private final LimitProducer limitProducer;

    @Transactional
    public AlertLimitResponse createAlertLimit(AlertLimitRequest request) {
        alertLimitRepository.findByName(request.name()).ifPresent(limit -> {
            throw new ConflictException("Alert limit already exists: " + request.name());
        });
        AlertLimit limit = new AlertLimit(request.name(), request.type(), request.threshold());
        return mapper.toAlertLimitResponse(alertLimitRepository.save(limit));
    }

    @Transactional(readOnly = true)
    public List<AlertLimitResponse> listAlertLimits() {
        return alertLimitRepository.findAll().stream().map(mapper::toAlertLimitResponse).toList();
    }

    @Transactional(readOnly = true)
    public AlertLimitResponse getAlertLimit(Long id) {
        return mapper.toAlertLimitResponse(findAlertLimit(id));
    }

    @Transactional
    public AlertLimitResponse updateAlertLimit(Long id, AlertLimitUpdateRequest request) {
        AlertLimit limit = findAlertLimit(id);
        if (request.name() != null && !request.name().isBlank()) {
            alertLimitRepository.findByName(request.name()).ifPresent(existing -> {
                if (!existing.getId().equals(id)) {
                    throw new ConflictException("Alert limit already exists: " + request.name());
                }
            });
            limit.setName(request.name());
        }
        if (request.threshold() != null) {
            limit.setThreshold(request.threshold());
        }
        publishLimitForAssignedSensors(limit);
        return mapper.toAlertLimitResponse(limit);
    }

    @Transactional
    public void deleteAlertLimit(Long id) {
        if (sensorRepository.existsByAlertLimitId(id)) {
            throw new ConflictException("Alert limit is used by sensors: " + id);
        }
        alertLimitRepository.delete(findAlertLimit(id));
    }

    private void publishLimitForAssignedSensors(AlertLimit limit) {
        for (Sensor sensor : sensorRepository.findByAlertLimitId(limit.getId())) {
            if (sensor.isActive()) {
                limitProducer.publishUpsert(sensor);
            }
        }
    }

    private AlertLimit findAlertLimit(Long id) {
        return alertLimitRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Alert limit not found: " + id));
    }
}
