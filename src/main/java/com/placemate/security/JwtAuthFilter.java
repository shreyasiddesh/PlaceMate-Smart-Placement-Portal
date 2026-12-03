package com.placemate.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Runs once per request, before the authorization rules, and answers one question:
 * "who is calling?".
 *
 *  1. Read "Authorization: Bearer &lt;jwt&gt;". No token = anonymous request (public endpoints still work).
 *  2. Verify signature, expiry, issuer and subject (JwtUtil.parseClaims).
 *  3. Load the user from the DATABASE by the token's subject. Role and enabled flag come from that row,
 *     NOT from the token, so a role change or a disabled account is effective immediately.
 *  4. The token's user id must equal the database user id (protects against a deleted account's email
 *     being re-registered by someone else).
 *  5. Put the user into the SecurityContext. Spring Security's authorization rules then read it.
 *
 * The filter never rejects a request itself. On any problem it only records WHY in a request attribute and
 * leaves the context empty; if the endpoint needs authentication, RestAuthenticationEntryPoint then answers
 * 401 with the matching message. That way an old or expired token in the header cannot block public
 * endpoints such as login.
 *
 * This class is deliberately NOT a Spring bean: SecurityConfig creates it inside the security filter chain.
 * (A Filter bean would also be registered a second time in the servlet container.)
 */
public class JwtAuthFilter extends OncePerRequestFilter {

    /** Request attribute holding the AuthFailure (if any), read by RestAuthenticationEntryPoint. */
    public static final String FAILURE_ATTRIBUTE = JwtAuthFilter.class.getName() + ".FAILURE";

    /** Why a presented token was not accepted. */
    public enum AuthFailure { EXPIRED, INVALID, DISABLED }

    private static final Logger log = LoggerFactory.getLogger(JwtAuthFilter.class);
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtUtil jwtUtil;
    private final CustomUserDetailsService userDetailsService;

    public JwtAuthFilter(JwtUtil jwtUtil, CustomUserDetailsService userDetailsService) {
        this.jwtUtil = jwtUtil;
        this.userDetailsService = userDetailsService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        boolean bearer = header != null && header.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length());

        if (bearer && SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = header.substring(BEARER_PREFIX.length()).trim();
            AuthFailure failure = authenticate(token, request);
            if (failure != null) {
                request.setAttribute(FAILURE_ATTRIBUTE, failure);
            }
        }
        // Other schemes (e.g. "Basic ...") are ignored: the request stays anonymous.
        chain.doFilter(request, response);
    }

    /** Returns null on success, otherwise the reason the token was refused. */
    private AuthFailure authenticate(String token, HttpServletRequest request) {
        try {
            Claims claims = jwtUtil.parseClaims(token);                       // signature, expiry, issuer, subject
            AuthenticatedUser user = userDetailsService.loadUserByUsername(claims.getSubject()); // DB: role + enabled

            Number tokenUserId = claims.get(JwtUtil.CLAIM_USER_ID, Number.class);
            if (tokenUserId == null || tokenUserId.longValue() != user.getId()) {
                log.debug("JWT user id does not match the database user for the subject");
                return AuthFailure.INVALID;
            }
            if (!user.isEnabled()) {
                log.debug("Rejected token of a disabled user (id={})", user.getId());
                return AuthFailure.DISABLED;
            }

            UsernamePasswordAuthenticationToken authentication =
                    UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities());
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);
            return null;
        } catch (ExpiredJwtException ex) {
            return AuthFailure.EXPIRED;
        } catch (JwtException | IllegalArgumentException | UsernameNotFoundException ex) {
            log.debug("Rejected JWT: {}", ex.getClass().getSimpleName());
            return AuthFailure.INVALID;
        }
    }
}
