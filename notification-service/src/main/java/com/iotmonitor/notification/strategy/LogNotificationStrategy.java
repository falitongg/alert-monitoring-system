package com.iotmonitor.notification.strategy;

import com.iotmonitor.notification.model.Alert;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Concrete strategy that "delivers" by logging; used as a non-SMTP fallback. */
@Slf4j
@Component
public class LogNotificationStrategy implements NotificationStrategy {

    @Override
    public String channel() {
        return "LOG";
    }

    @Override
    public boolean notify(Alert alert, String recipient) {
        log.info("Notify {} about alert {} on sensor {}: {} > {}",
                recipient, alert.alertId(), alert.sensorId(), alert.value(), alert.threshold());
        return true;
    }
}