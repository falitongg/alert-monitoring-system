package com.iotmonitor.alert.event;

import com.iotmonitor.alert.model.SensorType;

public record LimitChangedEvent(
        String sensorId,
        SensorType type,
        Double threshold,
        LimitChangeOperation operation) {
}
