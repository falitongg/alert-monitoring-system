package com.iotmonitor.sensor.service;

import com.iotmonitor.sensor.dto.AlertLimitRequest;
import com.iotmonitor.sensor.dto.AlertLimitResponse;
import com.iotmonitor.sensor.dto.AlertLimitUpdateRequest;
import com.iotmonitor.sensor.dto.AreaRequest;
import com.iotmonitor.sensor.dto.AreaResponse;
import com.iotmonitor.sensor.dto.AreaUpdateRequest;
import com.iotmonitor.sensor.dto.SensorReadingDto;
import com.iotmonitor.sensor.dto.SensorReadingResponse;
import com.iotmonitor.sensor.dto.SensorRequest;
import com.iotmonitor.sensor.dto.SensorResponse;
import com.iotmonitor.sensor.dto.SensorUpdateRequest;
import com.iotmonitor.sensor.exception.ConflictException;
import com.iotmonitor.sensor.exception.InvalidReadingException;
import com.iotmonitor.sensor.exception.NotFoundException;
import com.iotmonitor.sensor.factory.SensorReadingFactory;
import com.iotmonitor.sensor.model.AlertLimit;
import com.iotmonitor.sensor.model.Area;
import com.iotmonitor.sensor.model.Sensor;
import com.iotmonitor.sensor.model.SensorReading;
import com.iotmonitor.sensor.repository.AlertLimitRepository;
import com.iotmonitor.sensor.repository.AreaRepository;
import com.iotmonitor.sensor.repository.SensorReadingRepository;
import com.iotmonitor.sensor.repository.SensorRepository;
import com.iotmonitor.sensor.repository.SensorSearchRepository;
import com.iotmonitor.sensor.search.SensorQueryBuilder;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SensorService {

    private final SensorRepository sensorRepository;
    private final AreaRepository areaRepository;
    private final AlertLimitRepository alertLimitRepository;
    private final SensorReadingRepository readingRepository;
    private final SensorSearchRepository searchRepository;
    private final SensorReadingFactory readingFactory;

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
        return toSensorResponse(sensorRepository.save(sensor));
    }

    @Transactional(readOnly = true)
    public List<SensorResponse> listSensors() {
        return sensorRepository.findAll().stream().map(this::toSensorResponse).toList();
    }

    @Transactional(readOnly = true)
    public SensorResponse getSensor(String externalId) {
        return toSensorResponse(findSensor(externalId));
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
        return toSensorResponse(sensor);
    }

    @Transactional
    public SensorResponse setSensorArea(String externalId, Long areaId) {
        Sensor sensor = findSensor(externalId);
        sensor.setArea(findArea(areaId));
        return toSensorResponse(sensor);
    }

    @Transactional
    public SensorResponse setSensorAlertLimit(String externalId, Long alertLimitId) {
        Sensor sensor = findSensor(externalId);
        AlertLimit alertLimit = findAlertLimit(alertLimitId);
        validateLimitForSensor(sensor.getType(), alertLimit);
        sensor.setAlertLimit(alertLimit);
        // TODO: Publish sensor limit assignment to Kafka topic limit-changes.
        return toSensorResponse(sensor);
    }

    @Transactional
    public SensorResponse setSensorActive(String externalId, boolean active) {
        Sensor sensor = findSensor(externalId);
        sensor.setActive(active);
        return toSensorResponse(sensor);
    }

    @Transactional
    public void deleteSensor(String externalId) {
        Sensor sensor = findSensor(externalId);
        readingRepository.deleteBySensorExternalId(externalId);
        sensorRepository.delete(sensor);
    }

    @Transactional
    public AreaResponse createArea(AreaRequest request) {
        areaRepository.findByName(request.name()).ifPresent(area -> {
            throw new ConflictException("Area already exists: " + request.name());
        });
        return toAreaResponse(areaRepository.save(new Area(request.name(), request.description())));
    }

    @Transactional(readOnly = true)
    public List<AreaResponse> listAreas() {
        return areaRepository.findAll().stream().map(this::toAreaResponse).toList();
    }

    @Transactional(readOnly = true)
    public AreaResponse getArea(Long id) {
        return toAreaResponse(findArea(id));
    }

    @Transactional
    public AreaResponse updateArea(Long id, AreaUpdateRequest request) {
        Area area = findArea(id);
        if (request.name() != null && !request.name().isBlank()) {
            areaRepository.findByName(request.name()).ifPresent(existing -> {
                if (!existing.getId().equals(id)) {
                    throw new ConflictException("Area already exists: " + request.name());
                }
            });
            area.setName(request.name());
        }
        if (request.description() != null) {
            area.setDescription(request.description());
        }
        return toAreaResponse(area);
    }

    @Transactional
    public void deleteArea(Long id) {
        if (sensorRepository.existsByAreaId(id)) {
            throw new ConflictException("Area is used by sensors: " + id);
        }
        areaRepository.delete(findArea(id));
    }

    @Transactional
    public AlertLimitResponse createAlertLimit(AlertLimitRequest request) {
        alertLimitRepository.findByName(request.name()).ifPresent(limit -> {
            throw new ConflictException("Alert limit already exists: " + request.name());
        });
        AlertLimit limit = new AlertLimit(request.name(), request.type(), request.threshold());
        // TODO: Publish created limit to Kafka topic limit-changes after persisting it.
        return toAlertLimitResponse(alertLimitRepository.save(limit));
    }

    @Transactional(readOnly = true)
    public List<AlertLimitResponse> listAlertLimits() {
        return alertLimitRepository.findAll().stream().map(this::toAlertLimitResponse).toList();
    }

    @Transactional(readOnly = true)
    public AlertLimitResponse getAlertLimit(Long id) {
        return toAlertLimitResponse(findAlertLimit(id));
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
        // TODO: Publish updated limit to Kafka topic limit-changes.
        return toAlertLimitResponse(limit);
    }

    @Transactional
    public void deleteAlertLimit(Long id) {
        if (sensorRepository.existsByAlertLimitId(id)) {
            throw new ConflictException("Alert limit is used by sensors: " + id);
        }
        // TODO: Publish deleted limit to Kafka topic limit-changes.
        alertLimitRepository.delete(findAlertLimit(id));
    }

    @Transactional
    public SensorReadingResponse processReading(SensorReadingDto dto) {
        // TODO: Call this from SensorReadingConsumer when Kafka sensor-data is enabled.
        Sensor sensor = findSensor(dto.sensorId());
        if (!sensor.isActive()) {
            throw new InvalidReadingException("Sensor is inactive: " + dto.sensorId());
        }
        if (sensor.getType() != dto.type()) {
            throw new InvalidReadingException("Reading type does not match sensor type: " + dto.sensorId());
        }

        Instant recordedAt = dto.recordedAt() != null ? dto.recordedAt() : Instant.now();
        SensorReading reading = readingFactory.create(sensor, dto.type(), dto.value(), recordedAt);
        // TODO: Store current value in Hazelcast and history in Elasticsearch.
        return toReadingResponse(readingRepository.save(reading));
    }

    @Transactional(readOnly = true)
    public SensorReadingResponse getCurrentReading(String sensorId) {
        findSensor(sensorId);
        // TODO: Read current sensor value from Hazelcast instead of PostgreSQL.
        return searchRepository.findCurrent(sensorId)
                .map(this::toReadingResponse)
                .orElseThrow(() -> new NotFoundException("No readings for sensor: " + sensorId));
    }

    @Transactional(readOnly = true)
    public List<SensorReadingResponse> getHistory(String sensorId, Instant from, Instant to) {
        findSensor(sensorId);
        SensorQueryBuilder.HistoryRange range = new SensorQueryBuilder().from(from).to(to).build();
        // TODO: Read historical sensor values from Elasticsearch when search storage is added.
        return searchRepository.findHistory(sensorId, range.from(), range.to()).stream()
                .map(this::toReadingResponse)
                .toList();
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

    private void validateLimitForSensor(com.iotmonitor.sensor.model.SensorType sensorType, AlertLimit limit) {
        if (limit != null && limit.getType() != sensorType) {
            throw new InvalidReadingException("Alert limit type does not match sensor type");
        }
    }

    private SensorResponse toSensorResponse(Sensor sensor) {
        return new SensorResponse(
                sensor.getId(),
                sensor.getExternalId(),
                sensor.getName(),
                sensor.getType(),
                toAreaResponse(sensor.getArea()),
                toAlertLimitResponse(sensor.getAlertLimit()),
                sensor.isActive());
    }

    private AreaResponse toAreaResponse(Area area) {
        return area == null ? null : new AreaResponse(area.getId(), area.getName(), area.getDescription());
    }

    private AlertLimitResponse toAlertLimitResponse(AlertLimit limit) {
        return limit == null ? null : new AlertLimitResponse(
                limit.getId(),
                limit.getName(),
                limit.getType(),
                limit.getThreshold());
    }

    private SensorReadingResponse toReadingResponse(SensorReading reading) {
        return new SensorReadingResponse(
                reading.getId(),
                reading.getSensor().getExternalId(),
                reading.getType(),
                reading.getValue(),
                reading.getRecordedAt());
    }
}
