package com.iotmonitor.gateway.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/** Logs every incoming request (NFR-06) before it is routed downstream. */
@Slf4j
@Component
public class RequestLoggingInterceptor implements HandlerInterceptor {

    /** Logs method, URI and originating client; never blocks the request. */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        log.info("Incoming request: {} {} from {}",
                request.getMethod(), request.getRequestURI(), resolveClient(request));
        return true;
    }

    /** Prefers X-Forwarded-For (behind Nginx) over the load balancer's own address. */
    private String resolveClient(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded != null && !forwarded.isBlank() ? forwarded : request.getRemoteAddr();
    }
}