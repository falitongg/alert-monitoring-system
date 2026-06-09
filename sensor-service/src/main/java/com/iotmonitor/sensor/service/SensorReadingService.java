package com.iotmonitor.sensor.service;

import com.iotmonitor.common.model.SensorType;
import com.iotmonitor.sensor.dto.AreaAverageResponse;
import com.iotmonitor.sensor.dto.SensorReadingDto;
import com.iotmonitor.sensor.dto.SensorReadingResponse;
import com.iotmonitor.sensor.exception.InvalidReadingException;
import com.iotmonitor.sensor.exception.NotFoundException;
import com.iotmonitor.sensor.factory.SensorReadingFactory;
import com.iotmonitor.sensor.model.Area;
import com.iotmonitor.sensor.model.Sensor;
import com.iotmonitor.sensor.model.SensorReading;
import com.iotmonitor.sensor.repository.SensorReadingRepository;
import com.iotmonitor.sensor.repository.SensorReadingSearchRepository;
import com.iotmonitor.sensor.repository.SensorRepository;
import com.iotmonitor.sensor.repository.SensorSearchRepository;
import com.iotmonitor.sensor.search.SensorQueryBuilder;
import com.iotmonitor.sensor.search.SensorReadingDocument;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class SensorReadingService {

    private final SensorRepository sensorRepository;
    private final SensorReadingRepository readingRepository;
    private final SensorSearchRepository searchRepository;
    private final SensorReadingFactory readingFactory;
    private final SensorMapper mapper;
    private final CurrentReadingCacheService currentReadingCacheService;
    private final SensorReadingSearchRepository readingSearchRepository;

    /** Persists a reading to Postgres, the Hazelcast snapshot cache, and Elasticsearch. */
    @Transactional
    public SensorReadingResponse processReading(SensorReadingDto dto) {
        Sensor sensor = findSensor(dto.sensorId());
        if (!sensor.isActive()) {
            throw new InvalidReadingException("Sensor is inactive: " + dto.sensorId());
        }
        if (sensor.getType() != dto.type()) {
            throw new InvalidReadingException("Reading type does not match sensor type: " + dto.sensorId());
        }

        Instant recordedAt = dto.recordedAt() != null ? dto.recordedAt() : Instant.now();
        SensorReading reading = readingFactory.create(sensor, dto.type(), dto.value(), recordedAt);
        SensorReading saved = readingRepository.save(reading);

        // Cache a serializable snapshot built inside the tx (LAZY area is reachable here).
        Area area = sensor.getArea();
        currentReadingCacheService.saveCurrent(new CachedReading(
                sensor.getExternalId(),
                sensor.getName(),
                saved.getType(),
                area != null ? area.getId() : null,
                area != null ? area.getName() : null,
                saved.getValue(),
                saved.getRecordedAt()));

        // ES is non-critical: a failure here must not roll back the reading or stall ingestion.
        try {
            readingSearchRepository.save(SensorReadingDocument.from(saved));
        } catch (RuntimeException ex) {
            log.warn("Elasticsearch indexing failed for sensor {}: {}", sensor.getExternalId(), ex.getMessage());
        }

        return mapper.toReadingResponse(saved);
    }

    /** Latest value for a sensor: cache first, Postgres fallback. */
    @Transactional(readOnly = true)
    public SensorReadingResponse getCurrentReading(String sensorId) {
        findSensor(sensorId);

        return currentReadingCacheService.getCurrent(sensorId)
                .map(mapper::toReadingResponse)
                .orElseGet(() -> searchRepository.findCurrent(sensorId)
                        .map(mapper::toReadingResponse)
                        .orElseThrow(() -> new NotFoundException("No readings for sensor: " + sensorId)));
    }

    /** History of one sensor from Elasticsearch, filtered by time range. */
    @Transactional(readOnly = true)
    public List<SensorReadingResponse> getHistory(String sensorId, Instant from, Instant to) {
        findSensor(sensorId);
        SensorQueryBuilder.HistoryRange range = new SensorQueryBuilder().from(from).to(to).build();
        return readingSearchRepository
                .findBySensorIdAndRecordedAtBetweenOrderByRecordedAtAsc(sensorId, range.from(), range.to())
                .stream()
                .map(mapper::toReadingResponse)
                .toList();
    }

    private Sensor findSensor(String externalId) {
        return sensorRepository.findByExternalId(externalId)
                .orElseThrow(() -> new NotFoundException("Sensor not found: " + externalId));
    }

    /** Real-time per-area averages computed from the current-value cache (grouped by area id). */
    @Transactional(readOnly = true)
    public List<AreaAverageResponse> getAreaAverages() {
        return currentReadingCacheService.getAllCurrent().stream()
                .filter(reading -> reading.areaId() != null)
                .collect(Collectors.groupingBy(CachedReading::areaId))
                .values().stream()
                .map(group -> new AreaAverageResponse(
                        group.get(0).areaId(),
                        group.get(0).areaName(),
                        averageByType(group, SensorType.TEMPERATURE),
                        averageByType(group, SensorType.HUMIDITY),
                        averageByType(group, SensorType.PING)))
                .toList();
    }

    private Double averageByType(List<CachedReading> readings, SensorType type) {
        return readings.stream()
                .filter(reading -> reading.type() == type)
                .mapToDouble(CachedReading::value)
                .average()
                .stream()
                .boxed()
                .findFirst()
                .orElse(null);
    }

    /** Multi-criteria history search over Elasticsearch by type and/or area within a time range. */
    @Transactional(readOnly = true)
    public List<SensorReadingResponse> searchHistory(SensorType type, String area, Instant from, Instant to) {
        SensorQueryBuilder.HistoryRange range = new SensorQueryBuilder().from(from).to(to).build();

        List<SensorReadingDocument> documents;
        if (type != null && area != null && !area.isBlank()) {
            documents = readingSearchRepository
                    .findBySensorTypeAndAreaNameContainingIgnoreCaseAndRecordedAtBetweenOrderByRecordedAtAsc(
                            type, area, range.from(), range.to());
        } else if (type != null) {
            documents = readingSearchRepository
                    .findBySensorTypeAndRecordedAtBetweenOrderByRecordedAtAsc(type, range.from(), range.to());
        } else if (area != null && !area.isBlank()) {
            documents = readingSearchRepository
                    .findByAreaNameContainingIgnoreCaseAndRecordedAtBetweenOrderByRecordedAtAsc(
                            area, range.from(), range.to());
        } else {
            documents = new ArrayList<>();
            readingSearchRepository.findAll().forEach(documents::add);
        }

        return documents.stream()
                .map(mapper::toReadingResponse)
                .toList();
    }
}