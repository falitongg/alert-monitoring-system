package com.iotmonitor.alert.model;

import com.iotmonitor.common.model.SensorType;
import java.time.Instant;

public record SensorReading(
        String sensorId,
        SensorType type,
        double value,
        Instant recordedAt) {
}
