package com.iotmonitor.alert.event;

import com.iotmonitor.alert.model.SensorType;
import java.time.Instant;

// TODO: Move this event contract to a shared module after Ingestion Service starts publishing sensor-data.
public record SensorReadingEvent(
        String sensorId,
        SensorType type,
        Double value,
        Instant recordedAt) {
}
