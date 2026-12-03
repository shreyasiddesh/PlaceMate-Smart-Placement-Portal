package com.placemate.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placemate.entity.User;
import com.placemate.entity.enums.UserRole;
import com.placemate.repository.UserRepository;
import com.placemate.security.AdminBootstrapRunner;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Starts the whole application WITH an admin password configured (the way ADMIN_PASSWORD works in real life)
 * and checks that the bootstrap created a working admin. ENVIRONMENT: H2.
 *
 * The password below is a TEST-ONLY value used against a throw-away in-memory database. A different admin email
 * than the seeded one is used on purpose so this test does not alter seed data other tests rely on.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
@TestPropertySource(properties = {
        "app.admin.email=Bootstrap.Admin@placemate.test",
        "app.admin.password=T3st-Bootstr@p-Admin"
})
class AdminBootstrapIntegrationTest {

    private static final String EMAIL = "bootstrap.admin@placemate.test";
    private static final String PASSWORD = "T3st-Bootstr@p-Admin";

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired AdminBootstrapRunner runner;

    private String login(String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", EMAIL, "password", password))))
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void startupCreatedAWorkingAdminWithAHashedPassword() throws Exception {
        User admin = userRepository.findByEmailIgnoreCase(EMAIL).orElseThrow();
        assertThat(admin.getRole()).isEqualTo(UserRole.ADMIN);
        assertThat(admin.isEnabled()).isTrue();
        assertThat(admin.getPasswordHash()).startsWith("$2").isNotEqualTo(PASSWORD);

        String token = objectMapper.readTree(login(PASSWORD)).get("token").asText();
        mockMvc.perform(get("/api/admin/recruiters/pending").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void theWrongPasswordDoesNotLogInAsAdmin() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", EMAIL, "password", "Wr0ng!Admin#Pass"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void runningTheBootstrapAgainDoesNotChangeAnExistingPassword() {
        String before = userRepository.findByEmailIgnoreCase(EMAIL).orElseThrow().getPasswordHash();

        runner.run(null);

        assertThat(userRepository.findByEmailIgnoreCase(EMAIL).orElseThrow().getPasswordHash()).isEqualTo(before);
    }
}
