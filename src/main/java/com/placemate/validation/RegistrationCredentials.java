package com.placemate.validation;

/**
 * Implemented by registration requests so one class-level constraint
 * (@PasswordNotContainingEmail) can compare the two fields. Records satisfy it automatically
 * through their accessors email() and password().
 */
public interface RegistrationCredentials {

    String email();

    String password();
}
