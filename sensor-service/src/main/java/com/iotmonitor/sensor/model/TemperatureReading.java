package com.iotmonitor.sensor.model;

import com.iotmonitor.common.model.SensorType;
import java.time.Instant;

public class TemperatureReading extends SensorReading {

    public TemperatureReading(Sensor sensor, double value, Instant recordedAt) {
        super(sensor, SensorType.TEMPERATURE, value, recordedAt);
    }
}
