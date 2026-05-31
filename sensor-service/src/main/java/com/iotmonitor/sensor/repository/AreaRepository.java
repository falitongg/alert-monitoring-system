package com.iotmonitor.sensor.repository;

import com.iotmonitor.sensor.model.Area;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AreaRepository extends JpaRepository<Area, Long> {

    Optional<Area> findByName(String name);
}
