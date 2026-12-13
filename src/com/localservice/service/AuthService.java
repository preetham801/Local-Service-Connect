package com.localservice.service;

import com.localservice.model.Customer;
import com.localservice.model.LoginSession;
import com.localservice.model.Role;
import com.localservice.model.ServiceProvider;
import com.localservice.model.User;
import com.localservice.security.PasswordHasher;
import com.localservice.store.InMemoryStore;

import java.security.SecureRandom;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;
import java.util.Locale;
import java.util.regex.Pattern;

/** Registration, login, logout, and session lookup rules. */
public class AuthService {
    private static final long SESSION_LIFETIME_MILLIS = 8L * 60L * 60L * 1000L;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^[+0-9() .-]{7,20}$");
    private static final SecureRandom RANDOM = new SecureRandom();
    private final InMemoryStore store;

    public AuthService(InMemoryStore store) {
        this.store = store;
    }

    public User register(String fullName, String email, String phoneNumber,
                         String password, String confirmPassword, Role role) {
        requireText(fullName, "Full name");
        requireText(email, "Email");
        requireText(phoneNumber, "Phone number");
        requireText(password, "Password");
        requireText(confirmPassword, "Confirm password");
        if (role != Role.CUSTOMER && role != Role.SERVICE_PROVIDER) {
            throw new IllegalArgumentException("Choose Customer or Service Provider.");
        }

        String cleanName = fullName.trim();
        String cleanEmail = normalizeEmail(email);
        String cleanPhone = phoneNumber.trim();
        if (cleanName.length() > 80) throw new IllegalArgumentException("Full name must be 80 characters or fewer.");
        if (!EMAIL_PATTERN.matcher(cleanEmail).matches() || cleanEmail.length() > 254) {
            throw new IllegalArgumentException("Enter a valid email address.");
        }
        if (!PHONE_PATTERN.matcher(cleanPhone).matches()) {
            throw new IllegalArgumentException("Enter a valid phone number (7 to 20 characters).");
        }
        if (password.length() < 8 || password.length() > 128) {
            throw new IllegalArgumentException("Password must be between 8 and 128 characters.");
        }
        if (!password.equals(confirmPassword)) {
            throw new IllegalArgumentException("Password and confirmation do not match.");
        }

        char[] passwordCharacters = password.toCharArray();
        byte[][] credentials;
        try {
            credentials = PasswordHasher.hashPassword(passwordCharacters);
        } finally {
            Arrays.fill(passwordCharacters, '\0');
        }
        User user;
        if (role == Role.CUSTOMER) {
            user = new Customer(cleanName, cleanEmail, cleanPhone, credentials[0], credentials[1]);
        } else {
            user = new ServiceProvider(cleanName, cleanEmail, cleanPhone, credentials[0], credentials[1]);
        }
        if (!store.addUserIfEmailAvailable(user)) {
            throw new DuplicateEmailException("An account with this email already exists.");
        }
        return user;
    }

    public User login(String email, String password) {
        requireText(email, "Email");
        requireText(password, "Password");
        String cleanEmail = normalizeEmail(email);
        User user = store.findUserByEmail(cleanEmail);
        if (user == null) {
            throw new IllegalArgumentException("Email or password is incorrect.");
        }
        char[] passwordCharacters = password.toCharArray();
        boolean matches;
        try {
            matches = PasswordHasher.verifyPassword(passwordCharacters, user.getPasswordSalt(), user.getPasswordHash());
        } finally {
            Arrays.fill(passwordCharacters, '\0');
        }
        if (!matches) throw new IllegalArgumentException("Email or password is incorrect.");
        return user;
    }

    public LoginSession createSession(User user) {
        return createSessionForUser(user.getId());
    }

    /** Creates a short-lived anonymous session so login and registration forms also have CSRF protection. */
    public LoginSession createAnonymousSession() {
        return createSessionForUser(null);
    }

    public LoginSession getSession(String token) {
        if (token == null || token.length() > 100) return null;
        LoginSession session = store.findSession(token);
        if (session != null && session.isExpired()) {
            store.removeSession(token);
            return null;
        }
        return session;
    }

    public boolean isCsrfTokenValid(String sessionToken, String submittedToken) {
        LoginSession session = getSession(sessionToken);
        if (session == null || submittedToken == null) return false;
        return MessageDigest.isEqual(session.getCsrfToken().getBytes(java.nio.charset.StandardCharsets.UTF_8),
                submittedToken.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    public User findUserForSession(String token) {
        LoginSession session = getSession(token);
        if (session == null || session.getUserId() == null) return null;
        return store.findUserById(session.getUserId());
    }

    public void logout(String token) {
        if (token != null) store.removeSession(token);
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static void requireText(String value, String label) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(label + " is required.");
        }
    }

    private LoginSession createSessionForUser(String userId) {
        String token;
        LoginSession session;
        do {
            token = newRandomToken();
            session = new LoginSession(token, newRandomToken(), userId, SESSION_LIFETIME_MILLIS);
        } while (store.findSession(token) != null);
        store.saveSession(session);
        return session;
    }

    private String newRandomToken() {
        byte[] randomBytes = new byte[32];
        RANDOM.nextBytes(randomBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    public static class DuplicateEmailException extends IllegalArgumentException {
        public DuplicateEmailException(String message) { super(message); }
    }
}
