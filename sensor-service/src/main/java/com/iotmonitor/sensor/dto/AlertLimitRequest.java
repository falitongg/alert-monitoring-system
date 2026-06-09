package com.iotmonitor.sensor.dto;

import com.iotmonitor.common.model.SensorType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AlertLimitRequest(
        @NotBlank String name,
        @NotNull SensorType type,
        double threshold) {
}
