package com.iotmonitor.sensor.model;

import com.iotmonitor.common.model.SensorType;
import java.time.Instant;

public class HumidityReading extends SensorReading {

    public HumidityReading(Sensor sensor, double value, Instant recordedAt) {
        super(sensor, SensorType.HUMIDITY, value, recordedAt);
    }
}
