package com.iotmonitor.sensor.service;

import com.iotmonitor.sensor.dto.SensorRequest;
import com.iotmonitor.sensor.dto.SensorResponse;
import com.iotmonitor.sensor.dto.SensorUpdateRequest;
import com.iotmonitor.sensor.exception.ConflictException;
import com.iotmonitor.sensor.exception.InvalidReadingException;
import com.iotmonitor.sensor.exception.NotFoundException;
import com.iotmonitor.sensor.kafka.LimitProducer;
import com.iotmonitor.sensor.model.AlertLimit;
import com.iotmonitor.sensor.model.Area;
import com.iotmonitor.sensor.model.Sensor;
import com.iotmonitor.common.model.SensorType;
import com.iotmonitor.sensor.repository.AlertLimitRepository;
import com.iotmonitor.sensor.repository.AreaRepository;
import com.iotmonitor.sensor.repository.SensorReadingRepository;
import com.iotmonitor.sensor.repository.SensorRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SensorCatalogService {

    private final SensorRepository sensorRepository;
    private final AreaRepository areaRepository;
    private final AlertLimitRepository alertLimitRepository;
    private final SensorReadingRepository readingRepository;
    private final SensorMapper mapper;
    private final LimitProducer limitProducer;

    @Transactional
    public SensorResponse createSensor(SensorRequest request) {
        if (sensorRepository.existsByExternalId(request.externalId())) {
            throw new ConflictException("Sensor already exists: " + request.externalId());
        }

        Sensor sensor = new Sensor();
        sensor.setExternalId(request.externalId());
        sensor.setName(request.name());
        sensor.setType(request.type());
        sensor.setArea(findAreaIfPresent(request.areaId()));
        AlertLimit alertLimit = findAlertLimitIfPresent(request.alertLimitId());
        validateLimitForSensor(request.type(), alertLimit);
        sensor.setAlertLimit(alertLimit);
        sensor.setActive(request.active() == null || request.active());
        Sensor saved = sensorRepository.save(sensor);
        publishLimitState(saved);
        return mapper.toSensorResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<SensorResponse> listSensors() {
        return sensorRepository.findAll().stream().map(mapper::toSensorResponse).toList();
    }

    @Transactional(readOnly = true)
    public SensorResponse getSensor(String externalId) {
        return mapper.toSensorResponse(findSensor(externalId));
    }

    @Transactional
    public SensorResponse updateSensor(String externalId, SensorUpdateRequest request) {
        Sensor sensor = findSensor(externalId);
        if (request.name() != null && !request.name().isBlank()) {
            sensor.setName(request.name());
        }
        if (request.areaId() != null) {
            sensor.setArea(findArea(request.areaId()));
        }
        if (request.alertLimitId() != null) {
            AlertLimit alertLimit = findAlertLimit(request.alertLimitId());
            validateLimitForSensor(sensor.getType(), alertLimit);
            sensor.setAlertLimit(alertLimit);
        }
        if (request.active() != null) {
            sensor.setActive(request.active());
        }
        publishLimitState(sensor);
        return mapper.toSensorResponse(sensor);
    }

    @Transactional
    public SensorResponse setSensorArea(String externalId, Long areaId) {
        Sensor sensor = findSensor(externalId);
        sensor.setArea(findArea(areaId));
        return mapper.toSensorResponse(sensor);
    }

    @Transactional
    public SensorResponse setSensorAlertLimit(String externalId, Long alertLimitId) {
        Sensor sensor = findSensor(externalId);
        AlertLimit alertLimit = findAlertLimit(alertLimitId);
        validateLimitForSensor(sensor.getType(), alertLimit);
        sensor.setAlertLimit(alertLimit);
        publishLimitState(sensor);
        return mapper.toSensorResponse(sensor);
    }

    @Transactional
    public SensorResponse setSensorActive(String externalId, boolean active) {
        Sensor sensor = findSensor(externalId);
        sensor.setActive(active);
        publishLimitState(sensor);
        return mapper.toSensorResponse(sensor);
    }

    @Transactional
    public void deleteSensor(String externalId) {
        Sensor sensor = findSensor(externalId);
        limitProducer.publishDelete(sensor.getExternalId());
        readingRepository.deleteBySensorExternalId(externalId);
        sensorRepository.delete(sensor);
    }

    private void publishLimitState(Sensor sensor) {
        if (!sensor.isActive() || sensor.getAlertLimit() == null) {
            limitProducer.publishDelete(sensor.getExternalId());
            return;
        }
        limitProducer.publishUpsert(sensor);
    }

    private Sensor findSensor(String externalId) {
        return sensorRepository.findByExternalId(externalId)
                .orElseThrow(() -> new NotFoundException("Sensor not found: " + externalId));
    }

    private Area findArea(Long id) {
        return areaRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Area not found: " + id));
    }

    private Area findAreaIfPresent(Long id) {
        return id == null ? null : findArea(id);
    }

    private AlertLimit findAlertLimit(Long id) {
        return alertLimitRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Alert limit not found: " + id));
    }

    private AlertLimit findAlertLimitIfPresent(Long id) {
        return id == null ? null : findAlertLimit(id);
    }

    private void validateLimitForSensor(SensorType sensorType, AlertLimit limit) {
        if (limit != null && limit.getType() != sensorType) {
            throw new InvalidReadingException("Alert limit type does not match sensor type");
        }
    }

    @Transactional(readOnly = true)
    public List<SensorResponse> searchSensors(String name, String area) {
        return sensorRepository.search(blankToNull(name), blankToNull(area)).stream()
                .map(mapper::toSensorResponse)
                .toList();
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
