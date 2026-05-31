package com.iotmonitor.sensor.dto;

public record SensorUpdateRequest(
        String name,
        Long areaId,
        Long alertLimitId,
        Boolean active) {
}
