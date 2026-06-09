package com.iotmonitor.sensor.repository;

import com.iotmonitor.sensor.model.SensorReading;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class SensorSearchRepository {

    private final SensorReadingRepository readingRepository;

    public Optional<SensorReading> findCurrent(String sensorId) {
        return readingRepository.findLatest(sensorId, PageRequest.of(0, 1)).stream().findFirst();
    }

    public List<SensorReading> findHistory(String sensorId, Instant from, Instant to) {
        return readingRepository.findHistory(sensorId, from, to);
    }
}
