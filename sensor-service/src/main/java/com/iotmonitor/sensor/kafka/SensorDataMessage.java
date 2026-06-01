package com.iotmonitor.sensor.kafka;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.iotmonitor.common.model.SensorType;
import java.time.LocalDateTime;

/**
 * Transport shape of a [sensor-data] Kafka message as published by Ingestion Service.
 * Mirrors the producer wire JSON ({@code type}, {@code timestamp} as LocalDateTime in UTC);
 * mapped to SensorReadingDto in the consumer.
 */
public record SensorDataMessage(
        String sensorId,
        @JsonProperty("type") SensorType type,
        Double value,
        LocalDateTime timestamp) {
}