package com.iotmonitor.sensor.search;

import java.time.Instant;

public class SensorQueryBuilder {

    private Instant from = Instant.EPOCH;
    private Instant to = Instant.now();

    public SensorQueryBuilder from(Instant from) {
        if (from != null) {
            this.from = from;
        }
        return this;
    }

    public SensorQueryBuilder to(Instant to) {
        if (to != null) {
            this.to = to;
        }
        return this;
    }

    public HistoryRange build() {
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("from must be before to");
        }
        return new HistoryRange(from, to);
    }

    public record HistoryRange(Instant from, Instant to) {
    }
}
