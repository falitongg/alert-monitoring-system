package com.iotmonitor.sensor.kafka;

import com.iotmonitor.sensor.model.AlertLimit;
import com.iotmonitor.sensor.model.Sensor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class LimitProducer {

    private final KafkaTemplate<String, LimitChangedEvent> kafkaTemplate;
    private final String limitChangesTopic;

    public LimitProducer(KafkaTemplate<String, LimitChangedEvent> kafkaTemplate,
                         @Value("${app.kafka.topics.limit-changes}") String limitChangesTopic) {
        this.kafkaTemplate = kafkaTemplate;
        this.limitChangesTopic = limitChangesTopic;
    }

    public void publishUpsert(Sensor sensor) {
        AlertLimit limit = sensor.getAlertLimit();
        if (limit == null) {
            publishDelete(sensor.getExternalId());
            return;
        }
        LimitChangedEvent event = new LimitChangedEvent(
                sensor.getExternalId(),
                limit.getType(),
                limit.getThreshold(),
                LimitChangeOperation.UPSERT);
        publish(event);
    }

    public void publishDelete(String sensorId) {
        publish(new LimitChangedEvent(sensorId, null, null, LimitChangeOperation.DELETE));
    }

    private void publish(LimitChangedEvent event) {
        kafkaTemplate.send(limitChangesTopic, event.sensorId(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish limit change for sensor {}", event.sensorId(), ex);
                    }
                });
    }
}
