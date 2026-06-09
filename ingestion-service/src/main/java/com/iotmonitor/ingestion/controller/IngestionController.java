package com.iotmonitor.ingestion.controller;

import com.iotmonitor.ingestion.kafka.SensorProducer;
import com.iotmonitor.ingestion.model.SensorReading;
import com.iotmonitor.ingestion.validation.ValidatedSensorReadingDecorator;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * REST entry point of the Ingestion Service.
 * Accepts sensor readings, validates them and forwards valid ones to Kafka.
 */
@RestController
@RequestMapping("/api/ingest")
public class IngestionController {

    private final SensorProducer sensorProducer;

    public IngestionController(SensorProducer sensorProducer) {
        this.sensorProducer = sensorProducer;
    }

    /**
     * Ingests one sensor reading.
     *
     * @return 202 if accepted for async processing, 400 if the reading is invalid
     */
    @PostMapping("/data")
    public ResponseEntity<String> ingestData(@RequestBody SensorReading reading) {
        // Sensors do not send a timestamp; stamp it on arrival in UTC for cross-instance consistency.
        if (reading.getTimestamp() == null) {
            reading.setTimestamp(LocalDateTime.now(ZoneOffset.UTC));
        }

        ValidatedSensorReadingDecorator validated = new ValidatedSensorReadingDecorator(reading);
        if (!validated.validate()) {
            return ResponseEntity.badRequest().body("Invalid sensor reading");
        }

        sensorProducer.send(reading);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body("Accepted");
    }
}