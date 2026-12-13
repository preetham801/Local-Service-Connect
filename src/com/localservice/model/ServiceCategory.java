package com.localservice.model;

import java.util.UUID;

/** A category that providers can use to group their service listings. */
public class ServiceCategory implements Activatable {
    private final String id;
    private String name;
    private String description;
    private boolean active;

    public ServiceCategory(String name, String description) {
        this(UUID.randomUUID().toString(), name, description, true);
    }

    public ServiceCategory(String id, String name, String description, boolean active) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.active = active;
    }

    public String getId() { return id; }
    public synchronized String getName() { return name; }
    public synchronized String getDescription() { return description; }
    @Override
    public synchronized boolean isActive() { return active; }

    public synchronized void update(String name, String description) {
        this.name = name;
        this.description = description;
    }

    @Override
    public synchronized void deactivate() { active = false; }
}
