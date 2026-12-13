package com.localservice.model;

import java.util.UUID;

/** Shared, private account data for every type of user. */
public abstract class User {
    private final String id;
    private final String fullName;
    private final String email;
    private final String phoneNumber;
    private final Role role;
    private final byte[] passwordSalt;
    private final byte[] passwordHash;

    protected User(String fullName, String email, String phoneNumber, Role role,
                   byte[] passwordSalt, byte[] passwordHash) {
        this.id = UUID.randomUUID().toString();
        this.fullName = fullName;
        this.email = email;
        this.phoneNumber = phoneNumber;
        this.role = role;
        this.passwordSalt = passwordSalt.clone();
        this.passwordHash = passwordHash.clone();
    }

    public String getId() { return id; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getPhoneNumber() { return phoneNumber; }
    public Role getRole() { return role; }

    public abstract String getDashboardTitle();

    public abstract String getDashboardDescription();

    /** Copies prevent callers from changing stored credential bytes. */
    public byte[] getPasswordSalt() { return passwordSalt.clone(); }
    public byte[] getPasswordHash() { return passwordHash.clone(); }
}
