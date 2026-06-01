package com.iotmonitor.alert.event;

import com.iotmonitor.common.model.SensorType;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** Kafka payload with one measured sensor value from the sensor-data topic. */
public record SensorReadingEvent(
        String sensorId,
        SensorType type,
        Double value,
        Instant recordedAt,
        LocalDateTime timestamp) {

    public SensorReadingEvent(String sensorId, SensorType type, Double value, Instant recordedAt) {
        this(sensorId, type, value, recordedAt, null);
    }

    /** Accepts the older timestamp field and normalizes it to recordedAt. */
    public SensorReadingEvent {
        if (recordedAt == null && timestamp != null) {
            recordedAt = timestamp.toInstant(ZoneOffset.UTC);
        }
    }
}
