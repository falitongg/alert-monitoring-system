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
import java.time.Instant;
import java.util.List;

import com.iotmonitor.sensor.search.SensorReadingDocument;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
}
