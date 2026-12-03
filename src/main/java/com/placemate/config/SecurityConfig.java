package com.placemate.config;

import com.placemate.security.CustomUserDetailsService;
import com.placemate.security.JwtAuthFilter;
import com.placemate.security.JwtUtil;
import com.placemate.security.RestAccessDeniedHandler;
import com.placemate.security.RestAuthenticationEntryPoint;
import com.placemate.security.StrictBcryptPasswordEncoder;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * The security rules of the whole application.
 *
 * @EnableWebSecurity    turns on Spring Security's web support (a chain of servlet filters in front of every request).
 * @EnableMethodSecurity turns on @PreAuthorize / @PostAuthorize on controller and service methods. URL rules below are
 *                       the first line of defence; @PreAuthorize on methods is the second (defence in depth).
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    /**
     * BCrypt: slow, salted one-way hashing. The salt is stored inside the hash, so equal passwords get
     * different hashes. The strict variant also refuses passwords over BCrypt's 72-byte limit instead of
     * silently truncating them.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new StrictBcryptPasswordEncoder();
    }

    /**
     * The component that checks "email + password" during login (Phase 2D). Spring builds it from our
     * CustomUserDetailsService and PasswordEncoder beans.
     */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    /** CORS: which browser origins (our HTML/JS frontend) may call the API. Origins come from app.cors.* settings. */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(CorsProperties properties) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(properties.allowedOrigins());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        configuration.setAllowCredentials(false); // we use an Authorization header, not cookies
        configuration.setMaxAge(properties.maxAgeSeconds());

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtUtil jwtUtil,
            CustomUserDetailsService userDetailsService, RestAuthenticationEntryPoint authenticationEntryPoint,
            RestAccessDeniedHandler accessDeniedHandler) throws Exception {

        http
                // CSRF protects cookie-based sessions. We have no cookies and no session, only a bearer token
                // that the browser never sends automatically, so CSRF protection is not needed.
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())                       // uses the CorsConfigurationSource bean above
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(authenticationEntryPoint)   // 401 JSON
                        .accessDeniedHandler(accessDeniedHandler))            // 403 JSON
                .authorizeHttpRequests(authorize -> authorize
                        // public
                        .requestMatchers("/api/health", "/api/auth/login", "/api/auth/register/**").permitAll()
                        .requestMatchers("/error").permitAll()                // container-level error dispatch
                        // the static frontend (HTML/CSS/JS in src/main/resources/static); they hold no data, the API is protected
                        .requestMatchers(HttpMethod.GET, "/", "/*.html", "/css/**", "/js/**", "/favicon.ico").permitAll()
                        // role areas
                        .requestMatchers("/api/student/**").hasRole("STUDENT")
                        .requestMatchers("/api/recruiter/**").hasRole("RECRUITER")
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        // everything else (including /api/auth/me and unknown URLs) needs a valid login
                        .anyRequest().authenticated())
                // Our filter identifies the caller before Spring's own login filter would run.
                .addFilterBefore(new JwtAuthFilter(jwtUtil, userDetailsService), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
