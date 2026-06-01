package com.iotmonitor.alert.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.iotmonitor.alert.dto.AlertResponse;
import com.iotmonitor.alert.event.SensorEventPublisher;
import com.iotmonitor.alert.event.SensorReadingEvent;
import com.iotmonitor.alert.kafka.AlertProducer;
import com.iotmonitor.alert.model.Alert;
import com.iotmonitor.alert.model.AlertLimitSnapshot;
import com.iotmonitor.alert.model.SensorType;
import com.iotmonitor.alert.repository.AlertLimitSnapshotRepository;
import com.iotmonitor.alert.repository.AlertRepository;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AlertServiceTest {

    @Mock
    private AlertRepository alertRepository;

    @Mock
    private AlertLimitSnapshotRepository limitRepository;

    @Mock
    private AlertProducer alertProducer;

    @Mock
    private SensorEventPublisher eventPublisher;

    private AlertService alertService;

    @BeforeEach
    void setUp() {
        alertService = new AlertService(
                alertRepository,
                limitRepository,
                new AlertMapper(),
                alertProducer,
                eventPublisher);
    }

    @Test
    void processReadingCreatesAlertWhenValueExceedsLimit() {
        Instant recordedAt = Instant.parse("2026-06-01T10:00:00Z");
        SensorReadingEvent event = new SensorReadingEvent("rack-a-temp", SensorType.TEMPERATURE, 82.0, recordedAt);
        when(limitRepository.findBySensorId("rack-a-temp"))
                .thenReturn(Optional.of(new AlertLimitSnapshot("rack-a-temp", SensorType.TEMPERATURE, 75.0)));
        when(alertRepository.save(any(Alert.class))).thenAnswer(invocation -> {
            Alert alert = invocation.getArgument(0);
            alert.setId(1L);
            return alert;
        });

        Optional<AlertResponse> response = alertService.processReading(event);

        assertThat(response).isPresent();
        assertThat(response.get().id()).isEqualTo(1L);
        assertThat(response.get().sensorId()).isEqualTo("rack-a-temp");
        assertThat(response.get().value()).isEqualTo(82.0);
        assertThat(response.get().threshold()).isEqualTo(75.0);
        verify(eventPublisher).publishAlertCreated(any());
        verify(alertProducer).publish(any());
    }

    @Test
    void processReadingSkipsWhenValueDoesNotExceedLimit() {
        SensorReadingEvent event = new SensorReadingEvent("rack-a-temp", SensorType.TEMPERATURE, 70.0, null);
        when(limitRepository.findBySensorId("rack-a-temp"))
                .thenReturn(Optional.of(new AlertLimitSnapshot("rack-a-temp", SensorType.TEMPERATURE, 75.0)));

        Optional<AlertResponse> response = alertService.processReading(event);

        assertThat(response).isEmpty();
        verify(alertRepository, never()).save(any());
        verify(eventPublisher, never()).publishAlertCreated(any());
        verify(alertProducer, never()).publish(any());
    }

    @Test
    void processReadingSkipsWhenLimitIsMissing() {
        SensorReadingEvent event = new SensorReadingEvent("rack-a-temp", SensorType.TEMPERATURE, 82.0, null);
        when(limitRepository.findBySensorId("rack-a-temp")).thenReturn(Optional.empty());

        Optional<AlertResponse> response = alertService.processReading(event);

        assertThat(response).isEmpty();
        verify(alertRepository, never()).save(any());
    }
}
