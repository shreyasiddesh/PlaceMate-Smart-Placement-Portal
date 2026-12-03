package com.placemate.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.placemate.config.AdminProperties;
import com.placemate.entity.User;
import com.placemate.entity.enums.UserRole;
import com.placemate.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Unit test of the admin bootstrap logic with a mocked repository and the real strict encoder. */
@ExtendWith(MockitoExtension.class)
class AdminBootstrapRunnerTest {

    private static final String EMAIL = "admin@placemate.test";
    private static final String PASSWORD = "Adm1n!Secure#Pass";

    @Mock
    UserRepository userRepository;

    private final PasswordEncoder encoder = new StrictBcryptPasswordEncoder();

    private AdminBootstrapRunner runner(String email, String password) {
        return new AdminBootstrapRunner(new AdminProperties(email, password), userRepository, encoder);
    }

    private static User user(UserRole role, String hash) {
        User user = new User();
        user.setEmail(EMAIL);
        user.setRole(role);
        user.setPasswordHash(hash);
        return user;
    }

    @Test
    void doesNothingWhenNoPasswordIsConfigured() {
        runner(EMAIL, "").run(null);
        runner(EMAIL, null).run(null);
        runner(EMAIL, "   ").run(null);

        verify(userRepository, never()).findByEmailIgnoreCase(any());
        verify(userRepository, never()).save(any());
    }

    @Test
    void initialisesTheSeededAdminWhoStillHasThePlaceholderHash() {
        User seeded = user(UserRole.ADMIN, "!SAMPLE_NO_LOGIN");
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(seeded));

        runner(EMAIL, PASSWORD).run(null);

        verify(userRepository).save(seeded);
        assertThat(seeded.getPasswordHash()).startsWith("$2").doesNotContain(PASSWORD);
        assertThat(encoder.matches(PASSWORD, seeded.getPasswordHash())).isTrue();
    }

    @Test
    void doesNotOverwriteAPasswordTheAdminAlreadyHas() {
        String realHash = encoder.encode("Chang3d!ByTheAdmin");
        User admin = user(UserRole.ADMIN, realHash);
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(admin));

        runner(EMAIL, PASSWORD).run(null);

        verify(userRepository, never()).save(any());
        assertThat(admin.getPasswordHash()).isEqualTo(realHash);
    }

    @Test
    void createsTheAdminWhenNoUserHasThatEmail() {
        when(userRepository.findByEmailIgnoreCase("boss@placemate.test")).thenReturn(Optional.empty());

        runner("  Boss@PlaceMate.test ", PASSWORD).run(null);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User created = captor.getValue();
        assertThat(created.getEmail()).isEqualTo("boss@placemate.test");          // normalised
        assertThat(created.getRole()).isEqualTo(UserRole.ADMIN);
        assertThat(created.isEnabled()).isTrue();
        assertThat(encoder.matches(PASSWORD, created.getPasswordHash())).isTrue();
    }

    @Test
    void refusesToPromoteAnExistingNonAdminAccount() {
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(user(UserRole.STUDENT, "!SAMPLE_NO_LOGIN")));

        assertThatThrownBy(() -> runner(EMAIL, PASSWORD).run(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("non-admin");
        verify(userRepository, never()).save(any());
    }

    @Test
    void failsStartupForAWeakPasswordWithoutPrintingIt() {
        assertThatThrownBy(() -> runner(EMAIL, "weakpass").run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("password policy")
                .message().doesNotContain("weakpass");
        verify(userRepository, never()).save(any());
    }

    @Test
    void failsStartupWhenThePasswordContainsTheAdminEmailName() {
        assertThatThrownBy(() -> runner(EMAIL, "My-Admin-Pa55!word").run(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("email");
    }
}
