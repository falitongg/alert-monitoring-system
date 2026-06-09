package com.iotmonitor.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies the Basic Auth authorization matrix on rejection paths only.
 * Denied requests are stopped by the security filter before the controller, so no downstream call happens.
 */
@SpringBootTest
class GatewaySecurityTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    private MockMvc mvc() {
        if (mvc == null) {
            mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        }
        return mvc;
    }

    @Test
    void anonymousIsRejected() throws Exception {
        mvc().perform(get("/api/sensors/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void userCannotCreateSensor() throws Exception {
        mvc().perform(post("/api/sensors").with(httpBasic("user", "user")))
                .andExpect(status().isForbidden());
    }

    @Test
    void userCannotPatchSensor() throws Exception {
        mvc().perform(patch("/api/sensors/1").with(httpBasic("user", "user")))
                .andExpect(status().isForbidden());
    }

    @Test
    void userCannotReadLimits() throws Exception {
        mvc().perform(get("/api/limits").with(httpBasic("user", "user")))
                .andExpect(status().isForbidden());
    }

    @Test
    void userCannotDeleteAlert() throws Exception {
        mvc().perform(delete("/api/alerts/1").with(httpBasic("user", "user")))
                .andExpect(status().isForbidden());
    }
}