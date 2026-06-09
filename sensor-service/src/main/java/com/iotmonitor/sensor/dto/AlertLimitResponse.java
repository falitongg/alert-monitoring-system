package com.iotmonitor.sensor.dto;

import com.iotmonitor.common.model.SensorType;

public record AlertLimitResponse(
        Long id,
        String name,
        SensorType type,
        double threshold) {
}
