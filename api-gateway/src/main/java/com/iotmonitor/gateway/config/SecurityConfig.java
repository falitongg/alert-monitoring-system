package com.iotmonitor.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

import java.util.List;

/** Basic Auth at the single ingress (NFR-04); roles ADMIN and USER mapped by URL and HTTP method. */
@Configuration
public class SecurityConfig {

    /** Stateless Basic Auth filter chain. Reads are shared; every write is admin-only, alerts included. */
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // FR-01: sensor data source — any authenticated principal.
                        .requestMatchers("/api/ingest/**").authenticated()
                        // FR-08..FR-12: reads of sensors and alerts for any role.
                        .requestMatchers(HttpMethod.GET, "/api/sensors/**", "/api/alerts/**").hasAnyRole("ADMIN", "USER")
                        // FR-05, FR-06: every non-GET write plus all management resources are admin-only.
                        .requestMatchers("/api/sensors/**", "/api/areas/**", "/api/limits/**", "/api/alerts/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .httpBasic(Customizer.withDefaults());
        return http.build();
    }

    /** Resolves encoder-prefixed password hashes ({bcrypt}, {noop}, ...). */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    /** Builds in-memory users from externalized configuration (no credentials in source). */
    @Bean
    public InMemoryUserDetailsManager users(AuthProperties properties) {
        List<UserDetails> users = properties.getUsers().stream()
                .map(credential -> (UserDetails) User.withUsername(credential.getUsername())
                        .password(credential.getPassword())
                        .roles(credential.getRole())
                        .build())
                .toList();
        return new InMemoryUserDetailsManager(users);
    }
}