package com.placemate.security;

import java.util.List;
import java.util.Map;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * TEST-ONLY endpoints used to exercise the security rules before real controllers exist.
 * @TestComponent keeps it out of normal component scanning; tests opt in with @Import.
 * The URL prefixes match the rules in SecurityConfig.
 */
@TestComponent
@RestController
public class SecurityProbeController {

    @GetMapping("/api/student/probe")
    public Map<String, String> student() {
        return Map.of("area", "student");
    }

    @GetMapping("/api/recruiter/probe")
    public Map<String, String> recruiter() {
        return Map.of("area", "recruiter");
    }

    /** Stands in for the future "post a job" operation: only an APPROVED recruiter may call it. */
    @GetMapping("/api/recruiter/jobs-probe")
    @RequiresApprovedRecruiter
    public Map<String, String> approvedRecruiterOnly() {
        return Map.of("area", "approved recruiter");
    }

    @GetMapping("/api/admin/probe")
    public Map<String, String> admin() {
        return Map.of("area", "admin");
    }

    /** Only the generic "must be logged in" rule applies to this URL. */
    @GetMapping("/api/probe/authenticated")
    public Map<String, String> authenticated() {
        return Map.of("area", "any logged-in user");
    }

    /** The URL rule only demands a login; the annotation demands the ADMIN role (method-level security). */
    @GetMapping("/api/probe/admin-method")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, String> adminByAnnotation() {
        return Map.of("area", "admin by @PreAuthorize");
    }

    /** Shows what Spring Security believes about the caller. */
    @GetMapping("/api/probe/whoami")
    public Map<String, Object> whoAmI(@AuthenticationPrincipal AuthenticatedUser user, Authentication authentication) {
        List<String> authorities = authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
        return Map.of("id", user.getId(), "email", user.getEmail(), "role", user.getRole().name(), "authorities", authorities);
    }
}
