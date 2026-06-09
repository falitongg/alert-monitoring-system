package com.iotmonitor.alert.observer;

import com.iotmonitor.alert.model.Alert;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Concrete observer that records alert creation in the service log (NFR-06).
 * Runs before the Kafka observer so the audit line precedes any publish failure.
 */
@Slf4j
@Order(10)
@Component
public class AlertAuditObserver implements AlertObserver {

    @Override
    public void onAlertCreated(Alert alert) {
        log.info("Created alert {} for sensor {}: {} > {}",
                alert.getId(), alert.getSensorId(), alert.getValue(), alert.getThreshold());
    }
}