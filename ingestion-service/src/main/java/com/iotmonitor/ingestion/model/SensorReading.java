package com.iotmonitor.ingestion.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;

/**
 * Concrete component of the Decorator pattern and the Kafka payload.
 * Wire JSON uses "type"; it is mapped to the internal sensorType field.
 */
public class SensorReading implements SensorReadingInterface {

    private String sensorId;

    /** Sensor type as sent on the wire (TEMPERATURE/HUMIDITY/PING). */
    @JsonProperty("type")
    private String sensorType;

    private Double value;

    private LocalDateTime timestamp;

    public SensorReading() {
    }

    public SensorReading(String sensorId, String sensorType, Double value, LocalDateTime timestamp) {
        this.sensorId = sensorId;
        this.sensorType = sensorType;
        this.value = value;
        this.timestamp = timestamp;
    }

    @Override
    public String getSensorId() {
        return sensorId;
    }

    public void setSensorId(String sensorId) {
        this.sensorId = sensorId;
    }

    @Override
    public String getSensorType() {
        return sensorType;
    }

    public void setSensorType(String sensorType) {
        this.sensorType = sensorType;
    }

    @Override
    public Double getValue() {
        return value;
    }

    public void setValue(Double value) {
        this.value = value;
    }

    @Override
    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }
}