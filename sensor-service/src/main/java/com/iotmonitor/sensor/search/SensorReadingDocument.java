package com.iotmonitor.sensor.search;

import com.iotmonitor.common.model.SensorType;
import com.iotmonitor.sensor.model.Area;
import com.iotmonitor.sensor.model.Sensor;
import com.iotmonitor.sensor.model.SensorReading;
import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.Document;

@Document(indexName = "sensor-readings")
public record SensorReadingDocument(
        @Id
        String id,
        String sensorId,
        String sensorName,
        SensorType sensorType,
        Long areaId,
        String areaName,
        double value,
        Instant recordedAt
) {
    public static SensorReadingDocument from(SensorReading reading) {
        Sensor sensor = reading.getSensor();
        Area area = sensor.getArea();

        return new SensorReadingDocument(
                reading.getId() != null ? reading.getId().toString() : null,
                sensor.getExternalId(),
                sensor.getName(),
                reading.getType(),
                area != null ? area.getId() : null,
                area != null ? area.getName() : null,
                reading.getValue(),
                reading.getRecordedAt()
        );
    }
}