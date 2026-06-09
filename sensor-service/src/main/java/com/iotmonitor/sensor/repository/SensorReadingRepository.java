package com.iotmonitor.sensor.repository;

import com.iotmonitor.sensor.model.SensorReading;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SensorReadingRepository extends JpaRepository<SensorReading, Long> {

    @Query("""
            select reading
            from SensorReading reading
            where reading.sensor.externalId = :sensorId
            order by reading.recordedAt desc
            """)
    List<SensorReading> findLatest(@Param("sensorId") String sensorId, Pageable pageable);

    @Query("""
            select reading
            from SensorReading reading
            where reading.sensor.externalId = :sensorId
              and reading.recordedAt between :from and :to
            order by reading.recordedAt asc
            """)
    List<SensorReading> findHistory(
            @Param("sensorId") String sensorId,
            @Param("from") Instant from,
            @Param("to") Instant to);

    void deleteBySensorExternalId(String externalId);
}
