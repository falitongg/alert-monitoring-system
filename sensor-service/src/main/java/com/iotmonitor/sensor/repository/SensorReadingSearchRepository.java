package com.iotmonitor.sensor.repository;

import com.iotmonitor.sensor.search.SensorReadingDocument;
import java.time.Instant;
import java.util.List;
import com.iotmonitor.common.model.SensorType;
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;

public interface SensorReadingSearchRepository
        extends ElasticsearchRepository<SensorReadingDocument, String> {

    List<SensorReadingDocument> findBySensorIdAndRecordedAtBetweenOrderByRecordedAtAsc(
            String sensorId,
            Instant from,
            Instant to);

    List<SensorReadingDocument> findBySensorTypeAndRecordedAtBetweenOrderByRecordedAtAsc(
            SensorType sensorType,
            Instant from,
            Instant to);

    List<SensorReadingDocument> findByAreaNameContainingIgnoreCaseAndRecordedAtBetweenOrderByRecordedAtAsc(
            String areaName,
            Instant from,
            Instant to);

    List<SensorReadingDocument> findBySensorTypeAndAreaNameContainingIgnoreCaseAndRecordedAtBetweenOrderByRecordedAtAsc(
            SensorType sensorType,
            String areaName,
            Instant from,
            Instant to);
}