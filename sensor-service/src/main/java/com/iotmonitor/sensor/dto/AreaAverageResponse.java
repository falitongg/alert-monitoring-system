package com.iotmonitor.sensor.dto;

public record AreaAverageResponse(
        Long areaId,
        String areaName,
        Double averageTemperature,
        Double averageHumidity,
        Double averagePing
) {
}