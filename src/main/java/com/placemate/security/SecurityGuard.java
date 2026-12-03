package com.placemate.security;

import com.placemate.entity.Recruiter;
import com.placemate.repository.RecruiterRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/**
 * Answers authorization questions that a role alone cannot answer. Referenced from SpEL expressions as
 * "@securityGuard" (the bean name). It asks the DATABASE every time, so an approval that an admin revokes
 * takes effect on the very next request, even with the same token.
 */
@Component("securityGuard")
public class SecurityGuard {

    private final RecruiterRepository recruiterRepository;

    public SecurityGuard(RecruiterRepository recruiterRepository) {
        this.recruiterRepository = recruiterRepository;
    }

    /** True only for a logged-in recruiter whose profile an admin has approved. */
    public boolean isApprovedRecruiter(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            return false;
        }
        return recruiterRepository.findByUserId(user.getId()).map(Recruiter::isApproved).orElse(false);
    }
}
