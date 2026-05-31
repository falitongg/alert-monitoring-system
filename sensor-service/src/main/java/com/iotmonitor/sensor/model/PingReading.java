package com.iotmonitor.sensor.model;

import java.time.Instant;

public class PingReading extends SensorReading {

    public PingReading(Sensor sensor, double value, Instant recordedAt) {
        super(sensor, SensorType.PING, value, recordedAt);
    }
}
