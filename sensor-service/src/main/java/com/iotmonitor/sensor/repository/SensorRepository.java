package com.iotmonitor.sensor.repository;

import com.iotmonitor.sensor.model.Sensor;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SensorRepository extends JpaRepository<Sensor, Long> {

    Optional<Sensor> findByExternalId(String externalId);

    boolean existsByExternalId(String externalId);

    boolean existsByAreaId(Long areaId);

    boolean existsByAlertLimitId(Long alertLimitId);

    List<Sensor> findByAlertLimitId(Long alertLimitId);
}
