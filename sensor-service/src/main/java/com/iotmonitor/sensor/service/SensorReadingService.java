package com.iotmonitor.sensor.service;

import com.iotmonitor.sensor.dto.SensorReadingDto;
import com.iotmonitor.sensor.dto.SensorReadingResponse;
import com.iotmonitor.sensor.exception.InvalidReadingException;
import com.iotmonitor.sensor.exception.NotFoundException;
import com.iotmonitor.sensor.factory.SensorReadingFactory;
import com.iotmonitor.sensor.model.Sensor;
import com.iotmonitor.sensor.model.SensorReading;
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
public class SensorReadingService {

    private final SensorRepository sensorRepository;
    private final SensorReadingRepository readingRepository;
    private final SensorSearchRepository searchRepository;
    private final SensorReadingFactory readingFactory;
    private final SensorMapper mapper;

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
        return mapper.toReadingResponse(readingRepository.save(reading));
    }

    @Transactional(readOnly = true)
    public SensorReadingResponse getCurrentReading(String sensorId) {
        findSensor(sensorId);
        // TODO: Read current sensor value from Hazelcast instead of PostgreSQL.
        return searchRepository.findCurrent(sensorId)
                .map(mapper::toReadingResponse)
                .orElseThrow(() -> new NotFoundException("No readings for sensor: " + sensorId));
    }

    @Transactional(readOnly = true)
    public List<SensorReadingResponse> getHistory(String sensorId, Instant from, Instant to) {
        findSensor(sensorId);
        SensorQueryBuilder.HistoryRange range = new SensorQueryBuilder().from(from).to(to).build();
        // TODO: Read historical sensor values from Elasticsearch when search storage is added.
        return searchRepository.findHistory(sensorId, range.from(), range.to()).stream()
                .map(mapper::toReadingResponse)
                .toList();
    }

    private Sensor findSensor(String externalId) {
        return sensorRepository.findByExternalId(externalId)
                .orElseThrow(() -> new NotFoundException("Sensor not found: " + externalId));
    }
}
