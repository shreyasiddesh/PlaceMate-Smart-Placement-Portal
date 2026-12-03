package com.placemate.security;

import com.placemate.validation.PasswordPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * BCrypt that refuses to truncate.
 *
 * BCrypt only reads the first 72 BYTES of a password and silently ignores the rest, and Spring's own
 * BCryptPasswordEncoder.matches() does the same. So with a plain encoder, someone who knows the first 72
 * bytes of a user's password could log in with "those 72 bytes + anything". We verified this in a test.
 *
 * This wrapper closes the hole for every code path that uses the PasswordEncoder bean (login,
 * change-password, ...):
 *  - encode(): throws if the UTF-8 form is longer than 72 bytes (the password policy already rejects such
 *    passwords earlier, so reaching this is a programming error);
 *  - matches(): returns false for such input instead of comparing only a prefix.
 */
public class StrictBcryptPasswordEncoder implements PasswordEncoder {

    private final BCryptPasswordEncoder delegate = new BCryptPasswordEncoder();

    @Override
    public String encode(CharSequence rawPassword) {
        if (exceedsLimit(rawPassword)) {
            throw new IllegalArgumentException("Password is longer than " + PasswordPolicy.MAX_BYTES + " bytes in UTF-8");
        }
        return delegate.encode(rawPassword);
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (exceedsLimit(rawPassword)) {
            return false;
        }
        return delegate.matches(rawPassword, encodedPassword);
    }

    @Override
    public boolean upgradeEncoding(String encodedPassword) {
        return delegate.upgradeEncoding(encodedPassword);
    }

    private static boolean exceedsLimit(CharSequence rawPassword) {
        return rawPassword != null && PasswordPolicy.exceedsBcryptLimit(rawPassword.toString());
    }
}
