package com.placemate.exception;

import org.springframework.http.HttpStatus;

/**
 * Base class of our own business exceptions. Each carries the HTTP status it maps to, so
 * GlobalExceptionHandler needs only ONE handler method for all of them. The message of an
 * ApiException is written by us and is always safe to show to the client.
 */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;

    protected ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
