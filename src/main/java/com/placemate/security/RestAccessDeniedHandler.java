package com.placemate.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placemate.dto.response.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/**
 * Called when an AUTHENTICATED user lacks the required role (e.g. a student calls /api/admin/**).
 * Answers 403 with our JSON error body. (Unauthenticated callers get 401 from the entry point instead.)
 */
@Component
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private static final Logger log = LoggerFactory.getLogger(RestAccessDeniedHandler.class);

    private final ObjectMapper objectMapper;

    public RestAccessDeniedHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException ex)
            throws IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        log.warn("Access denied for {} on {} {}", authentication == null ? "unknown" : authentication.getName(),
                request.getMethod(), request.getRequestURI());
        ErrorResponseWriter.write(objectMapper, response,
                ErrorResponse.of(HttpStatus.FORBIDDEN, SecurityMessages.FORBIDDEN, request.getRequestURI()), false);
    }
}
