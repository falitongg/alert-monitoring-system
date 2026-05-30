package com.iotmonitor.gateway.routing;

import com.iotmonitor.gateway.config.ServicesProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Maps an incoming request path to the base URL of the downstream microservice. */
@Component
@RequiredArgsConstructor
public class RouteResolver {

    private final ServicesProperties services;

    /** Returns the target service base URL for the given path, or throws if no route matches. */
    public String resolveBaseUrl(String path) {
        if (underPrefix(path, "/api/ingest")) {
            return services.getIngestion();
        }
        if (underPrefix(path, "/api/sensors") || underPrefix(path, "/api/areas") || underPrefix(path, "/api/limits")) {
            return services.getSensor();
        }
        if (underPrefix(path, "/api/alerts")) {
            return services.getAlert();
        }
        throw new IllegalArgumentException("No route for path: " + path);
    }

    /** True only on an exact prefix or a real path segment boundary (so /api/sensorsX does not match). */
    private boolean underPrefix(String path, String prefix) {
        return path.equals(prefix) || path.startsWith(prefix + "/");
    }
}