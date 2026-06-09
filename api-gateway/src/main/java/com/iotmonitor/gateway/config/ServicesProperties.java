package com.iotmonitor.gateway.config;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Binds downstream microservice base URLs from the "services" config section. */
@Data
@ConfigurationProperties(prefix = "services")
public class ServicesProperties {

    /** Ingestion Service base URL (FR-01). */
    private String ingestion;

    /** Sensor Service base URL (FR-05..FR-10, FR-12). */
    private String sensor;

    /** Alert Service base URL (FR-08). */
    private String alert;

    /** Fails fast at startup if any downstream URL is missing. */
    @PostConstruct
    void validate() {
        if (isBlank(ingestion) || isBlank(sensor) || isBlank(alert)) {
            throw new IllegalStateException("services.{ingestion,sensor,alert} must all be configured");
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}