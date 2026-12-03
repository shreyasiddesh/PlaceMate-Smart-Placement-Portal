package com.placemate.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.placemate.security.JwtUtil;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * Starts tiny Spring contexts (no web server, no database) to prove that our configuration is
 * bound correctly AND that bad configuration stops the application at startup (fail fast).
 */
class AppPropertiesBindingTest {

    private static final String GOOD_SECRET = Base64.getEncoder().encodeToString(new byte[48]);

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(AppPropertiesConfig.class, JwtUtil.class)
            .withPropertyValues("app.cors.allowed-origins=http://localhost:5500");

    @Test
    void validConfigurationStartsAndUsesDefaults() {
        runner.withPropertyValues("app.jwt.secret=" + GOOD_SECRET).run(context -> {
            assertThat(context).hasNotFailed().hasSingleBean(JwtUtil.class);
            assertThat(context.getBean(JwtProperties.class).expirationMinutes()).isEqualTo(60);
            assertThat(context.getBean(CorsProperties.class).maxAgeSeconds()).isEqualTo(3600);
            assertThat(context.getBean(AdminProperties.class).email()).isEqualTo("admin@placemate.test");
            assertThat(context.getBean(AdminProperties.class).hasPassword()).isFalse();
        });
    }

    @Test
    void missingJwtSecretStopsTheApplication() {
        runner.run(context -> assertThat(context).hasFailed().getFailure().hasStackTraceContaining("app.jwt.secret"));
    }

    @Test
    void blankJwtSecretStopsTheApplication() {
        runner.withPropertyValues("app.jwt.secret=   ")
                .run(context -> assertThat(context).hasFailed().getFailure().hasStackTraceContaining("app.jwt.secret"));
    }

    @Test
    void tooShortJwtSecretStopsTheApplication() {
        String shortSecret = Base64.getEncoder().encodeToString(new byte[16]);
        runner.withPropertyValues("app.jwt.secret=" + shortSecret)
                .run(context -> assertThat(context).hasFailed().getFailure().hasStackTraceContaining("at least 32 bytes"));
    }

    @Test
    void jwtSecretThatIsNotBase64StopsTheApplication() {
        runner.withPropertyValues("app.jwt.secret=not base64 !!!")
                .run(context -> assertThat(context).hasFailed().getFailure().hasStackTraceContaining("Base64"));
    }

    @Test
    void tokenLifetimeOutsideTheAllowedRangeStopsTheApplication() {
        runner.withPropertyValues("app.jwt.secret=" + GOOD_SECRET, "app.jwt.expiration-minutes=0")
                .run(context -> assertThat(context).hasFailed());
        runner.withPropertyValues("app.jwt.secret=" + GOOD_SECRET, "app.jwt.expiration-minutes=100000")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void customTokenLifetimeIsApplied() {
        runner.withPropertyValues("app.jwt.secret=" + GOOD_SECRET, "app.jwt.expiration-minutes=15").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(JwtUtil.class).getTokenLifetimeSeconds()).isEqualTo(900);
        });
    }

    @Test
    void corsOriginsAreSplitAndTrimmed() {
        new ApplicationContextRunner()
                .withUserConfiguration(AppPropertiesConfig.class)
                .withPropertyValues("app.jwt.secret=" + GOOD_SECRET,
                        "app.cors.allowed-origins= http://localhost:5500 , http://localhost:8080 ")
                .run(context -> assertThat(context.getBean(CorsProperties.class).allowedOrigins())
                        .containsExactly("http://localhost:5500", "http://localhost:8080"));
    }

    @Test
    void corsWildcardOriginIsRejected() {
        new ApplicationContextRunner()
                .withUserConfiguration(AppPropertiesConfig.class)
                .withPropertyValues("app.jwt.secret=" + GOOD_SECRET, "app.cors.allowed-origins=*")
                .run(context -> assertThat(context).hasFailed().getFailure().hasStackTraceContaining("wildcard"));
    }

    @Test
    void emptyCorsOriginListIsRejected() {
        new ApplicationContextRunner()
                .withUserConfiguration(AppPropertiesConfig.class)
                .withPropertyValues("app.jwt.secret=" + GOOD_SECRET, "app.cors.allowed-origins=")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void secretsAreMaskedInToString() {
        JwtProperties jwt = new JwtProperties(GOOD_SECRET, 60);
        AdminProperties admin = new AdminProperties("admin@placemate.test", "Sup3r-Secret!");

        assertThat(jwt.toString()).doesNotContain(GOOD_SECRET).contains("****");
        assertThat(admin.toString()).doesNotContain("Sup3r-Secret!").contains("****");
        assertThat(new AdminProperties("admin@placemate.test", "").toString()).contains("<not set>");
    }
}
