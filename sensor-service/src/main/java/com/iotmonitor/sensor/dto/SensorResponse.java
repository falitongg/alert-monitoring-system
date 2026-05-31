package com.iotmonitor.sensor.dto;

import com.iotmonitor.common.model.SensorType;

public record SensorResponse(
        Long id,
        String externalId,
        String name,
        SensorType type,
        AreaResponse area,
        AlertLimitResponse alertLimit,
        boolean active) {
}
