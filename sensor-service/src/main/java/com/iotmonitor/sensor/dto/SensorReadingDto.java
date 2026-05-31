package com.iotmonitor.sensor.dto;

import com.iotmonitor.sensor.model.SensorType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record SensorReadingDto(
        @NotBlank String sensorId,
        @NotNull SensorType type,
        @NotNull Double value,
        Instant recordedAt) {
}
