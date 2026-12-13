package com.localservice.model;

public class Admin extends User {
    public Admin(String fullName, String email, byte[] passwordSalt, byte[] passwordHash) {
        super(fullName, email, "", Role.ADMIN, passwordSalt, passwordHash);
    }

    @Override
    public String getDashboardTitle() {
        return "Administration overview";
    }

    @Override
    public String getDashboardDescription() {
        return "Oversee users, service providers, requests, and marketplace categories.";
    }
}
