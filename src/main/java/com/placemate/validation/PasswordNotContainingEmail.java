package com.placemate.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Class-level constraint (it needs two fields, so it cannot sit on one field):
 * the password must not contain the name part of the email. The error is reported on "password".
 */
@Documented
@Constraint(validatedBy = PasswordNotContainingEmailValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface PasswordNotContainingEmail {

    String message() default PasswordPolicy.MSG_CONTAINS_EMAIL;

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
