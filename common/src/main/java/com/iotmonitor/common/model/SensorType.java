package com.iotmonitor.common.model;

import java.util.Optional;

public enum SensorType {
    TEMPERATURE,
    HUMIDITY,
    PING;

    public static Optional<SensorType> fromWire(String value) {
        if (value == null) {
            return Optional.empty();
        }
        for (SensorType type : values()) {
            if (type.name().equals(value)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }
}

