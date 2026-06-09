package com.iotmonitor.sensor.service;

import com.iotmonitor.sensor.dto.AlertLimitResponse;
import com.iotmonitor.sensor.dto.AreaResponse;
import com.iotmonitor.sensor.dto.SensorReadingResponse;
import com.iotmonitor.sensor.dto.SensorResponse;
import com.iotmonitor.sensor.model.AlertLimit;
import com.iotmonitor.sensor.model.Area;
import com.iotmonitor.sensor.model.Sensor;
import com.iotmonitor.sensor.model.SensorReading;
import com.iotmonitor.sensor.search.SensorReadingDocument;
import org.springframework.stereotype.Component;

@Component
public class SensorMapper {

    public SensorResponse toSensorResponse(Sensor sensor) {
        return new SensorResponse(
                sensor.getId(),
                sensor.getExternalId(),
                sensor.getName(),
                sensor.getType(),
                toAreaResponse(sensor.getArea()),
                toAlertLimitResponse(sensor.getAlertLimit()),
                sensor.isActive());
    }

    public AreaResponse toAreaResponse(Area area) {
        return area == null ? null : new AreaResponse(area.getId(), area.getName(), area.getDescription());
    }

    public AlertLimitResponse toAlertLimitResponse(AlertLimit limit) {
        return limit == null ? null : new AlertLimitResponse(
                limit.getId(),
                limit.getName(),
                limit.getType(),
                limit.getThreshold());
    }

    public SensorReadingResponse toReadingResponse(SensorReading reading) {
        return new SensorReadingResponse(
                reading.getId(),
                reading.getSensor().getExternalId(),
                reading.getType(),
                reading.getValue(),
                reading.getRecordedAt());
    }

    public SensorReadingResponse toReadingResponse(SensorReadingDocument document) {
        return new SensorReadingResponse(
                document.id() != null ? Long.valueOf(document.id()) : null,
                document.sensorId(),
                document.sensorType(),
                document.value(),
                document.recordedAt());
    }

    /** Maps the Hazelcast snapshot (no numeric reading id) to the response DTO. */
    public SensorReadingResponse toReadingResponse(CachedReading reading) {
        return new SensorReadingResponse(
                null,
                reading.sensorExternalId(),
                reading.type(),
                reading.value(),
                reading.recordedAt());
    }
}