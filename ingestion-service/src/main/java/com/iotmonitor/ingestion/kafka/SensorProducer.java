package com.iotmonitor.ingestion.kafka;

import com.iotmonitor.ingestion.model.SensorReadingInterface;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * Publishes validated sensor readings to the Kafka [sensor-data] topic.
 * The message key is the sensorId to keep per-sensor ordering within a partition.
 */
@Component
public class SensorProducer {

    private static final Logger log = LoggerFactory.getLogger(SensorProducer.class);

    private final KafkaTemplate<String, SensorReadingInterface> kafkaTemplate;
    private final String sensorDataTopic;

    public SensorProducer(KafkaTemplate<String, SensorReadingInterface> kafkaTemplate,
                          @Value("${app.kafka.topics.sensor-data}") String sensorDataTopic) {
        this.kafkaTemplate = kafkaTemplate;
        this.sensorDataTopic = sensorDataTopic;
    }

    /** Sends one reading to Kafka keyed by its sensor id; logs a publish failure. */
    public void send(SensorReadingInterface reading) {
        kafkaTemplate.send(sensorDataTopic, reading.getSensorId(), reading)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish reading for sensor {}", reading.getSensorId(), ex);
                    }
                });
    }
}