package com.placemate.dto.response;

/** Body returned by a successful login: the JWT plus who it belongs to. */
public record AuthResponse(String token, String tokenType, long expiresInSeconds, UserResponse user) {

    public static AuthResponse bearer(String token, long expiresInSeconds, UserResponse user) {
        return new AuthResponse(token, "Bearer", expiresInSeconds, user);
    }

    /** The generated toString() would print the token into logs, so we mask it. */
    @Override
    public String toString() {
        return "AuthResponse[token=****, tokenType=" + tokenType + ", expiresInSeconds=" + expiresInSeconds
                + ", user=" + user + "]";
    }
}
