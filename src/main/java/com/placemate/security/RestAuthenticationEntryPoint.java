package com.placemate.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placemate.dto.response.ErrorResponse;
import com.placemate.security.JwtAuthFilter.AuthFailure;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/**
 * Called by Spring Security when an UNAUTHENTICATED caller reaches a protected endpoint. Answers
 * 401 with our JSON error body; the message depends on why the JwtAuthFilter refused the token
 * (expired, invalid, disabled account) or says authentication is required if no token was sent.
 */
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    public RestAuthenticationEntryPoint(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException ex)
            throws IOException {
        AuthFailure failure = (AuthFailure) request.getAttribute(JwtAuthFilter.FAILURE_ATTRIBUTE);
        String message = failure == null ? SecurityMessages.AUTHENTICATION_REQUIRED : switch (failure) {
            case EXPIRED -> SecurityMessages.TOKEN_EXPIRED;
            case INVALID -> SecurityMessages.TOKEN_INVALID;
            case DISABLED -> SecurityMessages.ACCOUNT_DISABLED;
        };
        ErrorResponseWriter.write(objectMapper, response,
                ErrorResponse.of(HttpStatus.UNAUTHORIZED, message, request.getRequestURI()), true);
    }
}
