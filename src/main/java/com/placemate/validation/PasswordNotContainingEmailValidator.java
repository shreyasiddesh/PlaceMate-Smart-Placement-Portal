package com.placemate.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/** Implements @PasswordNotContainingEmail and attaches the error to the "password" property. */
public class PasswordNotContainingEmailValidator
        implements ConstraintValidator<PasswordNotContainingEmail, RegistrationCredentials> {

    @Override
    public boolean isValid(RegistrationCredentials credentials, ConstraintValidatorContext context) {
        if (credentials == null || !PasswordPolicy.containsEmailLocalPart(credentials.password(), credentials.email())) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(PasswordPolicy.MSG_CONTAINS_EMAIL)
                .addPropertyNode("password")
                .addConstraintViolation();
        return false;
    }
}
