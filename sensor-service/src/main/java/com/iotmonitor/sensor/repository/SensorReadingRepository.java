package com.iotmonitor.sensor.repository;

import com.iotmonitor.sensor.model.SensorReading;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SensorReadingRepository extends JpaRepository<SensorReading, Long> {

    Optional<SensorReading> findTopBySensorExternalIdOrderByRecordedAtDesc(String externalId);

    List<SensorReading> findBySensorExternalIdAndRecordedAtBetweenOrderByRecordedAtAsc(
            String externalId,
            Instant from,
            Instant to);

    void deleteBySensorExternalId(String externalId);
}
