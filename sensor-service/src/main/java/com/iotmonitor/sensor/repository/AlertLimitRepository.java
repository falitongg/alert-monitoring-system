package com.iotmonitor.sensor.repository;

import com.iotmonitor.sensor.model.AlertLimit;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertLimitRepository extends JpaRepository<AlertLimit, Long> {

    Optional<AlertLimit> findByName(String name);
}
