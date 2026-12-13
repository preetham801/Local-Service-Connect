package com.localservice.model;

/** A temporary in-memory login session with a fixed expiry time. */
public class LoginSession {
    private final String token;
    private final String csrfToken;
    private final String userId;
    private final long expiresAtMillis;

    public LoginSession(String token, String csrfToken, String userId, long lifetimeMillis) {
        this.token = token;
        this.csrfToken = csrfToken;
        this.userId = userId;
        this.expiresAtMillis = System.currentTimeMillis() + lifetimeMillis;
    }

    public String getToken() { return token; }
    public String getCsrfToken() { return csrfToken; }
    public String getUserId() { return userId; }
    public boolean isExpired() { return System.currentTimeMillis() >= expiresAtMillis; }
}
