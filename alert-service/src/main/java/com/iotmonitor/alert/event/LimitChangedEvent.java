package com.iotmonitor.alert.event;

import com.iotmonitor.common.model.SensorType;

/** Kafka payload from Sensor Service telling Alert Service to refresh one sensor limit snapshot. */
public record LimitChangedEvent(
        String sensorId,
        SensorType type,
        Double threshold,
        LimitChangeOperation operation) {
}
