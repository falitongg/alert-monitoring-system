package com.iotmonitor.alert.event;

import com.iotmonitor.common.model.SensorType;
import java.time.Instant;

/** Kafka payload published after Alert Service stores a new alert. */
public record AlertCreatedEvent(
        Long alertId,
        String sensorId,
        SensorType type,
        double value,
        double threshold,
        Instant createdAt) {
}
