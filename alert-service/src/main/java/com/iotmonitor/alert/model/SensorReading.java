package com.iotmonitor.alert.model;

import java.time.Instant;

public record SensorReading(
        String sensorId,
        SensorType type,
        double value,
        Instant recordedAt) {
}
