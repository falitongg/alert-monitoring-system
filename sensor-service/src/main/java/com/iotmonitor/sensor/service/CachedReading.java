package com.iotmonitor.sensor.service;

import com.iotmonitor.common.model.SensorType;
import java.io.Serializable;
import java.time.Instant;

/** Serializable snapshot stored in Hazelcast (no JPA proxies, stable equals via record). */
public record CachedReading(
        String sensorExternalId, String sensorName, SensorType type,
        Long areaId, String areaName, double value, Instant recordedAt) implements Serializable {
}