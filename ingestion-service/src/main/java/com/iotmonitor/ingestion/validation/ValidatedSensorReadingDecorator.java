package com.iotmonitor.ingestion.validation;

import com.iotmonitor.ingestion.model.SensorReadingInterface;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * Decorator over a SensorReadingInterface that adds validation
 * without changing the wrapped object's contract (FR-01, section 8.1.2).
 */
public class ValidatedSensorReadingDecorator implements SensorReadingInterface {

    /** Sensor types accepted by the system. */
    private static final Set<String> VALID_TYPES = Set.of("temp", "hum", "ping");

    private final SensorReadingInterface delegate;

    public ValidatedSensorReadingDecorator(SensorReadingInterface delegate) {
        this.delegate = delegate;
    }

    /**
     * Validates the reading.
     * Requires a non-blank sensorId (used as Kafka key), a finite value
     * (NaN/Infinity break JSON consumers) and a supported sensor type.
     */
    public boolean validate() {
        return delegate.getSensorId() != null && !delegate.getSensorId().isBlank()
                && delegate.getValue() != null && Double.isFinite(delegate.getValue())
                && delegate.getSensorType() != null
                && VALID_TYPES.contains(delegate.getSensorType());
    }

    @Override
    public String getSensorId() {
        return delegate.getSensorId();
    }

    @Override
    public String getSensorType() {
        return delegate.getSensorType();
    }

    @Override
    public Double getValue() {
        return delegate.getValue();
    }

    @Override
    public LocalDateTime getTimestamp() {
        return delegate.getTimestamp();
    }
}