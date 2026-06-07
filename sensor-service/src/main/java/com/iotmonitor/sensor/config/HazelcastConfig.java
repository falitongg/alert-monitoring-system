package com.iotmonitor.sensor.config;

import com.hazelcast.config.Config;
import com.hazelcast.config.MapConfig;
import com.hazelcast.core.Hazelcast;
import com.hazelcast.core.HazelcastInstance;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class HazelcastConfig {

    public static final String CURRENT_READINGS_MAP = "current-readings";

    @Bean
    public HazelcastInstance hazelcastInstance() {
        Config config = new Config();
        config.setClusterName("nss-sensor-service");

        config.addMapConfig(new MapConfig()
                .setName(CURRENT_READINGS_MAP)
                .setTimeToLiveSeconds(0));

        return Hazelcast.newHazelcastInstance(config);
    }
}
