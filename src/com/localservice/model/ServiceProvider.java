package com.localservice.model;

public class ServiceProvider extends User {
    public ServiceProvider(String fullName, String email, String phoneNumber,
                           byte[] passwordSalt, byte[] passwordHash) {
        super(fullName, email, phoneNumber, Role.SERVICE_PROVIDER, passwordSalt, passwordHash);
    }

    @Override
    public String getDashboardTitle() {
        return "Your professional workspace";
    }

    @Override
    public String getDashboardDescription() {
        return "Manage your profile, services, and requests from local customers.";
    }
}
