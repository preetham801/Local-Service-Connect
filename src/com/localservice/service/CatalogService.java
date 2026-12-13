package com.localservice.service;

import com.localservice.model.ServiceCategory;
import com.localservice.model.ServiceListing;
import com.localservice.model.ServiceProvider;
import com.localservice.model.User;
import com.localservice.store.InMemoryStore;

import java.util.ArrayList;
import java.util.List;

/** Read operations for public service discovery pages. */
public class CatalogService {
    private final InMemoryStore store;

    public CatalogService(InMemoryStore store) { this.store = store; }

    public List<ServiceCategory> getCategories() { return store.getActiveCategories(); }

    public List<ServiceListing> getListings(String categoryId) {
        if (categoryId != null && !categoryId.isEmpty()) {
            ServiceCategory category = store.findCategory(categoryId);
            if (category == null || !category.isActive()) return new ArrayList<ServiceListing>();
        }
        return store.getActiveListings(categoryId);
    }

    public List<ServiceProvider> getProviders() {
        List<ServiceProvider> available = new ArrayList<ServiceProvider>();
        for (ServiceListing listing : store.getActiveListings(null)) {
            User user = store.findUserById(listing.getProviderId());
            if (user instanceof ServiceProvider && !containsProvider(available, user.getId())) {
                available.add((ServiceProvider) user);
            }
        }
        return available;
    }

    public ServiceProvider getProvider(String providerId) {
        User user = store.findUserById(providerId);
        if (!(user instanceof ServiceProvider)) return null;
        for (ServiceListing listing : store.getActiveListings(null)) {
            if (providerId.equals(listing.getProviderId())) return (ServiceProvider) user;
        }
        return null;
    }

    public List<ServiceListing> getProviderListings(String providerId) {
        List<ServiceListing> activeListings = new ArrayList<ServiceListing>();
        for (ServiceListing listing : store.getActiveListings(null)) {
            if (providerId.equals(listing.getProviderId())) activeListings.add(listing);
        }
        return activeListings;
    }

    private boolean containsProvider(List<ServiceProvider> providers, String id) {
        for (ServiceProvider provider : providers) {
            if (provider.getId().equals(id)) return true;
        }
        return false;
    }
}
