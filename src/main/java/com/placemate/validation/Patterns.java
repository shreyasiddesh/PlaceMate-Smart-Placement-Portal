package com.placemate.validation;

/** Regular expressions shared by request DTOs (annotation values must be compile-time constants). */
public final class Patterns {

    /** Person name: letters (any language) plus space . ' - ; must start with a letter. */
    public static final String PERSON_NAME = "^\\p{L}[\\p{L} .'-]*$";

    /** Phone: optional leading +, then 10 to 15 digits. */
    public static final String PHONE = "^\\+?[0-9]{10,15}$";

    /** Roll number: letters, digits, slash and hyphen. */
    public static final String ROLL_NO = "^[A-Za-z0-9/-]+$";

    /** Website: empty (optional field left blank in a form) or starts with http:// or https://. */
    public static final String WEBSITE = "^(https?://\\S+)?$";

    private Patterns() {
    }
}
