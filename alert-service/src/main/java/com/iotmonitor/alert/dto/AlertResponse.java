package com.iotmonitor.alert.dto;

import com.iotmonitor.alert.model.AlertStatus;
import com.iotmonitor.common.model.SensorType;
import java.time.Instant;

public record AlertResponse(
        Long id,
        String sensorId,
        SensorType type,
        double value,
        double threshold,
        AlertStatus status,
        Instant createdAt,
        Instant resolvedAt) {
}
