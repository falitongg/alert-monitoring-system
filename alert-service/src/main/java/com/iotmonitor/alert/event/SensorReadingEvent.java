package com.iotmonitor.alert.event;

import com.iotmonitor.alert.model.SensorType;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

public record SensorReadingEvent(
        String sensorId,
        SensorType type,
        Double value,
        Instant recordedAt,
        LocalDateTime timestamp) {

    public SensorReadingEvent(String sensorId, SensorType type, Double value, Instant recordedAt) {
        this(sensorId, type, value, recordedAt, null);
    }

    public SensorReadingEvent {
        if (recordedAt == null && timestamp != null) {
            recordedAt = timestamp.toInstant(ZoneOffset.UTC);
        }
    }
}
