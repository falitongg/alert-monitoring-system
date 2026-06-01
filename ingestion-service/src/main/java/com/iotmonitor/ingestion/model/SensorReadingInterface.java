package com.iotmonitor.ingestion.model;

import java.time.LocalDateTime;

/**
 * Component interface of the Decorator pattern.
 * Exposes the read-only shape of a single sensor reading.
 */
public interface SensorReadingInterface {
    String getSensorId();
    String getSensorType();
    Double getValue();
    LocalDateTime getTimestamp();
}