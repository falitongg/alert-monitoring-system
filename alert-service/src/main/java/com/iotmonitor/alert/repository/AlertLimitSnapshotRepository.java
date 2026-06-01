package com.iotmonitor.alert.repository;

import com.iotmonitor.alert.model.AlertLimitSnapshot;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertLimitSnapshotRepository extends JpaRepository<AlertLimitSnapshot, Long> {

    Optional<AlertLimitSnapshot> findBySensorId(String sensorId);

    void deleteBySensorId(String sensorId);
}
