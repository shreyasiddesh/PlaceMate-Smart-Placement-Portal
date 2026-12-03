package com.placemate.validation;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The single place that defines what a valid PlaceMate password is. Used by the Bean Validation
 * constraint (@StrongPassword) for requests, and directly by services that must not trust the
 * web layer alone (e.g. change-password in Phase 2D).
 *
 * Rules: 8-64 characters, at least one uppercase letter, lowercase letter, digit and special
 * character, no whitespace, at most 72 bytes when encoded as UTF-8, and it must not contain the
 * name part of the user's email (see containsEmailLocalPart).
 *
 * Why 72 bytes? BCrypt only reads the first 72 BYTES of a password. A longer password would be
 * silently truncated (two different long passwords could be treated as the same). Characters can
 * take several bytes in UTF-8 ("e" = 1, "é" = 2, an emoji = 4), so counting characters is not
 * enough, and 64 characters can exceed 72 bytes.
 *
 * Messages never contain the password itself.
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 64;
    public static final int MAX_BYTES = 72;
    /** Email names shorter than this are ignored by the "contains email" rule (a 1-letter name would match almost everything). */
    public static final int MIN_EMAIL_LOCAL_PART_LENGTH = 3;

    public static final String MSG_REQUIRED = "Password is required";
    public static final String MSG_TOO_SHORT = "Password must be at least " + MIN_LENGTH + " characters long";
    public static final String MSG_TOO_LONG = "Password must be at most " + MAX_LENGTH + " characters long";
    public static final String MSG_WHITESPACE = "Password must not contain spaces or other whitespace";
    public static final String MSG_UPPERCASE = "Password must contain at least one uppercase letter";
    public static final String MSG_LOWERCASE = "Password must contain at least one lowercase letter";
    public static final String MSG_DIGIT = "Password must contain at least one digit";
    public static final String MSG_SPECIAL = "Password must contain at least one special character (not a letter or digit)";
    public static final String MSG_TOO_MANY_BYTES = "Password is too long once encoded as UTF-8 (maximum "
            + MAX_BYTES + " bytes); use fewer non-ASCII characters";
    public static final String MSG_CONTAINS_EMAIL = "Password must not contain the name part of your email address";

    private PasswordPolicy() {
    }

    /** Returns every rule the password breaks (empty list = valid). A null password breaks "required". */
    public static List<String> violations(String password) {
        List<String> problems = new ArrayList<>();
        if (password == null) {
            problems.add(MSG_REQUIRED);
            return problems;
        }

        // Count Unicode code points so an emoji counts as one character, not two Java chars.
        int length = password.codePointCount(0, password.length());
        if (length < MIN_LENGTH) {
            problems.add(MSG_TOO_SHORT);
        }
        if (length > MAX_LENGTH) {
            problems.add(MSG_TOO_LONG);
        }

        boolean upper = false;
        boolean lower = false;
        boolean digit = false;
        boolean special = false;
        boolean whitespace = false;
        for (int i = 0; i < password.length(); ) {
            int cp = password.codePointAt(i);
            i += Character.charCount(cp);
            if (Character.isWhitespace(cp) || Character.isSpaceChar(cp)) {
                whitespace = true; // covers space, tab, newline and non-breaking space
            } else if (Character.isUpperCase(cp)) {
                upper = true;
            } else if (Character.isLowerCase(cp)) {
                lower = true;
            } else if (Character.isDigit(cp)) {
                digit = true;
            } else if (!Character.isLetterOrDigit(cp)) {
                special = true;
            }
        }
        if (whitespace) {
            problems.add(MSG_WHITESPACE);
        }
        if (!upper) {
            problems.add(MSG_UPPERCASE);
        }
        if (!lower) {
            problems.add(MSG_LOWERCASE);
        }
        if (!digit) {
            problems.add(MSG_DIGIT);
        }
        if (!special) {
            problems.add(MSG_SPECIAL);
        }
        if (exceedsBcryptLimit(password)) {
            problems.add(MSG_TOO_MANY_BYTES);
        }
        return problems;
    }

    /** Every broken rule including "contains the email name", for callers that know the user's email. */
    public static List<String> violations(String password, String email) {
        List<String> problems = violations(password);
        if (containsEmailLocalPart(password, email)) {
            problems.add(MSG_CONTAINS_EMAIL);
        }
        return problems;
    }

    public static boolean isStrong(String password) {
        return violations(password).isEmpty();
    }

    /** True if the UTF-8 form of the password is longer than BCrypt's 72-byte limit. */
    public static boolean exceedsBcryptLimit(String password) {
        return password != null && password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES;
    }

    /**
     * True if the password contains the part of the email before the "@" (case-insensitive).
     * Example: email "john.doe@x.com" forbids passwords containing "john.doe", "JOHN.DOE" ...
     * Email names shorter than 3 characters are ignored.
     */
    public static boolean containsEmailLocalPart(String password, String email) {
        if (password == null || email == null) {
            return false;
        }
        int at = email.lastIndexOf('@');
        String localPart = (at > 0 ? email.substring(0, at) : email).trim().toLowerCase(Locale.ROOT);
        if (localPart.length() < MIN_EMAIL_LOCAL_PART_LENGTH) {
            return false;
        }
        return password.toLowerCase(Locale.ROOT).contains(localPart);
    }
}
