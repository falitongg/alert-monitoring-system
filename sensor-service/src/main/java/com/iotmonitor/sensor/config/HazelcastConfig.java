package com.iotmonitor.sensor.config;

import com.hazelcast.config.Config;
import com.hazelcast.config.JoinConfig;
import com.hazelcast.config.MapConfig;
import com.hazelcast.config.NetworkConfig;
import com.hazelcast.core.Hazelcast;
import com.hazelcast.core.HazelcastInstance;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class HazelcastConfig {

    public static final String CURRENT_READINGS_MAP = "current-readings";

    /** Single embedded member, loopback-only, no cluster discovery (in-process cache). */
    @Bean
    public HazelcastInstance hazelcastInstance() {
        Config config = new Config();
        config.setClusterName("nss-sensor-service");

        // Bind to loopback and disable all join mechanisms — avoids picking the LAN
        // interface and prevents accidental clustering with other machines.
        NetworkConfig network = config.getNetworkConfig();
        network.setPort(5858).setPortAutoIncrement(false);
        network.getInterfaces().setEnabled(true).addInterface("127.0.0.1");
        network.setPublicAddress("127.0.0.1");
        JoinConfig join = network.getJoin();
        join.getAutoDetectionConfig().setEnabled(false);
        join.getMulticastConfig().setEnabled(false);
        join.getTcpIpConfig().setEnabled(false);

        config.addMapConfig(new MapConfig()
                .setName(CURRENT_READINGS_MAP)
                .setTimeToLiveSeconds(0));

        return Hazelcast.newHazelcastInstance(config);
    }
}