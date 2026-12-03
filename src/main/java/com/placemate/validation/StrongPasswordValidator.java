package com.placemate.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.List;

/** Implements @StrongPassword by delegating to PasswordPolicy and reporting EVERY broken rule. */
public class StrongPasswordValidator implements ConstraintValidator<StrongPassword, String> {

    @Override
    public boolean isValid(String password, ConstraintValidatorContext context) {
        if (password == null) {
            return true; // "required" is the job of @NotBlank
        }
        List<String> problems = PasswordPolicy.violations(password);
        if (problems.isEmpty()) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        problems.forEach(problem -> context.buildConstraintViolationWithTemplate(problem).addConstraintViolation());
        return false;
    }
}
