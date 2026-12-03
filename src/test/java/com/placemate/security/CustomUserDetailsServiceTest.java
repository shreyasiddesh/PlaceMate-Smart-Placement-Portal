package com.placemate.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.placemate.entity.User;
import com.placemate.entity.enums.UserRole;
import com.placemate.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.util.ReflectionTestUtils;

/** Unit test with a mocked repository (no Spring, no database). */
@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    @Mock
    UserRepository userRepository;

    @InjectMocks
    CustomUserDetailsService service;

    private static User user(long id, String email, UserRole role, boolean enabled) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", id); // the id has no setter on purpose
        user.setEmail(email);
        user.setPasswordHash("$2a$10$abcdefghijklmnopqrstuuabcdefghijklmnopqrstuvwxyz01234");
        user.setRole(role);
        user.setEnabled(enabled);
        return user;
    }

    @Test
    void mapsTheDatabaseUserToAnAuthenticatedUserWithAPrefixedRole() {
        when(userRepository.findByEmailIgnoreCase("a@placemate.test"))
                .thenReturn(Optional.of(user(5L, "a@placemate.test", UserRole.RECRUITER, true)));

        AuthenticatedUser result = service.loadUserByUsername("a@placemate.test");

        assertThat(result.getId()).isEqualTo(5L);
        assertThat(result.getUsername()).isEqualTo("a@placemate.test");
        assertThat(result.getRole()).isEqualTo(UserRole.RECRUITER);
        assertThat(result.getAuthorities()).extracting(Object::toString).containsExactly("ROLE_RECRUITER");
        assertThat(result.isEnabled()).isTrue();
        assertThat(result.getPassword()).startsWith("$2a$");
    }

    @Test
    void reflectsADisabledAccount() {
        when(userRepository.findByEmailIgnoreCase("d@placemate.test"))
                .thenReturn(Optional.of(user(6L, "d@placemate.test", UserRole.STUDENT, false)));

        assertThat(service.loadUserByUsername("d@placemate.test").isEnabled()).isFalse();
    }

    @Test
    void everyRoleBecomesItsOwnAuthority() {
        for (UserRole role : UserRole.values()) {
            when(userRepository.findByEmailIgnoreCase(role.name().toLowerCase() + "@placemate.test"))
                    .thenReturn(Optional.of(user(1L, role.name().toLowerCase() + "@placemate.test", role, true)));
            assertThat(service.loadUserByUsername(role.name().toLowerCase() + "@placemate.test").getAuthorities())
                    .extracting(Object::toString).containsExactly("ROLE_" + role.name());
        }
    }

    @Test
    void unknownEmailThrowsWithoutRevealingTheEmail() {
        when(userRepository.findByEmailIgnoreCase("ghost@placemate.test")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadUserByUsername("ghost@placemate.test"))
                .isInstanceOf(UsernameNotFoundException.class)
                .message().doesNotContain("ghost@placemate.test");
    }

    @Test
    void surroundingWhitespaceIsTrimmedBeforeTheLookup() {
        when(userRepository.findByEmailIgnoreCase("a@placemate.test"))
                .thenReturn(Optional.of(user(5L, "a@placemate.test", UserRole.STUDENT, true)));

        service.loadUserByUsername("  a@placemate.test  ");

        verify(userRepository).findByEmailIgnoreCase("a@placemate.test");
    }

    @Test
    void nullEmailIsTreatedAsNotFound() {
        when(userRepository.findByEmailIgnoreCase("")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadUserByUsername(null)).isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void toStringNeverContainsThePasswordHash() {
        AuthenticatedUser result = AuthenticatedUser.from(user(9L, "h@placemate.test", UserRole.ADMIN, true));
        assertThat(result.toString()).doesNotContain("$2a$").contains("h@placemate.test");
    }
}
