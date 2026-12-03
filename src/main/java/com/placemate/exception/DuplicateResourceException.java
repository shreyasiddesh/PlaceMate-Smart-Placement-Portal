package com.placemate.exception;

import org.springframework.http.HttpStatus;

/** 409 - the record already exists (duplicate email, roll number ...). */
public class DuplicateResourceException extends ApiException {

    public DuplicateResourceException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
