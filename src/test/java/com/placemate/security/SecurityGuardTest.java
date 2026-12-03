package com.placemate.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.placemate.entity.Recruiter;
import com.placemate.entity.User;
import com.placemate.entity.enums.UserRole;
import com.placemate.repository.RecruiterRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class SecurityGuardTest {

    @Mock
    RecruiterRepository recruiterRepository;

    @InjectMocks
    SecurityGuard guard;

    private static Authentication loggedIn(long userId) {
        User user = new User();
        ReflectionTestUtils.setField(user, "id", userId);
        user.setEmail("r@placemate.test");
        user.setPasswordHash("!x");
        user.setRole(UserRole.RECRUITER);
        AuthenticatedUser principal = AuthenticatedUser.from(user);
        return UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
    }

    private static Recruiter recruiter(boolean approved) {
        Recruiter recruiter = new Recruiter();
        recruiter.setApproved(approved);
        return recruiter;
    }

    @Test
    void approvedRecruiterPasses() {
        when(recruiterRepository.findByUserId(5L)).thenReturn(Optional.of(recruiter(true)));
        assertThat(guard.isApprovedRecruiter(loggedIn(5L))).isTrue();
    }

    @Test
    void unapprovedRecruiterIsRefused() {
        when(recruiterRepository.findByUserId(5L)).thenReturn(Optional.of(recruiter(false)));
        assertThat(guard.isApprovedRecruiter(loggedIn(5L))).isFalse();
    }

    @Test
    void userWithoutARecruiterProfileIsRefused() {
        when(recruiterRepository.findByUserId(5L)).thenReturn(Optional.empty());
        assertThat(guard.isApprovedRecruiter(loggedIn(5L))).isFalse();
    }

    @Test
    void anonymousOrMissingAuthenticationIsRefused() {
        assertThat(guard.isApprovedRecruiter(null)).isFalse();
        assertThat(guard.isApprovedRecruiter(new AnonymousAuthenticationToken("k", "anonymousUser",
                List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))))).isFalse();
    }
}
