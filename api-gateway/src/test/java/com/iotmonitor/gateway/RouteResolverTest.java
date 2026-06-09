package com.iotmonitor.gateway;

import com.iotmonitor.gateway.config.ServicesProperties;
import com.iotmonitor.gateway.routing.RouteResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Plain unit tests for path-to-service routing (no Spring context, runs instantly). */
class RouteResolverTest {

    private RouteResolver resolver;

    @BeforeEach
    void setUp() {
        ServicesProperties services = new ServicesProperties();
        services.setIngestion("http://ingestion:8082");
        services.setSensor("http://sensor:8081");
        services.setAlert("http://alert:8083");
        resolver = new RouteResolver(services);
    }

    @Test
    void routesIngest() {
        assertEquals("http://ingestion:8082", resolver.resolveBaseUrl("/api/ingest/data"));
    }

    @Test
    void routesSensorsAreasLimitsToSensorService() {
        assertEquals("http://sensor:8081", resolver.resolveBaseUrl("/api/sensors/1"));
        assertEquals("http://sensor:8081", resolver.resolveBaseUrl("/api/areas"));
        assertEquals("http://sensor:8081", resolver.resolveBaseUrl("/api/limits/5"));
    }

    @Test
    void routesAlerts() {
        assertEquals("http://alert:8083", resolver.resolveBaseUrl("/api/alerts"));
    }

    @Test
    void rejectsUnknownPath() {
        assertThrows(IllegalArgumentException.class, () -> resolver.resolveBaseUrl("/api/unknown"));
    }

    @Test
    void doesNotMatchOnPartialSegment() {
        assertThrows(IllegalArgumentException.class, () -> resolver.resolveBaseUrl("/api/sensorsX"));
    }
}