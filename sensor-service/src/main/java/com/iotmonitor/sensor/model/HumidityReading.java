package com.iotmonitor.sensor.model;

import java.time.Instant;

public class HumidityReading extends SensorReading {

    public HumidityReading(Sensor sensor, double value, Instant recordedAt) {
        super(sensor, SensorType.HUMIDITY, value, recordedAt);
    }
}
