package com.iotmonitor.sensor.dto;

public record AlertLimitUpdateRequest(
        String name,
        Double threshold) {
}
