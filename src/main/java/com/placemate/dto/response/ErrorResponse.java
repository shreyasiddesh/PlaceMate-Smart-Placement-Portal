package com.placemate.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;

/**
 * The ONE JSON shape of every error the API returns (400, 401, 403, 404, 409, 500 ...):
 * {timestamp, status, error, message, path, fieldErrors?, errorId?}.
 * It never contains stack traces, SQL, class names, passwords, hashes or secrets.
 *
 * @param fieldErrors per-field validation problems (only for 400 validation errors)
 * @param errorId     random reference for unexpected 500 errors, also written to the server log
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        List<FieldViolation> fieldErrors,
        String errorId) {

    /** One validation problem. Only the message is reported, never the rejected value (it could be a password). */
    public record FieldViolation(String field, String message) {
    }

    public static ErrorResponse of(HttpStatus status, String message, String path) {
        return new ErrorResponse(Instant.now(), status.value(), status.getReasonPhrase(), message, path, null, null);
    }

    public ErrorResponse withFieldErrors(List<FieldViolation> violations) {
        return new ErrorResponse(timestamp, status, error, message, path, violations, errorId);
    }

    public ErrorResponse withErrorId(String id) {
        return new ErrorResponse(timestamp, status, error, message, path, fieldErrors, id);
    }
}
