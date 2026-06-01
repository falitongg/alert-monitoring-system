package com.iotmonitor.sensor.kafka;

import com.iotmonitor.common.model.SensorType;

public record LimitChangedEvent(
        String sensorId,
        SensorType type,
        Double threshold,
        LimitChangeOperation operation) {
}
