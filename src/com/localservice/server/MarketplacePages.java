package com.localservice.server;

import com.localservice.model.BookingStatus;
import com.localservice.model.Customer;
import com.localservice.model.ServiceCategory;
import com.localservice.model.ServiceListing;
import com.localservice.model.ServiceProvider;
import com.localservice.model.ServiceRequest;
import com.localservice.model.User;
import com.localservice.service.CatalogService;
import com.localservice.store.InMemoryStore;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Server-rendered pages for service discovery, requests, and admin management. */
final class MarketplacePages {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");
    private MarketplacePages() { }

    static String customerServices(List<ServiceCategory> categories, List<ServiceListing> listings,
                                  InMemoryStore store, String selectedCategory, String csrf) {
        StringBuilder html = start("Browse services");
        html.append(header("Customer", csrf));
        html.append("<main class=\"market-main\"><div class=\"market-wrap\"><p class=\"eyebrow\">FIND LOCAL HELP</p><h1>Explore <span>services</span></h1>")
                .append("<p class=\"market-intro\">Choose a category and find a professional nearby.</p>")
                .append("<nav class=\"category-pills\"><a class=\"category-pill\" href=\"/customer/services\">All services</a>");
        List<ServiceCategory> sortedCategories = sortedCategories(categories);
        for (ServiceCategory category : sortedCategories) {
            html.append("<a class=\"category-pill").append(category.getId().equals(selectedCategory) ? " selected" : "")
                    .append("\" href=\"/customer/services?categoryId=").append(escape(category.getId())).append("\">")
                    .append(escape(category.getName())).append("</a>");
        }
        html.append("</nav><div class=\"market-grid\">");
        if (listings.isEmpty()) html.append(emptyState("No services found", "Try another category, or check back later."));
        for (ServiceListing listing : sortedListings(listings)) {
            User provider = store.findUserById(listing.getProviderId());
            ServiceCategory category = store.findCategory(listing.getCategoryId());
            if (provider == null || category == null) continue;
            html.append("<article class=\"listing-card\"><span class=\"category-label\">").append(escape(category.getName()))
                    .append("</span><h2>").append(escape(listing.getTitle())).append("</h2><p class=\"listing-description\">")
                    .append(escape(listing.getDescription())).append("</p><div class=\"listing-provider\"><span class=\"provider-avatar\">")
                    .append(escape(initials(provider.getFullName()))).append("</span><span><small>PROVIDED BY</small><strong>")
                    .append(escape(provider.getFullName())).append("</strong></span></div><div class=\"listing-footer\"><strong class=\"charge\">")
                    .append(escape(listing.getCharge().toPlainString())).append("</strong><a class=\"text-link\" href=\"/customer/providers/")
                    .append(escape(provider.getId())).append("\">View provider &amp; request <span>↗</span></a></div></article>");
        }
        html.append("</div></div></main>");
        return finish(html.toString());
    }

    static String customerProviders(List<ServiceProvider> providers, CatalogService catalog, String csrf) {
        StringBuilder html = start("Local providers");
        html.append(header("Customer", csrf)).append("<main class=\"market-main\"><div class=\"market-wrap\"><p class=\"eyebrow\">SKILLED PEOPLE, CLOSE BY</p><h1>Meet local <span>providers</span></h1>")
                .append("<p class=\"market-intro\">Browse providers with active services in the marketplace.</p><div class=\"market-grid provider-grid\">");
        if (providers.isEmpty()) html.append(emptyState("No providers available", "Active provider listings will appear here."));
        for (ServiceProvider provider : providers) {
            List<ServiceListing> listings = catalog.getProviderListings(provider.getId());
            html.append("<article class=\"listing-card provider-card\"><span class=\"provider-avatar large-avatar\">")
                    .append(escape(initials(provider.getFullName()))).append("</span><h2>").append(escape(provider.getFullName()))
                    .append("</h2><p class=\"listing-description\">").append(listings.size()).append(listings.size() == 1 ? " active service" : " active services")
                    .append(" available</p><div class=\"provider-service-tags\">");
            for (ServiceListing listing : listings) html.append("<span>").append(escape(listing.getTitle())).append("</span>");
            html.append("</div><a class=\"button\" href=\"/customer/providers/").append(escape(provider.getId())).append("\">View profile <span>↗</span></a></article>");
        }
        html.append("</div></div></main>");
        return finish(html.toString());
    }

    static String providerProfile(ServiceProvider provider, List<ServiceListing> listings,
                                  InMemoryStore store, String csrf) {
        StringBuilder html = start("Provider profile");
        html.append(header("Customer", csrf)).append("<main class=\"market-main\"><div class=\"market-wrap\"><a class=\"back-link\" href=\"/customer/providers\">← All providers</a>")
                .append("<section class=\"provider-profile\"><span class=\"provider-avatar large-avatar\">").append(escape(initials(provider.getFullName())))
                .append("</span><div><p class=\"eyebrow\">LOCAL SERVICE PROVIDER</p><h1>").append(escape(provider.getFullName()))
                .append("</h1><p class=\"profile-contact\">Phone: ").append(escape(provider.getPhoneNumber())).append("</p></div></section>")
                .append("<p class=\"eyebrow\">AVAILABLE SERVICES</p><div class=\"market-grid\">");
        if (listings.isEmpty()) html.append(emptyState("No active services", "This provider has no available listings right now."));
        for (ServiceListing listing : sortedListings(listings)) {
            ServiceCategory category = store.findCategory(listing.getCategoryId());
            if (category == null) continue;
            html.append("<article class=\"listing-card request-card\"><span class=\"category-label\">").append(escape(category.getName()))
                    .append("</span><h2>").append(escape(listing.getTitle())).append("</h2><p class=\"listing-description\">")
                    .append(escape(listing.getDescription())).append("</p><p class=\"charge profile-charge\">Quoted charge: ")
                    .append(escape(listing.getCharge().toPlainString())).append("</p><form method=\"post\" action=\"/customer/requests\">")
                    .append(hidden("_csrf", csrf)).append(hidden("listingId", listing.getId()))
                    .append(field("Service details", "serviceDetails", "textarea", "", "required maxlength=\"1000\" minlength=\"10\" placeholder=\"Tell the provider what needs attention\""))
                    .append(field("Service address", "serviceAddress", "textarea", "", "required maxlength=\"250\" minlength=\"5\" placeholder=\"Where should the provider visit?\""))
                    .append("<button class=\"button\" type=\"submit\">Request this service <span>→</span></button></form></article>");
        }
        html.append("</div></div></main>");
        return finish(html.toString());
    }

    static String customerRequests(List<ServiceRequest> requests, InMemoryStore store, String csrf) {
        StringBuilder html = start("My service requests");
        html.append(header("Customer", csrf)).append("<main class=\"market-main\"><div class=\"market-wrap\"><p class=\"eyebrow\">YOUR SERVICE ACTIVITY</p><h1>My <span>requests</span></h1>")
                .append("<p class=\"market-intro\">Track each request and its latest status.</p><div class=\"table-wrap\"><table><thead><tr><th>Service</th><th>Provider</th><th>Requested</th><th>Quoted</th><th>Status</th></tr></thead><tbody>");
        if (requests.isEmpty()) html.append("<tr><td colspan=\"5\" class=\"empty-cell\">No requests yet. <a href=\"/customer/services\">Browse services</a></td></tr>");
        for (ServiceRequest request : sortedRequests(requests)) {
            User provider = store.findUserById(request.getProviderId());
            html.append("<tr><td><strong>").append(escape(request.getServiceTitle())).append("</strong><small class=\"table-subtitle\">")
                    .append(escape(request.getServiceAddress())).append("</small></td><td>").append(escape(provider == null ? "Unavailable" : provider.getFullName()))
                    .append("</td><td>").append(request.getCreatedAt().format(DATE_FORMAT)).append("</td><td>")
                    .append(escape(request.getQuotedCharge().toPlainString())).append("</td><td>").append(statusPill(request.getStatus())).append("</td></tr>");
        }
        html.append("</tbody></table></div></div></main>");
        return finish(html.toString());
    }

    static String providerServices(User provider, List<ServiceListing> listings, List<ServiceCategory> categories,
                                   InMemoryStore store, String csrf) {
        StringBuilder html = start("Manage my services");
        html.append(header("Service Provider", csrf)).append("<main class=\"market-main\"><div class=\"market-wrap\"><p class=\"eyebrow\">YOUR PROFESSIONAL SPACE</p><h1>My <span>services</span></h1>")
                .append("<p class=\"market-intro\">Create and maintain the services customers can request.</p><section class=\"management-panel\"><h2>Add a service listing</h2>")
                .append("<form class=\"listing-form\" method=\"post\" action=\"/provider/services\">").append(hidden("_csrf", csrf))
                .append(categorySelect("categoryId", "Category", categories, null))
                .append(field("Service title", "title", "text", "", "required maxlength=\"80\" minlength=\"3\" placeholder=\"For example, Home electrical repair\""))
                .append(field("Description", "description", "textarea", "", "required maxlength=\"1000\" minlength=\"10\" placeholder=\"Describe what your service includes\""))
                .append(field("Service charge", "charge", "number", "", "required min=\"0.01\" max=\"1000000\" step=\"0.01\""))
                .append("<button class=\"button\" type=\"submit\">Add listing <span>→</span></button></form></section>")
                .append("<div class=\"management-heading\"><div><p class=\"eyebrow\">YOUR LISTINGS</p><h2>Manage services</h2></div></div><div class=\"provider-listings\">");
        if (listings.isEmpty()) html.append(emptyState("No listings yet", "Add your first service using the form above."));
        for (ServiceListing listing : sortedListings(listings)) {
            html.append("<article class=\"management-card").append(listing.isActive() ? "" : " inactive-card").append("\"><div class=\"management-card-title\"><div><span class=\"category-label\">")
                    .append(categoryName(store, listing.getCategoryId())).append("</span><h3>").append(escape(listing.getTitle())).append("</h3></div><span class=\"status-pill\">")
                    .append(listing.isActive() ? "Active" : "Inactive").append("</span></div>");
            if (listing.isActive()) {
                html.append("<form method=\"post\" action=\"/provider/services/").append(escape(listing.getId())).append("/update\">")
                        .append(hidden("_csrf", csrf)).append(categorySelect("categoryId", "Category", categories, listing.getCategoryId()))
                        .append(field("Title", "title", "text", listing.getTitle(), "required maxlength=\"80\" minlength=\"3\""))
                        .append(field("Description", "description", "textarea", listing.getDescription(), "required maxlength=\"1000\" minlength=\"10\""))
                        .append(field("Charge", "charge", "number", listing.getCharge().toPlainString(), "required min=\"0.01\" max=\"1000000\" step=\"0.01\""))
                        .append("<button class=\"button button-small\" type=\"submit\">Save changes</button></form>")
                        .append("<form method=\"post\" action=\"/provider/services/").append(escape(listing.getId())).append("/deactivate\" class=\"inline-form\">")
                        .append(hidden("_csrf", csrf)).append("<button class=\"button button-outline button-small\" type=\"submit\">Deactivate</button></form>");
            } else {
                html.append("<p class=\"listing-description\">").append(escape(listing.getDescription())).append("</p><p class=\"charge\">")
                        .append(escape(listing.getCharge().toPlainString())).append("</p>");
            }
            html.append("</article>");
        }
        html.append("</div></div></main>");
        return finish(html.toString());
    }

    static String providerRequests(List<ServiceRequest> requests, InMemoryStore store, String csrf) {
        StringBuilder html = start("Customer requests");
        html.append(header("Service Provider", csrf)).append("<main class=\"market-main\"><div class=\"market-wrap\"><p class=\"eyebrow\">WORK FROM YOUR COMMUNITY</p><h1>Customer <span>requests</span></h1>")
                .append("<p class=\"market-intro\">Review requests for your listings and keep their status up to date.</p><div class=\"request-list\">");
        if (requests.isEmpty()) html.append(emptyState("No incoming requests", "New customer requests will appear here."));
        for (ServiceRequest request : sortedRequests(requests)) {
            User customer = store.findUserById(request.getCustomerId());
            html.append("<article class=\"management-card request-management-card\"><div class=\"management-card-title\"><div><span class=\"category-label\">")
                    .append(request.getCreatedAt().format(DATE_FORMAT)).append("</span><h2>").append(escape(request.getServiceTitle())).append("</h2></div>")
                    .append(statusPill(request.getStatus())).append("</div><div class=\"request-details\"><p><strong>Customer</strong> ")
                    .append(escape(customer == null ? "Unavailable" : customer.getFullName())).append(customer == null ? "" : " · " + escape(customer.getPhoneNumber()))
                    .append("</p><p><strong>Address</strong> ").append(escape(request.getServiceAddress())).append("</p><p><strong>Details</strong> ")
                    .append(escape(request.getServiceDetails())).append("</p><p><strong>Quoted charge</strong> ").append(escape(request.getQuotedCharge().toPlainString())).append("</p></div>");
            appendProviderActions(html, request, csrf);
            html.append("</article>");
        }
        html.append("</div></div></main>");
        return finish(html.toString());
    }

    static String adminUsers(List<User> users, String csrf) {
        StringBuilder html = adminStart("Registered users", "Review customer and provider accounts.", csrf);
        html.append("<div class=\"table-wrap\"><table><thead><tr><th>Name</th><th>Email</th><th>Phone</th><th>Role</th></tr></thead><tbody>");
        for (User user : sortedUsers(users)) {
            html.append("<tr><td><strong>").append(escape(user.getFullName())).append("</strong></td><td>").append(escape(user.getEmail()))
                    .append("</td><td>").append(escape(user.getPhoneNumber())).append("</td><td>").append(escape(user.getRole().name().replace('_', ' '))).append("</td></tr>");
        }
        html.append("</tbody></table></div>");
        return adminFinish(html);
    }

    static String adminProviders(List<ServiceProvider> providers, InMemoryStore store, String csrf) {
        StringBuilder html = adminStart("Service providers", "Provider accounts with their current service listings.", csrf);
        html.append("<div class=\"table-wrap\"><table><thead><tr><th>Provider</th><th>Email</th><th>Phone</th><th>Active listings</th></tr></thead><tbody>");
        for (ServiceProvider provider : providers) {
            int activeCount = 0;
            for (ServiceListing listing : store.getListingsForProvider(provider.getId())) if (listing.isActive()) activeCount++;
            html.append("<tr><td><strong>").append(escape(provider.getFullName())).append("</strong></td><td>").append(escape(provider.getEmail()))
                    .append("</td><td>").append(escape(provider.getPhoneNumber())).append("</td><td>").append(activeCount).append("</td></tr>");
        }
        html.append("</tbody></table></div>");
        return adminFinish(html);
    }

    static String adminRequests(List<ServiceRequest> requests, InMemoryStore store, String csrf) {
        StringBuilder html = adminStart("All service requests", "View requests across the marketplace.", csrf);
        html.append("<div class=\"table-wrap\"><table><thead><tr><th>Service</th><th>Customer</th><th>Provider</th><th>Address</th><th>Created</th><th>Charge</th><th>Status</th></tr></thead><tbody>");
        for (ServiceRequest request : sortedRequests(requests)) {
            User customer = store.findUserById(request.getCustomerId());
            User provider = store.findUserById(request.getProviderId());
            html.append("<tr><td><strong>").append(escape(request.getServiceTitle())).append("</strong></td><td>")
                    .append(escape(customer == null ? "Unavailable" : customer.getFullName())).append("</td><td>")
                    .append(escape(provider == null ? "Unavailable" : provider.getFullName())).append("</td><td>")
                    .append(escape(request.getServiceAddress())).append("</td><td>").append(request.getCreatedAt().format(DATE_FORMAT))
                    .append("</td><td>").append(escape(request.getQuotedCharge().toPlainString())).append("</td><td>").append(statusPill(request.getStatus())).append("</td></tr>");
        }
        html.append("</tbody></table></div>");
        return adminFinish(html);
    }

    static String adminCategories(List<ServiceCategory> categories, String csrf) {
        StringBuilder html = adminStart("Manage categories", "Add and update the categories customers use to discover services.", csrf);
        html.append("<section class=\"management-panel\"><h2>Add a category</h2><form method=\"post\" action=\"/admin/categories\">")
                .append(hidden("_csrf", csrf)).append(field("Category name", "name", "text", "", "required minlength=\"2\" maxlength=\"60\""))
                .append(field("Description", "description", "textarea", "", "required minlength=\"5\" maxlength=\"250\""))
                .append("<button class=\"button\" type=\"submit\">Add category</button></form></section><div class=\"management-heading\"><h2>Categories</h2></div><div class=\"provider-listings\">");
        for (ServiceCategory category : sortedCategories(categories)) {
            html.append("<article class=\"management-card").append(category.isActive() ? "" : " inactive-card").append("\"><div class=\"management-card-title\"><h3>")
                    .append(escape(category.getName())).append("</h3><span class=\"status-pill\">").append(category.isActive() ? "Active" : "Inactive").append("</span></div>");
            if (category.isActive()) {
                html.append("<form method=\"post\" action=\"/admin/categories/").append(escape(category.getId())).append("/update\">")
                        .append(hidden("_csrf", csrf)).append(field("Name", "name", "text", category.getName(), "required minlength=\"2\" maxlength=\"60\""))
                        .append(field("Description", "description", "textarea", category.getDescription(), "required minlength=\"5\" maxlength=\"250\""))
                        .append("<button class=\"button button-small\" type=\"submit\">Save category</button></form>")
                        .append("<form method=\"post\" action=\"/admin/categories/").append(escape(category.getId())).append("/deactivate\" class=\"inline-form\">")
                        .append(hidden("_csrf", csrf)).append("<button class=\"button button-outline button-small\" type=\"submit\">Deactivate</button></form>");
            } else html.append("<p class=\"listing-description\">").append(escape(category.getDescription())).append("</p>");
            html.append("</article>");
        }
        html.append("</div>");
        return adminFinish(html);
    }

    private static void appendProviderActions(StringBuilder html, ServiceRequest request, String csrf) {
        BookingStatus status = request.getStatus();
        if (status == BookingStatus.PENDING) {
            actionForm(html, request.getId(), "accept", "Accept", csrf);
            actionForm(html, request.getId(), "reject", "Reject", csrf);
        } else if (status == BookingStatus.ACCEPTED) {
            actionForm(html, request.getId(), "start", "Start work", csrf);
        } else if (status == BookingStatus.IN_PROGRESS) {
            actionForm(html, request.getId(), "complete", "Mark completed", csrf);
        }
    }

    private static void actionForm(StringBuilder html, String requestId, String action, String label, String csrf) {
        html.append("<form method=\"post\" action=\"/provider/requests/").append(escape(requestId)).append("/").append(action).append("\">")
                .append(hidden("_csrf", csrf)).append("<button class=\"button button-small").append("reject".equals(action) ? " button-danger" : "")
                .append("\" type=\"submit\">").append(label).append("</button></form>");
    }

    private static StringBuilder adminStart(String title, String description, String csrf) {
        return new StringBuilder(start(title)).append(header("Admin", csrf)).append("<main class=\"market-main\"><div class=\"market-wrap\"><p class=\"eyebrow\">MARKETPLACE ADMINISTRATION</p><h1>")
                .append(escape(title)).append("</h1><p class=\"market-intro\">").append(escape(description)).append("</p>");
    }

    private static String adminFinish(StringBuilder html) { html.append("</div></main>"); return finish(html.toString()); }

    private static StringBuilder start(String title) {
        return new StringBuilder("<!doctype html><html lang=\"en\"><head><meta charset=\"UTF-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><title>")
                .append(escape(title)).append(" | Local Service Connect</title><link rel=\"stylesheet\" href=\"/css/style.css\"></head><body>");
    }

    private static String header(String role, String csrf) {
        String base = "Customer".equals(role) ? "/customer" : ("Admin".equals(role) ? "/admin" : "/provider");
        String links;
        if ("Customer".equals(role)) links = "<a href=\"/customer/services\">Services</a><a href=\"/customer/providers\">Providers</a><a href=\"/customer/requests\">My requests</a>";
        else if ("Admin".equals(role)) links = "<a href=\"/admin/users\">Users</a><a href=\"/admin/providers\">Providers</a><a href=\"/admin/requests\">Requests</a><a href=\"/admin/categories\">Categories</a>";
        else links = "<a href=\"/provider/services\">My services</a><a href=\"/provider/requests\">Requests</a>";
        return "<header class=\"dash-header\"><a class=\"brand\" href=\"/\"><span class=\"brand-mark\">L</span><span>Local Service <strong>Connect</strong></span></a>"
                + "<nav class=\"market-nav\">" + links + "</nav><div class=\"dash-header-actions\"><span class=\"role-pill\">" + role
                + "</span><a class=\"logout-button\" href=\"" + base + "/dashboard\">Dashboard</a><form method=\"post\" action=\"/logout\">" + hidden("_csrf", csrf)
                + "<button class=\"logout-button\" type=\"submit\">Log out</button></form></div></header>";
    }

    private static String finish(String html) { return html + "</body></html>"; }

    private static String hidden(String name, String value) {
        return "<input type=\"hidden\" name=\"" + escape(name) + "\" value=\"" + escape(value) + "\">";
    }

    private static String field(String label, String name, String type, String value, String attributes) {
        if ("textarea".equals(type)) {
            return "<label class=\"form-field\"><span>" + escape(label) + "</span><textarea name=\"" + escape(name) + "\" " + attributes + ">" + escape(value) + "</textarea></label>";
        }
        return "<label class=\"form-field\"><span>" + escape(label) + "</span><input type=\"" + escape(type) + "\" name=\"" + escape(name)
                + "\" value=\"" + escape(value) + "\" " + attributes + "></label>";
    }

    private static String categorySelect(String name, String label, List<ServiceCategory> categories, String selectedId) {
        StringBuilder html = new StringBuilder("<label class=\"form-field\"><span>").append(escape(label)).append("</span><select name=\"").append(name).append("\" required>");
        for (ServiceCategory category : sortedCategories(categories)) {
            html.append("<option value=\"").append(escape(category.getId())).append("\"")
                    .append(category.getId().equals(selectedId) ? " selected" : "").append(">").append(escape(category.getName())).append("</option>");
        }
        return html.append("</select></label>").toString();
    }

    private static String statusPill(BookingStatus status) {
        return "<span class=\"status-pill status-" + status.name().toLowerCase() + "\">" + escape(status.name().replace('_', ' ')) + "</span>";
    }

    private static String categoryName(InMemoryStore store, String categoryId) {
        ServiceCategory category = store.findCategory(categoryId);
        return escape(category == null ? "Unavailable" : category.getName());
    }

    private static String initials(String name) {
        String[] words = name.trim().split("\\s+");
        if (words.length == 1) return words[0].substring(0, 1).toUpperCase();
        return (words[0].substring(0, 1) + words[words.length - 1].substring(0, 1)).toUpperCase();
    }

    private static String emptyState(String title, String description) {
        return "<div class=\"empty-state\"><h2>" + escape(title) + "</h2><p>" + escape(description) + "</p></div>";
    }

    private static List<ServiceCategory> sortedCategories(List<ServiceCategory> source) {
        List<ServiceCategory> items = new ArrayList<ServiceCategory>(source);
        Collections.sort(items, Comparator.comparing(ServiceCategory::getName, String.CASE_INSENSITIVE_ORDER));
        return items;
    }

    private static List<ServiceListing> sortedListings(List<ServiceListing> source) {
        List<ServiceListing> items = new ArrayList<ServiceListing>(source);
        Collections.sort(items, Comparator.comparing(ServiceListing::getTitle, String.CASE_INSENSITIVE_ORDER));
        return items;
    }

    private static List<ServiceRequest> sortedRequests(List<ServiceRequest> source) {
        List<ServiceRequest> items = new ArrayList<ServiceRequest>(source);
        Collections.sort(items, Comparator.comparing(ServiceRequest::getCreatedAt).reversed());
        return items;
    }

    private static List<User> sortedUsers(List<User> source) {
        List<User> items = new ArrayList<User>(source);
        Collections.sort(items, Comparator.comparing(User::getFullName, String.CASE_INSENSITIVE_ORDER));
        return items;
    }

    private static String escape(String value) { return HtmlPages.escape(value); }

}
