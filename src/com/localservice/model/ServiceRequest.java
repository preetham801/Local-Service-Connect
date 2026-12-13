package com.localservice.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** A customer request with a snapshot of the service and quoted charge. */
public class ServiceRequest {
    private final String id;
    private final String customerId;
    private final String providerId;
    private final String listingId;
    private final String serviceTitle;
    private final BigDecimal quotedCharge;
    private final String serviceDetails;
    private final String serviceAddress;
    private final LocalDateTime createdAt;
    private BookingStatus status;

    public ServiceRequest(String customerId, String providerId, String listingId,
                          String serviceTitle, BigDecimal quotedCharge,
                          String serviceDetails, String serviceAddress) {
        this.id = UUID.randomUUID().toString();
        this.customerId = customerId;
        this.providerId = providerId;
        this.listingId = listingId;
        this.serviceTitle = serviceTitle;
        this.quotedCharge = quotedCharge;
        this.serviceDetails = serviceDetails;
        this.serviceAddress = serviceAddress;
        this.createdAt = LocalDateTime.now();
        this.status = BookingStatus.PENDING;
    }

    public String getId() { return id; }
    public String getCustomerId() { return customerId; }
    public String getProviderId() { return providerId; }
    public String getListingId() { return listingId; }
    public String getServiceTitle() { return serviceTitle; }
    public BigDecimal getQuotedCharge() { return quotedCharge; }
    public String getServiceDetails() { return serviceDetails; }
    public String getServiceAddress() { return serviceAddress; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public synchronized BookingStatus getStatus() { return status; }

    /** Applies only the supported transitions while holding the request lock. */
    public synchronized boolean transitionTo(BookingStatus nextStatus) {
        if (status == BookingStatus.PENDING
                && (nextStatus == BookingStatus.ACCEPTED || nextStatus == BookingStatus.REJECTED)) {
            status = nextStatus;
            return true;
        }
        if (status == BookingStatus.ACCEPTED && nextStatus == BookingStatus.IN_PROGRESS) {
            status = nextStatus;
            return true;
        }
        if (status == BookingStatus.IN_PROGRESS && nextStatus == BookingStatus.COMPLETED) {
            status = nextStatus;
            return true;
        }
        return false;
    }
}
