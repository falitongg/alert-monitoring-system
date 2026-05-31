package com.iotmonitor.sensor.dto;

import com.iotmonitor.sensor.model.SensorType;

public record AlertLimitResponse(
        Long id,
        String name,
        SensorType type,
        double threshold) {
}
