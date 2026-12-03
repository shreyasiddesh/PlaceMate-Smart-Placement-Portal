package com.placemate.exception;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Boots the REAL application (H2 profile) to prove GlobalExceptionHandler is picked up by component
 * scanning and also formats the errors Spring raises itself (unknown URL, wrong method).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class GlobalExceptionHandlerIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    /**
     * Since Phase 2C every URL except the public ones requires a login, so an ANONYMOUS call to an unknown
     * URL is answered with 401 (the API does not reveal which URLs exist). A logged-in user gets the 404.
     */
    @Test
    void unknownUrlReturnsOurJson404ForALoggedInUser() throws Exception {
        mockMvc.perform(get("/api/does-not-exist").with(user("tester").roles("STUDENT")))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Resource not found"))
                .andExpect(jsonPath("$.path").value("/api/does-not-exist"));
    }

    @Test
    void unknownUrlForAnAnonymousCallerReturns401() throws Exception {
        mockMvc.perform(get("/api/does-not-exist"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication is required"));
    }

    @Test
    void wrongMethodOnARealEndpointReturnsOurJson405() throws Exception {
        mockMvc.perform(post("/api/health"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.message").value("HTTP method not allowed for this endpoint"));
    }

    @Test
    void healthEndpointIsStillWorking() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
