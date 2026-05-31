package com.iotmonitor.sensor.repository;

import com.iotmonitor.sensor.model.SensorReading;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class SensorSearchRepository {

    private final SensorReadingRepository readingRepository;

    public Optional<SensorReading> findCurrent(String sensorId) {
        return readingRepository.findTopBySensorExternalIdOrderByRecordedAtDesc(sensorId);
    }

    public List<SensorReading> findHistory(String sensorId, Instant from, Instant to) {
        return readingRepository.findBySensorExternalIdAndRecordedAtBetweenOrderByRecordedAtAsc(sensorId, from, to);
    }
}
