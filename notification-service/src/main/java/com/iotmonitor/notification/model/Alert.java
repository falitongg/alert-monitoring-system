package com.iotmonitor.notification.model;

import com.iotmonitor.common.model.SensorType;
import java.time.Instant;

/** Payload consumed from the Kafka {@code alerts} topic (mirror of AlertCreatedEvent). */
public record Alert(
        Long alertId,
        String sensorId,
        SensorType type,
        double value,
        double threshold,
        Instant createdAt) {
}