package com.placemate.config;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Browser origins allowed to call the API (CORS), bound from "app.cors.*".
 * An origin is scheme + host + port, e.g. http://localhost:5500.
 *
 * @param allowedOrigins exact origins; the wildcard "*" is rejected on purpose
 * @param maxAgeSeconds  how long the browser may cache the CORS pre-flight answer
 */
@Validated
@ConfigurationProperties(prefix = "app.cors")
public record CorsProperties(
        @NotEmpty List<String> allowedOrigins,
        @DefaultValue("3600") long maxAgeSeconds) {

    /** Compact constructor: runs on every instance, so invalid config stops the application at startup. */
    public CorsProperties {
        if (allowedOrigins != null) {
            allowedOrigins = allowedOrigins.stream().map(String::trim).filter(o -> !o.isEmpty()).toList();
            if (allowedOrigins.contains("*")) {
                throw new IllegalArgumentException(
                        "app.cors.allowed-origins must list explicit origins; the wildcard '*' is not allowed");
            }
        }
    }
}
