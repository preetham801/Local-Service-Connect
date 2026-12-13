package com.localservice.model;

/** Describes an item that can be active or deactivated. */
public interface Activatable {
    boolean isActive();

    void deactivate();
}
