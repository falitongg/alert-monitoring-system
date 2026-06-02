package com.iotmonitor.alert.repository;

import com.iotmonitor.alert.model.Alert;
import com.iotmonitor.alert.model.AlertStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertRepository extends JpaRepository<Alert, Long> {

    List<Alert> findByStatusOrderByCreatedAtDesc(AlertStatus status);
}
