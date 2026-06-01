package com.iotmonitor.alert.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.iotmonitor.alert.event.LimitChangeOperation;
import com.iotmonitor.alert.event.LimitChangedEvent;
import com.iotmonitor.alert.model.AlertLimitSnapshot;
import com.iotmonitor.common.model.SensorType;
import com.iotmonitor.alert.repository.AlertLimitSnapshotRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AlertLimitServiceTest {

    @Mock
    private AlertLimitSnapshotRepository limitRepository;

    private AlertLimitService alertLimitService;

    @BeforeEach
    void setUp() {
        alertLimitService = new AlertLimitService(limitRepository);
    }

    @Test
    void applyLimitChangeCreatesSnapshotWhenMissing() {
        LimitChangedEvent event = new LimitChangedEvent(
                "rack-a-temp",
                SensorType.TEMPERATURE,
                75.0,
                LimitChangeOperation.UPSERT);
        when(limitRepository.findBySensorId("rack-a-temp")).thenReturn(Optional.empty());

        alertLimitService.applyLimitChange(event);

        ArgumentCaptor<AlertLimitSnapshot> captor = ArgumentCaptor.forClass(AlertLimitSnapshot.class);
        verify(limitRepository).save(captor.capture());
        assertThat(captor.getValue().getSensorId()).isEqualTo("rack-a-temp");
        assertThat(captor.getValue().getType()).isEqualTo(SensorType.TEMPERATURE);
        assertThat(captor.getValue().getThreshold()).isEqualTo(75.0);
    }

    @Test
    void applyLimitChangeUpdatesExistingSnapshot() {
        AlertLimitSnapshot existing = new AlertLimitSnapshot("rack-a-temp", SensorType.TEMPERATURE, 75.0);
        LimitChangedEvent event = new LimitChangedEvent(
                "rack-a-temp",
                SensorType.TEMPERATURE,
                80.0,
                LimitChangeOperation.UPSERT);
        when(limitRepository.findBySensorId("rack-a-temp")).thenReturn(Optional.of(existing));

        alertLimitService.applyLimitChange(event);

        verify(limitRepository).save(existing);
        assertThat(existing.getThreshold()).isEqualTo(80.0);
    }

    @Test
    void applyLimitChangeDeletesSnapshot() {
        LimitChangedEvent event = new LimitChangedEvent(
                "rack-a-temp",
                null,
                null,
                LimitChangeOperation.DELETE);

        alertLimitService.applyLimitChange(event);

        verify(limitRepository).deleteBySensorId("rack-a-temp");
    }
}
