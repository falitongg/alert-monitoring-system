package com.iotmonitor.gateway.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/** Binds Basic Auth users from the "gateway.auth" config section (NFR-04). */
@Data
@ConfigurationProperties(prefix = "gateway.auth")
public class AuthProperties {

    /** Configured users; passwords are stored as encoder-prefixed hashes (e.g. {bcrypt}...). */
    private List<UserCredential> users = new ArrayList<>();

    /** Single Basic Auth credential. */
    @Data
    public static class UserCredential {
        /** Login name. */
        private String username;
        /** Encoder-prefixed password hash. */
        private String password;
        /** Role without the ROLE_ prefix (ADMIN or USER). */
        private String role;
    }
}