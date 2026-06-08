package com.iotmonitor.sensor.service;

import com.hazelcast.core.HazelcastInstance;
import com.hazelcast.map.IMap;
import com.iotmonitor.sensor.config.HazelcastConfig;
import org.springframework.stereotype.Service;
import java.util.Collection;

import java.util.Optional;

@Service
public class CurrentReadingCacheService {

    private final IMap<String, CachedReading> currentReadings;

    public CurrentReadingCacheService(HazelcastInstance hazelcastInstance) {
        this.currentReadings = hazelcastInstance.getMap(HazelcastConfig.CURRENT_READINGS_MAP);
    }

    public void saveCurrent(CachedReading reading) {
        currentReadings.put(reading.sensorExternalId(), reading);
    }

    public Optional<CachedReading> getCurrent(String sensorExternalId) {
        return Optional.ofNullable(currentReadings.get(sensorExternalId));
    }

    public Collection<CachedReading> getAllCurrent() {
        return currentReadings.values();
    }
}