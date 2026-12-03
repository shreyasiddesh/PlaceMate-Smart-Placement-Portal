package com.placemate.security;

import com.placemate.entity.User;
import com.placemate.entity.enums.UserRole;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * The identity Spring Security works with after login: who the user is, their role and whether the
 * account is enabled. It is a snapshot of the DATABASE row taken for the current request, never of
 * the JWT, so a role change or a disabled account takes effect immediately.
 *
 * The role becomes the authority "ROLE_STUDENT" / "ROLE_RECRUITER" / "ROLE_ADMIN". Spring's
 * hasRole('STUDENT') automatically adds the "ROLE_" prefix when it compares.
 */
public final class AuthenticatedUser implements UserDetails {

    private final Long id;
    private final String email;
    private final String passwordHash;
    private final UserRole role;
    private final boolean enabled;

    private AuthenticatedUser(Long id, String email, String passwordHash, UserRole role, boolean enabled) {
        this.id = id;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.enabled = enabled;
    }

    public static AuthenticatedUser from(User user) {
        return new AuthenticatedUser(user.getId(), user.getEmail(), user.getPasswordHash(), user.getRole(), user.isEnabled());
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public UserRole getRole() {
        return role;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    /** Needed by Spring's password check during login (the BCrypt hash, never a plain password). */
    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    /** Never print the hash. */
    @Override
    public String toString() {
        return "AuthenticatedUser[id=" + id + ", email=" + email + ", role=" + role + ", enabled=" + enabled + "]";
    }
}
