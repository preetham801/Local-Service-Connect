package com.localservice.service;

import com.localservice.model.BookingStatus;
import com.localservice.model.Role;
import com.localservice.model.ServiceRequest;
import com.localservice.model.User;
import com.localservice.store.InMemoryStore;

import java.util.List;

/** Creates service requests and enforces ownership and status changes. */
public class ServiceRequestService {
    private final InMemoryStore store;

    public ServiceRequestService(InMemoryStore store) { this.store = store; }

    public ServiceRequest create(String customerId, String listingId, String details, String address) {
        requireRole(customerId, Role.CUSTOMER);
        String cleanDetails = validateText(details, "Service details", 10, 1000);
        String cleanAddress = validateText(address, "Service address", 5, 250);
        ServiceRequest request = store.createRequest(customerId, listingId, cleanDetails, cleanAddress);
        if (request == null) {
            throw new IllegalArgumentException("This service listing or its category is no longer available.");
        }
        return request;
    }

    public List<ServiceRequest> getCustomerRequests(String customerId) {
        requireRole(customerId, Role.CUSTOMER);
        return store.getRequestsForCustomer(customerId);
    }

    public List<ServiceRequest> getProviderRequests(String providerId) {
        requireRole(providerId, Role.SERVICE_PROVIDER);
        return store.getRequestsForProvider(providerId);
    }

    public List<ServiceRequest> getAllRequests(String adminId) {
        requireRole(adminId, Role.ADMIN);
        return store.getAllRequests();
    }

    public void transition(String providerId, String requestId, BookingStatus nextStatus) {
        requireRole(providerId, Role.SERVICE_PROVIDER);
        ServiceRequest request = store.findRequest(requestId);
        if (request == null) throw new ListingService.NotFoundException("Service request not found.");
        if (!request.getProviderId().equals(providerId)) {
            throw new ListingService.AccessDeniedException("This request belongs to another provider.");
        }
        if (!store.transitionRequest(providerId, requestId, nextStatus)) {
            throw new IllegalStateException("This request cannot move to that status.");
        }
    }

    private void requireRole(String userId, Role role) {
        User user = store.findUserById(userId);
        if (user == null || user.getRole() != role) {
            throw new ListingService.AccessDeniedException("Your account is not allowed to perform this action.");
        }
    }

    private String validateText(String value, String label, int minimum, int maximum) {
        if (value == null || value.trim().length() < minimum || value.trim().length() > maximum) {
            throw new IllegalArgumentException(label + " must contain " + minimum + " to " + maximum + " characters.");
        }
        return value.trim();
    }
}
