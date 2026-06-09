package com.iotmonitor.sensor.factory;

import com.iotmonitor.sensor.model.Sensor;
import com.iotmonitor.sensor.model.SensorReading;
import com.iotmonitor.common.model.SensorType;
import java.time.Instant;
import org.springframework.stereotype.Component;

@Component
public class SensorReadingFactory {

    public SensorReading create(Sensor sensor, SensorType type, double value, Instant recordedAt) {
        return new SensorReading(sensor, type, value, recordedAt);
    }
}
