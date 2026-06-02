package com.iotmonitor.notification.strategy;

import com.iotmonitor.notification.model.Alert;
import org.springframework.stereotype.Component;

/** Strategy that "delivers" the alert by printing it to stdout (no real SMTP). */
@Component
public class EmailNotificationStrategy implements NotificationStrategy {

    @Override
    public String channel() {
        return "EMAIL";
    }

    @Override
    public boolean notify(Alert alert, String recipient) {
        System.out.printf("\uD83D\uDD14[EMAIL -> %s] alert %d: sensor %s %s value %.2f > %.2f at %s%n",
                recipient, alert.alertId(), alert.sensorId(), alert.type(),
                alert.value(), alert.threshold(), alert.createdAt());
        return true;
    }
}