package com.iotmonitor.sensor.dto;

import com.iotmonitor.common.model.SensorType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record SensorRequest(
        @NotBlank String externalId,
        @NotBlank String name,
        @NotNull SensorType type,
        Long areaId,
        Long alertLimitId,
        Boolean active) {

}
