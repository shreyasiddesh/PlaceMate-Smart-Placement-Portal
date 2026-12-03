package com.placemate.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * JWT settings bound from the "app.jwt.*" properties (which come from environment variables).
 *
 * @param secret            Base64-encoded HMAC key; must decode to at least 32 bytes (checked by JwtUtil)
 * @param expirationMinutes lifetime of an access token; 1 minute to 24 hours, default 60
 */
@Validated
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        @NotBlank(message = "app.jwt.secret (environment variable JWT_SECRET) must be set") String secret,
        @DefaultValue("60") @Min(1) @Max(1440) long expirationMinutes) {

    /** A record's generated toString() would print the secret, so we mask it. */
    @Override
    public String toString() {
        return "JwtProperties[secret=****, expirationMinutes=" + expirationMinutes + "]";
    }
}
