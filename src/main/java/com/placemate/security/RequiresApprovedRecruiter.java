package com.placemate.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Put this on any controller or service method that only an APPROVED recruiter may use, for example
 * posting or editing jobs (Phase 4). An unapproved recruiter gets 403.
 *
 * It is a "meta-annotation": a shortcut for the long @PreAuthorize expression, so the rule is written once.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@PreAuthorize("hasRole('RECRUITER') and @securityGuard.isApprovedRecruiter(authentication)")
public @interface RequiresApprovedRecruiter {
}
