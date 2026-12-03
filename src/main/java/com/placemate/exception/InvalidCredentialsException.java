package com.placemate.exception;

import org.springframework.http.HttpStatus;

/**
 * 401 - login failed. The default message is deliberately the same for "unknown email" and
 * "wrong password" so attackers cannot discover which emails are registered.
 */
public class InvalidCredentialsException extends ApiException {

    public InvalidCredentialsException() {
        this("Invalid email or password");
    }

    public InvalidCredentialsException(String message) {
        super(HttpStatus.UNAUTHORIZED, message);
    }
}
