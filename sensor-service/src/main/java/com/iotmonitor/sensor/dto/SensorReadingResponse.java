package com.iotmonitor.sensor.dto;

import com.iotmonitor.sensor.model.SensorType;
import java.time.Instant;

public record SensorReadingResponse(
        Long id,
        String sensorId,
        SensorType type,
        double value,
        Instant recordedAt) {
}
