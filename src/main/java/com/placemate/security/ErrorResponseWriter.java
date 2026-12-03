package com.placemate.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placemate.dto.response.ErrorResponse;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/**
 * Writes an ErrorResponse straight to the servlet response. Needed because 401/403 raised inside the
 * security filter chain happen BEFORE Spring MVC, so @RestControllerAdvice never sees them.
 */
final class ErrorResponseWriter {

    private ErrorResponseWriter() {
    }

    static void write(ObjectMapper objectMapper, HttpServletResponse response, ErrorResponse body, boolean bearerChallenge)
            throws IOException {
        response.setStatus(body.status());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        if (bearerChallenge) {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer"); // tells clients which scheme to use
        }
        objectMapper.writeValue(response.getWriter(), body);
    }
}
