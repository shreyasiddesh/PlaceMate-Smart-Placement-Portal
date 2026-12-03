package com.placemate.security;

/** The fixed, client-safe messages used for every authentication/authorization failure. */
public final class SecurityMessages {

    public static final String AUTHENTICATION_REQUIRED = "Authentication is required";
    public static final String TOKEN_EXPIRED = "Token has expired. Please log in again";
    public static final String TOKEN_INVALID = "Invalid authentication token";
    public static final String ACCOUNT_DISABLED = "Account is disabled";
    public static final String ACCOUNT_NOT_ACTIVE = "Account is disabled or locked";
    public static final String INVALID_CREDENTIALS = "Invalid email or password";
    public static final String FORBIDDEN = "You do not have permission to access this resource";

    private SecurityMessages() {
    }
}
