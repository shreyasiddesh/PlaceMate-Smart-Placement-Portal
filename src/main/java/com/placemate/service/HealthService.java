package com.placemate.service;

import com.placemate.dto.response.HealthResponse;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Business logic of the health check: can we really talk to the database? */
@Service
public class HealthService {

    private static final Logger log = LoggerFactory.getLogger(HealthService.class);

    private final JdbcTemplate jdbcTemplate;
    private final String applicationName;

    /** Constructor injection: Spring passes in the beans it needs (preferred over field @Autowired). */
    public HealthService(JdbcTemplate jdbcTemplate, @Value("${spring.application.name}") String applicationName) {
        this.jdbcTemplate = jdbcTemplate;
        this.applicationName = applicationName;
    }

    public HealthResponse check() {
        boolean databaseUp = isDatabaseUp();
        return new HealthResponse(databaseUp ? "UP" : "DOWN", applicationName,
                databaseUp ? "UP" : "DOWN", Instant.now());
    }

    private boolean isDatabaseUp() {
        try {
            Integer one = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            return one != null && one == 1;
        } catch (Exception ex) {
            log.error("Database health check failed", ex);
            return false;
        }
    }
}
