package com.localservice.store;

import com.localservice.model.Admin;
import com.localservice.model.Activatable;
import com.localservice.model.BookingStatus;
import com.localservice.model.Customer;
import com.localservice.model.LoginSession;
import com.localservice.model.Role;
import com.localservice.model.ServiceCategory;
import com.localservice.model.ServiceListing;
import com.localservice.model.ServiceProvider;
import com.localservice.model.ServiceRequest;
import com.localservice.model.User;
import com.localservice.security.PasswordHasher;

import java.util.Map;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/** Thread-safe temporary storage for accounts and login sessions. */
public class InMemoryStore {
    private final Map<String, User> usersByEmail = new ConcurrentHashMap<String, User>();
    private final Map<String, LoginSession> sessionsByToken = new ConcurrentHashMap<String, LoginSession>();
    private final Map<String, ServiceCategory> categoriesById = new ConcurrentHashMap<String, ServiceCategory>();
    private final Map<String, ServiceListing> listingsById = new ConcurrentHashMap<String, ServiceListing>();
    private final Map<String, ServiceRequest> requestsById = new ConcurrentHashMap<String, ServiceRequest>();

    public InMemoryStore() {
        String adminEmail = requiredEnvironmentVariable("ADMIN_EMAIL").trim().toLowerCase(Locale.ROOT);
        String configuredPassword = requiredEnvironmentVariable("ADMIN_PASSWORD");
        if (adminEmail.isEmpty()) {
            throw new IllegalStateException("Environment variable ADMIN_EMAIL must not be empty.");
        }
        if (configuredPassword.length() < 8) {
            throw new IllegalStateException("Environment variable ADMIN_PASSWORD must contain at least 8 characters.");
        }

        char[] adminPassword = configuredPassword.toCharArray();
        byte[][] credentials;
        try {
            credentials = PasswordHasher.hashPassword(adminPassword);
        } finally {
            Arrays.fill(adminPassword, '\0');
        }
        Admin admin = new Admin("Local Service Admin", adminEmail,
                credentials[0], credentials[1]);
        Arrays.fill(credentials[0], (byte) 0);
        Arrays.fill(credentials[1], (byte) 0);
        usersByEmail.put(admin.getEmail(), admin);

        seedCategory("Electrician", "Electrical repairs and installations");
        seedCategory("Plumbing", "Pipes, taps, drains and water systems");
        seedCategory("Carpentry", "Woodwork, furniture and fittings");
        seedCategory("Painting", "Interior and exterior painting");
        seedCategory("Appliance Repair", "Repair for common home appliances");
        seedCategory("Cleaning", "Home and workspace cleaning");
    }

    private String requiredEnvironmentVariable(String name) {
        String value = System.getenv(name);
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalStateException("Required environment variable " + name + " is not set.");
        }
        return value;
    }

    public synchronized boolean addUserIfEmailAvailable(User user) {
        if (usersByEmail.containsKey(user.getEmail())) {
            return false;
        }
        usersByEmail.put(user.getEmail(), user);
        return true;
    }

    public User findUserByEmail(String email) {
        return usersByEmail.get(email);
    }

    public User findUserById(String userId) {
        for (User user : usersByEmail.values()) {
            if (user.getId().equals(userId)) {
                return user;
            }
        }
        return null;
    }

    public List<User> getAllUsers() { return new ArrayList<User>(usersByEmail.values()); }

    public List<ServiceProvider> getAllProviders() {
        List<ServiceProvider> providers = new ArrayList<ServiceProvider>();
        for (User user : usersByEmail.values()) {
            if (user instanceof ServiceProvider) providers.add((ServiceProvider) user);
        }
        return providers;
    }

    public List<Customer> getAllCustomers() {
        List<Customer> customers = new ArrayList<Customer>();
        for (User user : usersByEmail.values()) {
            if (user instanceof Customer) customers.add((Customer) user);
        }
        return customers;
    }

    public ServiceCategory findCategory(String categoryId) { return categoryId == null ? null : categoriesById.get(categoryId); }

    public List<ServiceCategory> getAllCategories() {
        return new ArrayList<ServiceCategory>(categoriesById.values());
    }

    public List<ServiceCategory> getActiveCategories() {
        List<ServiceCategory> categories = new ArrayList<ServiceCategory>();
        for (ServiceCategory category : categoriesById.values()) {
            if (category.isActive()) categories.add(category);
        }
        return categories;
    }

    public synchronized boolean addCategory(String name, String description) {
        if (hasCategoryName(name, null)) return false;
        ServiceCategory category = new ServiceCategory(name, description);
        categoriesById.put(category.getId(), category);
        return true;
    }

    public synchronized boolean updateCategory(String categoryId, String name, String description) {
        ServiceCategory category = findCategory(categoryId);
        if (category == null || hasCategoryName(name, categoryId)) return false;
        category.update(name, description);
        return true;
    }

    public synchronized boolean deactivateCategory(String categoryId) {
        ServiceCategory category = findCategory(categoryId);
        return deactivateIfActive(category);
    }

    public ServiceListing findListing(String listingId) { return listingId == null ? null : listingsById.get(listingId); }

    public List<ServiceListing> getAllListings() {
        return new ArrayList<ServiceListing>(listingsById.values());
    }

    public List<ServiceListing> getListingsForProvider(String providerId) {
        List<ServiceListing> listings = new ArrayList<ServiceListing>();
        for (ServiceListing listing : listingsById.values()) {
            if (listing.getProviderId().equals(providerId)) listings.add(listing);
        }
        return listings;
    }

    public List<ServiceListing> getActiveListings(String categoryId) {
        List<ServiceListing> listings = new ArrayList<ServiceListing>();
        for (ServiceListing listing : listingsById.values()) {
            ServiceCategory category = categoriesById.get(listing.getCategoryId());
            User provider = findUserById(listing.getProviderId());
            boolean categoryMatches = categoryId == null || categoryId.isEmpty()
                    || categoryId.equals(listing.getCategoryId());
            if (listing.isActive() && category != null && category.isActive()
                    && provider instanceof ServiceProvider && categoryMatches) {
                listings.add(listing);
            }
        }
        return listings;
    }

    public synchronized boolean addListing(ServiceListing listing) {
        User provider = findUserById(listing.getProviderId());
        ServiceCategory category = findCategory(listing.getCategoryId());
        if (!(provider instanceof ServiceProvider) || category == null || !category.isActive()) return false;
        listingsById.put(listing.getId(), listing);
        return true;
    }

    public synchronized boolean updateListing(String providerId, String listingId, String categoryId,
                                              String title, String description, java.math.BigDecimal charge) {
        ServiceListing listing = findListing(listingId);
        ServiceCategory category = findCategory(categoryId);
        if (listing == null || !listing.getProviderId().equals(providerId)
                || !listing.isActive() || category == null || !category.isActive()) return false;
        listing.update(categoryId, title, description, charge);
        return true;
    }

    public synchronized boolean deactivateListing(String providerId, String listingId) {
        ServiceListing listing = findListing(listingId);
        if (listing == null || !listing.getProviderId().equals(providerId)) return false;
        return deactivateIfActive(listing);
    }

    public ServiceRequest findRequest(String requestId) { return requestId == null ? null : requestsById.get(requestId); }

    public List<ServiceRequest> getAllRequests() {
        return new ArrayList<ServiceRequest>(requestsById.values());
    }

    public List<ServiceRequest> getRequestsForCustomer(String customerId) {
        List<ServiceRequest> requests = new ArrayList<ServiceRequest>();
        for (ServiceRequest request : requestsById.values()) {
            if (request.getCustomerId().equals(customerId)) requests.add(request);
        }
        return requests;
    }

    public List<ServiceRequest> getRequestsForProvider(String providerId) {
        List<ServiceRequest> requests = new ArrayList<ServiceRequest>();
        for (ServiceRequest request : requestsById.values()) {
            if (request.getProviderId().equals(providerId)) requests.add(request);
        }
        return requests;
    }

    public synchronized ServiceRequest createRequest(String customerId, String listingId,
                                                      String serviceDetails, String serviceAddress) {
        User customer = findUserById(customerId);
        ServiceListing listing = findListing(listingId);
        if (!(customer instanceof Customer) || listing == null || !listing.isActive()) return null;
        ServiceCategory category = categoriesById.get(listing.getCategoryId());
        if (category == null || !category.isActive()) return null;
        User provider = findUserById(listing.getProviderId());
        if (!(provider instanceof ServiceProvider)) return null;

        ServiceRequest request = new ServiceRequest(customerId, provider.getId(), listing.getId(),
                listing.getTitle(), listing.getCharge(), serviceDetails, serviceAddress);
        requestsById.put(request.getId(), request);
        return request;
    }

    /** Checks provider ownership and changes status while holding the store lock. */
    public synchronized boolean transitionRequest(String providerId, String requestId, BookingStatus nextStatus) {
        ServiceRequest request = findRequest(requestId);
        if (request == null || !request.getProviderId().equals(providerId)) return false;
        return request.transitionTo(nextStatus);
    }

    public void saveSession(LoginSession session) {
        sessionsByToken.put(session.getToken(), session);
    }

    public LoginSession findSession(String token) {
        return sessionsByToken.get(token);
    }

    public void removeSession(String token) {
        sessionsByToken.remove(token);
    }

    public int getTotalUserCount() { return usersByEmail.size(); }

    public int getCountForRole(Role role) {
        int count = 0;
        for (User user : usersByEmail.values()) {
            if (user.getRole() == role) {
                count++;
            }
        }
        return count;
    }

    private void seedCategory(String name, String description) {
        ServiceCategory category = new ServiceCategory(name, description);
        categoriesById.put(category.getId(), category);
    }

    private boolean deactivateIfActive(Activatable item) {
        if (item == null || !item.isActive()) return false;
        item.deactivate();
        return true;
    }

    private boolean hasCategoryName(String name, String exceptId) {
        String normalized = name.toLowerCase(Locale.ROOT);
        for (ServiceCategory category : categoriesById.values()) {
            if (!category.getId().equals(exceptId) && category.getName().toLowerCase(Locale.ROOT).equals(normalized)) {
                return true;
            }
        }
        return false;
    }
}
