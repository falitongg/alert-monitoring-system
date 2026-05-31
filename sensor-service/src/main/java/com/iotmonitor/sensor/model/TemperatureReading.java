package com.iotmonitor.sensor.model;

import java.time.Instant;

public class TemperatureReading extends SensorReading {

    public TemperatureReading(Sensor sensor, double value, Instant recordedAt) {
        super(sensor, SensorType.TEMPERATURE, value, recordedAt);
    }
}
