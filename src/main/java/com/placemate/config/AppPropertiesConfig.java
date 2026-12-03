package com.placemate.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Registers our @ConfigurationProperties classes as Spring beans so they can be injected anywhere.
 * (Kept in its own class so the Phase 1 PlaceMateApplication class stays untouched.)
 */
@Configuration
@EnableConfigurationProperties({JwtProperties.class, CorsProperties.class, AdminProperties.class})
public class AppPropertiesConfig {
}
