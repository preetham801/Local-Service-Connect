package com.localservice.model;

public class Customer extends User {
    public Customer(String fullName, String email, String phoneNumber,
                    byte[] passwordSalt, byte[] passwordHash) {
        super(fullName, email, phoneNumber, Role.CUSTOMER, passwordSalt, passwordHash);
    }

    @Override
    public String getDashboardTitle() {
        return "Your local services";
    }

    @Override
    public String getDashboardDescription() {
        return "Discover trusted professionals and keep track of your service requests.";
    }
}
