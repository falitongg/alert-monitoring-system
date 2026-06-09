package com.iotmonitor.alert.observer;

import com.iotmonitor.alert.kafka.AlertProducer;
import com.iotmonitor.alert.model.Alert;
import com.iotmonitor.alert.service.AlertMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Concrete observer that maps the alert to an event and publishes it to the
 * Kafka [alerts] topic for downstream consumers (e.g. Notification Service).
 */
@Order(20)
@Component
@RequiredArgsConstructor
public class KafkaPublishingObserver implements AlertObserver {

    private final AlertProducer alertProducer;
    private final AlertMapper mapper;

    @Override
    public void onAlertCreated(Alert alert) {
        alertProducer.publish(mapper.toCreatedEvent(alert));
    }
}