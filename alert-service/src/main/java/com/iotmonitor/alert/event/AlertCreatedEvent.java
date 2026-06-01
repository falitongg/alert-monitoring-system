package com.iotmonitor.alert.event;

import com.iotmonitor.alert.model.SensorType;
import java.time.Instant;

public record AlertCreatedEvent(
        Long alertId,
        String sensorId,
        SensorType type,
        double value,
        double threshold,
        Instant createdAt) {
}
