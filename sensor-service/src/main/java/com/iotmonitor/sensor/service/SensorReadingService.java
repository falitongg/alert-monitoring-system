package com.iotmonitor.sensor.service;

import com.iotmonitor.sensor.dto.SensorReadingDto;
import com.iotmonitor.sensor.dto.SensorReadingResponse;
import com.iotmonitor.sensor.exception.InvalidReadingException;
import com.iotmonitor.sensor.exception.NotFoundException;
import com.iotmonitor.sensor.factory.SensorReadingFactory;
import com.iotmonitor.sensor.model.Sensor;
import com.iotmonitor.sensor.model.SensorReading;
import com.iotmonitor.sensor.repository.SensorReadingRepository;
import com.iotmonitor.sensor.repository.SensorReadingSearchRepository;
import com.iotmonitor.sensor.repository.SensorRepository;
import com.iotmonitor.sensor.repository.SensorSearchRepository;
import com.iotmonitor.sensor.search.SensorQueryBuilder;
import com.iotmonitor.sensor.search.SensorReadingDocument;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.iotmonitor.common.model.SensorType;
import com.iotmonitor.sensor.dto.AreaAverageResponse;
import java.util.Collection;
import java.util.Objects;
import com.iotmonitor.common.model.SensorType;
import com.iotmonitor.sensor.search.SensorReadingDocument;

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

        SensorReading savedReading = readingRepository.save(reading);
        currentReadingCacheService.saveCurrent(savedReading);
        readingSearchRepository.save(SensorReadingDocument.from(savedReading));

        return mapper.toReadingResponse(savedReading);
    }

    @Transactional(readOnly = true)
    public SensorReadingResponse getCurrentReading(String sensorId) {
        findSensor(sensorId);

        return currentReadingCacheService.getCurrent(sensorId)
                .map(mapper::toReadingResponse)
                .orElseGet(() -> searchRepository.findCurrent(sensorId)
                        .map(mapper::toReadingResponse)
                        .orElseThrow(() -> new NotFoundException("No readings for sensor: " + sensorId)));
    }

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

    @Transactional(readOnly = true)
    public List<AreaAverageResponse> getAreaAverages() {
        Collection<SensorReading> currentReadings = currentReadingCacheService.getAllCurrent();

        return currentReadings.stream()
                .filter(reading -> reading.getSensor().getArea() != null)
                .collect(java.util.stream.Collectors.groupingBy(
                        reading -> reading.getSensor().getArea()
                ))
                .entrySet()
                .stream()
                .map(entry -> new AreaAverageResponse(
                        entry.getKey().getId(),
                        entry.getKey().getName(),
                        averageByType(entry.getValue(), SensorType.TEMPERATURE),
                        averageByType(entry.getValue(), SensorType.HUMIDITY),
                        averageByType(entry.getValue(), SensorType.PING)
                ))
                .toList();
    }

    private Double averageByType(List<SensorReading> readings, SensorType type) {
        return readings.stream()
                .filter(reading -> reading.getType() == type)
                .map(SensorReading::getValue)
                .filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue)
                .average()
                .stream()
                .boxed()
                .findFirst()
                .orElse(null);
    }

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
            documents = new java.util.ArrayList<>();

            readingSearchRepository.findAll()
                    .forEach(documents::add);
        }

        return documents.stream()
                .map(mapper::toReadingResponse)
                .toList();
    }
}
