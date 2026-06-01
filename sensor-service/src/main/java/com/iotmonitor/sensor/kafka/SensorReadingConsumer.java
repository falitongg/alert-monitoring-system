package com.iotmonitor.sensor.kafka;

import com.iotmonitor.sensor.dto.SensorReadingDto;
import com.iotmonitor.sensor.exception.InvalidReadingException;
import com.iotmonitor.sensor.exception.NotFoundException;
import com.iotmonitor.sensor.service.SensorReadingService;
import java.time.ZoneOffset;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes [sensor-data] messages and persists them via SensorReadingService.
 * Maps the wire payload to SensorReadingDto, converting the UTC LocalDateTime to an Instant.
 */
@Component
@RequiredArgsConstructor
public class SensorReadingConsumer {

    private static final Logger log = LoggerFactory.getLogger(SensorReadingConsumer.class);

    private final SensorReadingService readingService;

    /**
     * Handles one reading. Readings for unknown/inactive/mismatched sensors are logged and
     * skipped (non-retryable), so random simulator ids do not block the partition.
     */
    @KafkaListener(topics = "${app.kafka.topics.sensor-data}", containerFactory = "kafkaListenerContainerFactory")
    public void onMessage(SensorDataMessage message) {
        SensorReadingDto dto = new SensorReadingDto(
                message.sensorId(),
                message.type(),
                message.value(),
                message.timestamp() != null ? message.timestamp().toInstant(ZoneOffset.UTC) : null);

        try {
            readingService.processReading(dto);
        } catch (NotFoundException | InvalidReadingException e) {
            // Expected for random simulator ids / inactive sensors: skip without retry.
            log.warn("Skipping reading for sensor {}: {}", dto.sensorId(), e.getMessage());
        }
    }
}