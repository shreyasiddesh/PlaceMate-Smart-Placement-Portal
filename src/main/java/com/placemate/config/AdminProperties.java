package com.placemate.config;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Bootstrap settings for the administrator account, bound from "app.admin.*".
 * Admins can never self-register; the only way to give the seeded admin a password
 * is the ADMIN_PASSWORD environment variable, used by AdminBootstrapRunner (Phase 2D).
 *
 * @param email    email of the seeded admin account
 * @param password plain password from the environment; blank means "do nothing"
 */
@Validated
@ConfigurationProperties(prefix = "app.admin")
public record AdminProperties(
        @DefaultValue("admin@placemate.test") @NotBlank @Email String email,
        String password) {

    public boolean hasPassword() {
        return password != null && !password.isBlank();
    }

    /** Never print the password. */
    @Override
    public String toString() {
        return "AdminProperties[email=" + email + ", password=" + (hasPassword() ? "****" : "<not set>") + "]";
    }
}
