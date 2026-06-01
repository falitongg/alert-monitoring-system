package com.iotmonitor.alert.event;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SensorEventPublisher {

    private final ApplicationEventPublisher applicationEventPublisher;

    /** Publishes an in-process Spring event for listeners inside Alert Service. */
    public void publishAlertCreated(AlertCreatedEvent event) {
        applicationEventPublisher.publishEvent(event);
    }
}
