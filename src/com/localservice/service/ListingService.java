package com.localservice.service;

import com.localservice.model.Role;
import com.localservice.model.ServiceCategory;
import com.localservice.model.ServiceListing;
import com.localservice.model.User;
import com.localservice.store.InMemoryStore;

import java.math.BigDecimal;
import java.util.List;
import java.util.regex.Pattern;

/** Provider-owned service listing operations and field validation. */
public class ListingService {
    private static final Pattern CHARGE_FORMAT = Pattern.compile("^[0-9]{1,7}(\\.[0-9]{1,2})?$");
    private final InMemoryStore store;

    public ListingService(InMemoryStore store) { this.store = store; }

    public List<ServiceListing> getProviderListings(String providerId) {
        requireProvider(providerId);
        return store.getListingsForProvider(providerId);
    }

    public ServiceListing create(String providerId, String categoryId, String title,
                                 String description, String chargeText) {
        requireProvider(providerId);
        String cleanTitle = validateTitle(title);
        String cleanDescription = validateDescription(description);
        BigDecimal charge = parseCharge(chargeText);
        ServiceCategory category = store.findCategory(categoryId);
        if (category == null || !category.isActive()) {
            throw new IllegalArgumentException("Choose an active service category.");
        }
        ServiceListing listing = new ServiceListing(providerId, categoryId, cleanTitle, cleanDescription, charge);
        if (!store.addListing(listing)) throw new IllegalArgumentException("The listing could not be saved.");
        return listing;
    }

    public void update(String providerId, String listingId, String categoryId, String title,
                        String description, String chargeText) {
        requireProvider(providerId);
        String cleanTitle = validateTitle(title);
        String cleanDescription = validateDescription(description);
        BigDecimal charge = parseCharge(chargeText);
        ServiceCategory category = store.findCategory(categoryId);
        if (category == null || !category.isActive()) {
            throw new IllegalArgumentException("Choose an active service category.");
        }
        ServiceListing listing = store.findListing(listingId);
        if (listing == null) throw new NotFoundException("Service listing not found.");
        if (!listing.getProviderId().equals(providerId)) throw new AccessDeniedException("You cannot edit another provider's listing.");
        if (!store.updateListing(providerId, listingId, categoryId, cleanTitle, cleanDescription, charge)) {
            throw new IllegalStateException("This listing is inactive and cannot be updated.");
        }
    }

    public void deactivate(String providerId, String listingId) {
        requireProvider(providerId);
        ServiceListing listing = store.findListing(listingId);
        if (listing == null) throw new NotFoundException("Service listing not found.");
        if (!listing.getProviderId().equals(providerId)) throw new AccessDeniedException("You cannot deactivate another provider's listing.");
        if (!store.deactivateListing(providerId, listingId)) throw new IllegalStateException("This listing is already inactive.");
    }

    private void requireProvider(String providerId) {
        User user = store.findUserById(providerId);
        if (user == null || user.getRole() != Role.SERVICE_PROVIDER) {
            throw new AccessDeniedException("A service provider account is required.");
        }
    }

    private String validateTitle(String title) {
        if (title == null || title.trim().length() < 3 || title.trim().length() > 80) {
            throw new IllegalArgumentException("Title must contain 3 to 80 characters.");
        }
        return title.trim();
    }

    private String validateDescription(String description) {
        if (description == null || description.trim().length() < 10 || description.trim().length() > 1000) {
            throw new IllegalArgumentException("Description must contain 10 to 1000 characters.");
        }
        return description.trim();
    }

    private BigDecimal parseCharge(String chargeText) {
        if (chargeText == null || !CHARGE_FORMAT.matcher(chargeText.trim()).matches()) {
            throw new IllegalArgumentException("Enter a charge using up to 2 decimal places.");
        }
        BigDecimal charge = new BigDecimal(chargeText.trim());
        if (charge.compareTo(BigDecimal.ZERO) <= 0 || charge.compareTo(new BigDecimal("1000000")) > 0) {
            throw new IllegalArgumentException("Charge must be greater than 0 and no more than 1,000,000.");
        }
        return charge;
    }

    public static class NotFoundException extends RuntimeException {
        public NotFoundException(String message) { super(message); }
    }

    public static class AccessDeniedException extends RuntimeException {
        public AccessDeniedException(String message) { super(message); }
    }
}
