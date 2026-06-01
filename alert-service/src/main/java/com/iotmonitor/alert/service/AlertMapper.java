package com.iotmonitor.alert.service;

import com.iotmonitor.alert.dto.AlertResponse;
import com.iotmonitor.alert.event.AlertCreatedEvent;
import com.iotmonitor.alert.model.Alert;
import org.springframework.stereotype.Component;

@Component
public class AlertMapper {

    public AlertResponse toResponse(Alert alert) {
        return new AlertResponse(
                alert.getId(),
                alert.getSensorId(),
                alert.getType(),
                alert.getValue(),
                alert.getThreshold(),
                alert.getStatus(),
                alert.getCreatedAt(),
                alert.getResolvedAt());
    }

    public AlertCreatedEvent toCreatedEvent(Alert alert) {
        return new AlertCreatedEvent(
                alert.getId(),
                alert.getSensorId(),
                alert.getType(),
                alert.getValue(),
                alert.getThreshold(),
                alert.getCreatedAt());
    }
}
