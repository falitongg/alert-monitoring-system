package com.iotmonitor.ingestion.validation;

import com.iotmonitor.ingestion.model.SensorReadingInterface;

import java.time.LocalDateTime;
import com.iotmonitor.common.model.SensorType;

/**
 * Decorator over a SensorReadingInterface that adds validation
 * without changing the wrapped object's contract (FR-01, section 8.1.2).
 */
public class ValidatedSensorReadingDecorator implements SensorReadingInterface {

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
                && SensorType.fromWire(delegate.getSensorType()).isPresent();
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