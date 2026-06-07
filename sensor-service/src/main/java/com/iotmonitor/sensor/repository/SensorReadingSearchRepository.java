package com.iotmonitor.sensor.repository;

import com.iotmonitor.sensor.search.SensorReadingDocument;
import java.time.Instant;
import java.util.List;
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;

public interface SensorReadingSearchRepository
        extends ElasticsearchRepository<SensorReadingDocument, String> {

    List<SensorReadingDocument> findBySensorIdAndRecordedAtBetweenOrderByRecordedAtAsc(
            String sensorId,
            Instant from,
            Instant to);
}