package com.localservice.model;

import java.math.BigDecimal;
import java.util.UUID;

/** A provider's priced offer in one service category. */
public class ServiceListing implements Activatable {
    private final String id;
    private final String providerId;
    private String categoryId;
    private String title;
    private String description;
    private BigDecimal charge;
    private boolean active;

    public ServiceListing(String providerId, String categoryId, String title,
                          String description, BigDecimal charge) {
        this.id = UUID.randomUUID().toString();
        this.providerId = providerId;
        this.categoryId = categoryId;
        this.title = title;
        this.description = description;
        this.charge = charge;
        this.active = true;
    }

    public String getId() { return id; }
    public String getProviderId() { return providerId; }
    public synchronized String getCategoryId() { return categoryId; }
    public synchronized String getTitle() { return title; }
    public synchronized String getDescription() { return description; }
    public synchronized BigDecimal getCharge() { return charge; }
    @Override
    public synchronized boolean isActive() { return active; }

    public synchronized void update(String categoryId, String title, String description, BigDecimal charge) {
        this.categoryId = categoryId;
        this.title = title;
        this.description = description;
        this.charge = charge;
    }

    @Override
    public synchronized void deactivate() { active = false; }
}
