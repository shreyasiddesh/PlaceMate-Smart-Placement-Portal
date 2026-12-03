package com.placemate.exception;

import org.springframework.http.HttpStatus;

/** 400 - the request is well-formed but breaks a business rule (e.g. wrong current password). */
public class BadRequestException extends ApiException {

    public BadRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
