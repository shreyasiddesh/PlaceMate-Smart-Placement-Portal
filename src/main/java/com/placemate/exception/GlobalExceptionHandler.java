package com.placemate.exception;

import com.placemate.dto.response.ErrorResponse;
import com.placemate.dto.response.ErrorResponse.FieldViolation;
import com.placemate.security.SecurityMessages;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns every exception thrown while handling a request into the same JSON error body (ErrorResponse).
 *
 * @RestControllerAdvice = @ControllerAdvice + @ResponseBody: one class that applies to ALL controllers
 * and writes its return values as JSON. Spring picks the most specific @ExceptionHandler for the thrown type.
 *
 * It extends ResponseEntityExceptionHandler, Spring's ready-made handler for web errors (unreadable body,
 * wrong HTTP method, unsupported media type, unknown URL, missing parameter ...). We override a few of its
 * methods so those also come out in our format.
 *
 * Rules: the client only sees messages WE wrote. Exception messages, class names, SQL and stack traces
 * go to the server log only. Request bodies and rejected values (which may be passwords) are never logged.
 *
 * Errors raised INSIDE the security filter chain (missing/invalid token, role mismatch on URL rules) never
 * reach this class; RestAuthenticationEntryPoint and RestAccessDeniedHandler answer those in the same JSON format.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final AuthenticationTrustResolver TRUST_RESOLVER = new AuthenticationTrustResolverImpl();

    private static final String MSG_VALIDATION = "Validation failed";
    private static final String MSG_UNREADABLE = "Malformed or unreadable request body";
    private static final String MSG_CONFLICT = "The request conflicts with existing data";
    private static final String MSG_UNEXPECTED = "An unexpected error occurred";

    // ------------------------------------------------------------------ our own exceptions

    /** Covers BadRequest (400), InvalidCredentials (401), ResourceNotFound (404), DuplicateResource (409). */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApiException(ApiException ex, HttpServletRequest request) {
        HttpStatus status = ex.getStatus();
        log.warn("{} {} -> {}: {}", request.getMethod(), request.getRequestURI(), status.value(), ex.getMessage());
        return ResponseEntity.status(status).body(ErrorResponse.of(status, ex.getMessage(), request.getRequestURI()));
    }

    // ------------------------------------------------------------------ database

    /**
     * Safety net when the database rejects data despite validation (typically two requests registering the
     * same email at the same moment). The constraint name and SQL are hidden from the client.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex, HttpServletRequest request) {
        log.warn("Data integrity violation on {} {}", request.getMethod(), request.getRequestURI());
        log.debug("Data integrity violation details", ex);
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ErrorResponse.of(HttpStatus.CONFLICT, MSG_CONFLICT, request.getRequestURI()));
    }

    // ------------------------------------------------------------------ JWT

    @ExceptionHandler(ExpiredJwtException.class)
    public ResponseEntity<ErrorResponse> handleExpiredJwt(ExpiredJwtException ex, HttpServletRequest request) {
        log.debug("Expired JWT on {} {}", request.getMethod(), request.getRequestURI());
        return unauthorized(request, SecurityMessages.TOKEN_EXPIRED);
    }

    /** Any other JWT problem (bad signature, malformed ...). The reason is not revealed to the client. */
    @ExceptionHandler(JwtException.class)
    public ResponseEntity<ErrorResponse> handleInvalidJwt(JwtException ex, HttpServletRequest request) {
        log.debug("Invalid JWT on {} {}: {}", request.getMethod(), request.getRequestURI(), ex.getClass().getSimpleName());
        return unauthorized(request, SecurityMessages.TOKEN_INVALID);
    }

    // ------------------------------------------------------------------ Spring Security

    /**
     * Thrown e.g. by @PreAuthorize inside a controller or service method. (Failures of the URL rules are
     * answered earlier by RestAccessDeniedHandler.) A logged-in user lacking the role gets 403; if nobody is
     * logged in the right answer is 401, so we check.
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || TRUST_RESOLVER.isAnonymous(authentication)) {
            return unauthorized(request, SecurityMessages.AUTHENTICATION_REQUIRED);
        }
        log.warn("Access denied for {} on {} {}", authentication.getName(), request.getMethod(), request.getRequestURI());
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ErrorResponse.of(HttpStatus.FORBIDDEN, SecurityMessages.FORBIDDEN, request.getRequestURI()));
    }

    /** Login problems (wrong password, unknown user, disabled account). Details are not revealed. */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthentication(AuthenticationException ex, HttpServletRequest request) {
        log.debug("Authentication failure on {} {}: {}", request.getMethod(), request.getRequestURI(), ex.getClass().getSimpleName());
        String message;
        if (ex instanceof BadCredentialsException || ex instanceof UsernameNotFoundException) {
            message = SecurityMessages.INVALID_CREDENTIALS;
        } else if (ex instanceof AccountStatusException) {
            message = SecurityMessages.ACCOUNT_NOT_ACTIVE;
        } else {
            message = SecurityMessages.AUTHENTICATION_REQUIRED;
        }
        return unauthorized(request, message);
    }

    private static ResponseEntity<ErrorResponse> unauthorized(HttpServletRequest request, String message) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .body(ErrorResponse.of(HttpStatus.UNAUTHORIZED, message, request.getRequestURI()));
    }

    // ------------------------------------------------------------------ anything else (500)

    /** Last resort. The client gets a generic message and an errorId; the full stack trace goes to the log under that id. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        String errorId = UUID.randomUUID().toString();
        log.error("Unexpected error [{}] on {} {}", errorId, request.getMethod(), request.getRequestURI(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                ErrorResponse.of(HttpStatus.INTERNAL_SERVER_ERROR, MSG_UNEXPECTED, request.getRequestURI()).withErrorId(errorId));
    }

    // ------------------------------------------------------------------ Spring MVC errors (overrides)

    /** @Valid failed on a request body: 400 with one entry per problem, sorted for stable output. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldViolation> violations = new ArrayList<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(error -> violations.add(new FieldViolation(error.getField(), error.getDefaultMessage())));
        ex.getBindingResult().getGlobalErrors()
                .forEach(error -> violations.add(new FieldViolation(error.getObjectName(), error.getDefaultMessage())));
        violations.sort(Comparator.comparing(FieldViolation::field).thenComparing(FieldViolation::message));
        log.debug("Validation failed on {}: {} problem(s)", path(request), violations.size());

        ErrorResponse body = ErrorResponse.of(HttpStatus.BAD_REQUEST, MSG_VALIDATION, path(request)).withFieldErrors(violations);
        return new ResponseEntity<>(body, headers, HttpStatus.BAD_REQUEST);
    }

    /** Invalid JSON, wrong value type (e.g. text for a number)... The parser's message is NOT passed on. */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        log.debug("Unreadable request body on {}", path(request));
        return new ResponseEntity<>(ErrorResponse.of(HttpStatus.BAD_REQUEST, MSG_UNREADABLE, path(request)), headers, HttpStatus.BAD_REQUEST);
    }

    /**
     * All remaining Spring MVC exceptions (405 wrong method, 415 unsupported media type, 404 unknown URL,
     * missing parameter, type mismatch ...) pass through here. We replace Spring's body with ours and a
     * fixed message per status.
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode statusCode, WebRequest request) {
        HttpStatus status = HttpStatus.resolve(statusCode.value());
        if (status == null) {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }
        if (status.is5xxServerError()) {
            String errorId = UUID.randomUUID().toString();
            log.error("Server error [{}] on {}", errorId, path(request), ex);
            return new ResponseEntity<>(ErrorResponse.of(status, MSG_UNEXPECTED, path(request)).withErrorId(errorId), headers, status);
        }
        log.debug("{} on {}: {}", status.value(), path(request), ex.getClass().getSimpleName());
        return new ResponseEntity<>(ErrorResponse.of(status, safeMessage(status), path(request)), headers, status);
    }

    private static String safeMessage(HttpStatus status) {
        return switch (status) {
            case BAD_REQUEST -> "Invalid request";
            case NOT_FOUND -> "Resource not found";
            case METHOD_NOT_ALLOWED -> "HTTP method not allowed for this endpoint";
            case NOT_ACCEPTABLE -> "Requested response format is not available";
            case UNSUPPORTED_MEDIA_TYPE -> "Unsupported media type";
            default -> "The request could not be processed";
        };
    }

    private static String path(WebRequest request) {
        return request instanceof ServletWebRequest servletRequest ? servletRequest.getRequest().getRequestURI() : "";
    }
}
