package com.iotmonitor.sensor.service;

import com.hazelcast.core.HazelcastInstance;
import com.hazelcast.map.IMap;
import com.iotmonitor.sensor.config.HazelcastConfig;
import com.iotmonitor.sensor.model.SensorReading;
import org.springframework.stereotype.Service;
import java.util.Collection;

import java.util.Optional;

@Service
public class CurrentReadingCacheService {

    private final IMap<String, SensorReading> currentReadings;

    public CurrentReadingCacheService(HazelcastInstance hazelcastInstance) {
        this.currentReadings = hazelcastInstance.getMap(HazelcastConfig.CURRENT_READINGS_MAP);
    }

    public void saveCurrent(SensorReading reading) {
        currentReadings.put(reading.getSensor().getExternalId(), reading);
    }

    public Optional<SensorReading> getCurrent(String sensorExternalId) {
        return Optional.ofNullable(currentReadings.get(sensorExternalId));
    }

    public Collection<SensorReading> getAllCurrent() {
        return currentReadings.values();
    }
}