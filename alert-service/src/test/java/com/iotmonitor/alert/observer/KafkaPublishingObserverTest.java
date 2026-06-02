package com.iotmonitor.alert.observer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import com.iotmonitor.alert.event.AlertCreatedEvent;
import com.iotmonitor.alert.kafka.AlertProducer;
import com.iotmonitor.alert.model.Alert;
import com.iotmonitor.alert.service.AlertMapper;
import com.iotmonitor.common.model.SensorType;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class KafkaPublishingObserverTest {

    @Mock
    private AlertProducer alertProducer;

    @Test
    void publishesMappedEvent() {
        KafkaPublishingObserver observer = new KafkaPublishingObserver(alertProducer, new AlertMapper());
        Alert alert = new Alert("rack-a-temp", SensorType.TEMPERATURE, 82.0, 75.0,
                Instant.parse("2026-06-01T10:00:00Z"));
        alert.setId(7L);

        observer.onAlertCreated(alert);

        ArgumentCaptor<AlertCreatedEvent> captor = ArgumentCaptor.forClass(AlertCreatedEvent.class);
        verify(alertProducer).publish(captor.capture());
        assertThat(captor.getValue().alertId()).isEqualTo(7L);
        assertThat(captor.getValue().sensorId()).isEqualTo("rack-a-temp");
        assertThat(captor.getValue().value()).isEqualTo(82.0);
        assertThat(captor.getValue().threshold()).isEqualTo(75.0);
    }
}