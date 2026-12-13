package com.localservice.server;

import com.localservice.model.LoginSession;
import com.localservice.model.BookingStatus;
import com.localservice.model.ServiceCategory;
import com.localservice.model.ServiceListing;
import com.localservice.model.ServiceProvider;
import com.localservice.model.ServiceRequest;
import com.localservice.model.Role;
import com.localservice.model.User;
import com.localservice.service.AdminService;
import com.localservice.service.AuthService;
import com.localservice.service.CatalogService;
import com.localservice.service.ListingService;
import com.localservice.service.ServiceRequestService;
import com.localservice.store.InMemoryStore;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;

/** Routes static files and server-rendered account pages. */
public class LocalServiceServer {
    private static final String SESSION_COOKIE = "LSC_SESSION";
    private static final int MAX_FORM_BYTES = 16 * 1024;
    private static final long SESSION_SECONDS = 8 * 60 * 60;
    private final int port;
    private final boolean secureCookies;
    private final InMemoryStore store;
    private final AuthService authService;
    private final CatalogService catalogService;
    private final ListingService listingService;
    private final ServiceRequestService requestService;
    private final AdminService adminService;

    public LocalServiceServer(int port) {
        this.port = port;
        this.secureCookies = readSecureCookieSetting();
        this.store = new InMemoryStore();
        this.authService = new AuthService(store);
        this.catalogService = new CatalogService(store);
        this.listingService = new ListingService(store);
        this.requestService = new ServiceRequestService(store);
        this.adminService = new AdminService(store);
    }

    public void start() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
            server.createContext("/", this::handleRequest);
            server.setExecutor(Executors.newFixedThreadPool(4));
            server.start();
            System.out.println("Local Service Connect is listening on port " + port
                    + " (open http://localhost:" + port + "/" + " locally).");
        } catch (IOException exception) {
            System.err.println("Could not start the server: " + exception.getMessage());
        }
    }

    private void handleRequest(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            String method = exchange.getRequestMethod().toUpperCase();
            if (handlePhaseThreeRoute(exchange, path, method)) return;
            if ("/".equals(path) && "GET".equals(method)) {
                serveHome(exchange);
            } else if ("/css/style.css".equals(path) && "GET".equals(method)) {
                serveFile(exchange, Paths.get("frontend", "css", "style.css"), "text/css; charset=UTF-8");
            } else if (isKnownPath(path)) {
                exchange.getResponseHeaders().set("Allow", allowedMethods(path));
                sendError(exchange, 405, "This request method is not supported for this page.");
            } else {
                sendError(exchange, 404, "The requested page was not found.");
            }
        } catch (BodyTooLargeException exception) {
            sendError(exchange, 413, "The submitted form is too large.");
        } catch (BadFormException exception) {
            sendError(exchange, exception.statusCode, exception.getMessage());
        } catch (IOException exception) {
            System.err.println("Could not handle request: " + exception.getMessage());
            closeQuietly(exchange);
        } catch (RuntimeException exception) {
            System.err.println("Unexpected request error: " + exception.getMessage());
            if (!exchange.getResponseHeaders().containsKey("Content-Type")) {
                sendError(exchange, 500, "The request could not be completed.");
            } else {
                closeQuietly(exchange);
            }
        }
    }

    /** Handles account and Phase 3 routes before falling through to the original static routes. */
    private boolean handlePhaseThreeRoute(HttpExchange exchange, String path, String method) throws IOException {
        if ("GET".equals(method)) {
            if ("/register".equals(path)) {
                LoginSession session = ensureCsrfSession(exchange);
                sendHtml(exchange, 200, HtmlPages.registration(null, "", "", "", null, session.getCsrfToken()));
                return true;
            }
            if ("/login".equals(path)) {
                LoginSession session = ensureCsrfSession(exchange);
                sendHtml(exchange, 200, HtmlPages.login(null, "", session.getCsrfToken()));
                return true;
            }
            if (isDashboardPath(path)) {
                User user = requireRole(exchange, roleForPath(path));
                if (user != null) {
                    LoginSession session = authService.getSession(readSessionToken(exchange));
                    sendHtml(exchange, 200, HtmlPages.dashboard(user, store, session.getCsrfToken()));
                }
                return true;
            }
            if ("/customer/services".equals(path)) {
                User customer = requireRole(exchange, Role.CUSTOMER);
                if (customer != null) {
                    String categoryId = queryParameter(exchange, "categoryId");
                    if (categoryId != null) {
                        ServiceCategory category = store.findCategory(categoryId);
                        if (category == null || !category.isActive()) {
                            sendError(exchange, 404, "That service category is unavailable.");
                            return true;
                        }
                    }
                    LoginSession session = authService.getSession(readSessionToken(exchange));
                    sendHtml(exchange, 200, MarketplacePages.customerServices(catalogService.getCategories(),
                            catalogService.getListings(categoryId), store, categoryId, session.getCsrfToken()));
                }
                return true;
            }
            if ("/customer/providers".equals(path)) {
                User customer = requireRole(exchange, Role.CUSTOMER);
                if (customer != null) {
                    LoginSession session = authService.getSession(readSessionToken(exchange));
                    sendHtml(exchange, 200, MarketplacePages.customerProviders(catalogService.getProviders(),
                            catalogService, session.getCsrfToken()));
                }
                return true;
            }
            String[] providerPath = path.split("/");
            if (providerPath.length == 4 && "customer".equals(providerPath[1]) && "providers".equals(providerPath[2])) {
                User customer = requireRole(exchange, Role.CUSTOMER);
                if (customer != null) {
                    ServiceProvider provider = catalogService.getProvider(providerPath[3]);
                    if (provider == null) sendError(exchange, 404, "No active provider profile was found.");
                    else {
                        LoginSession session = authService.getSession(readSessionToken(exchange));
                        sendHtml(exchange, 200, MarketplacePages.providerProfile(provider,
                                catalogService.getProviderListings(provider.getId()), store, session.getCsrfToken()));
                    }
                }
                return true;
            }
            if ("/customer/requests".equals(path)) {
                User customer = requireRole(exchange, Role.CUSTOMER);
                if (customer != null) {
                    LoginSession session = authService.getSession(readSessionToken(exchange));
                    sendHtml(exchange, 200, MarketplacePages.customerRequests(
                            requestService.getCustomerRequests(customer.getId()), store, session.getCsrfToken()));
                }
                return true;
            }
            if ("/provider/services".equals(path)) {
                User provider = requireRole(exchange, Role.SERVICE_PROVIDER);
                if (provider != null) {
                    LoginSession session = authService.getSession(readSessionToken(exchange));
                    sendHtml(exchange, 200, MarketplacePages.providerServices(provider,
                            listingService.getProviderListings(provider.getId()), catalogService.getCategories(), store,
                            session.getCsrfToken()));
                }
                return true;
            }
            if ("/provider/requests".equals(path)) {
                User provider = requireRole(exchange, Role.SERVICE_PROVIDER);
                if (provider != null) {
                    LoginSession session = authService.getSession(readSessionToken(exchange));
                    sendHtml(exchange, 200, MarketplacePages.providerRequests(
                            requestService.getProviderRequests(provider.getId()), store, session.getCsrfToken()));
                }
                return true;
            }
            if ("/admin/users".equals(path)) {
                User admin = requireRole(exchange, Role.ADMIN);
                if (admin != null) sendHtml(exchange, 200, MarketplacePages.adminUsers(adminService.getUsers(admin.getId()), csrfFor(exchange)));
                return true;
            }
            if ("/admin/providers".equals(path)) {
                User admin = requireRole(exchange, Role.ADMIN);
                if (admin != null) sendHtml(exchange, 200, MarketplacePages.adminProviders(adminService.getProviders(admin.getId()), store, csrfFor(exchange)));
                return true;
            }
            if ("/admin/requests".equals(path)) {
                User admin = requireRole(exchange, Role.ADMIN);
                if (admin != null) sendHtml(exchange, 200, MarketplacePages.adminRequests(requestService.getAllRequests(admin.getId()), store, csrfFor(exchange)));
                return true;
            }
            if ("/admin/categories".equals(path)) {
                User admin = requireRole(exchange, Role.ADMIN);
                if (admin != null) sendHtml(exchange, 200, MarketplacePages.adminCategories(adminService.getCategories(admin.getId()), csrfFor(exchange)));
                return true;
            }
            return false;
        }

        if (!"POST".equals(method) || !isMarketplaceMutationPath(path)) return false;
        Map<String, String> form = readForm(exchange);
        String sessionToken = readSessionToken(exchange);
        if (!authService.isCsrfTokenValid(sessionToken, form.get("_csrf"))) {
            sendError(exchange, 403, "The form expired or its security token was invalid. Reload the page and try again.");
            return true;
        }
        try {
            if ("/register".equals(path)) return registerFromForm(exchange, form, sessionToken);
            if ("/login".equals(path)) return loginFromForm(exchange, form, sessionToken);
            if ("/logout".equals(path)) {
                authService.logout(sessionToken);
                exchange.getResponseHeaders().add("Set-Cookie", SESSION_COOKIE + "=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax"
                        + secureCookieAttribute());
                redirect(exchange, "/");
                return true;
            }

            if ("/customer/requests".equals(path)) {
                User customer = requireRole(exchange, Role.CUSTOMER);
                if (customer == null) return true;
                requestService.create(customer.getId(), form.get("listingId"), form.get("serviceDetails"), form.get("serviceAddress"));
                redirect(exchange, "/customer/requests");
                return true;
            }
            if ("/provider/services".equals(path)) {
                User provider = requireRole(exchange, Role.SERVICE_PROVIDER);
                if (provider == null) return true;
                listingService.create(provider.getId(), form.get("categoryId"), form.get("title"), form.get("description"), form.get("charge"));
                redirect(exchange, "/provider/services");
                return true;
            }
            if ("/admin/categories".equals(path)) {
                User admin = requireRole(exchange, Role.ADMIN);
                if (admin == null) return true;
                adminService.addCategory(admin.getId(), form.get("name"), form.get("description"));
                redirect(exchange, "/admin/categories");
                return true;
            }
            if (handleDynamicMutation(exchange, path, form)) return true;
        } catch (ListingService.AccessDeniedException exception) {
            sendError(exchange, 403, exception.getMessage());
            return true;
        } catch (ListingService.NotFoundException exception) {
            sendError(exchange, 404, exception.getMessage());
            return true;
        } catch (AdminService.DuplicateCategoryException exception) {
            sendError(exchange, 409, exception.getMessage());
            return true;
        } catch (IllegalStateException exception) {
            sendError(exchange, 409, exception.getMessage());
            return true;
        } catch (IllegalArgumentException exception) {
            sendError(exchange, 400, exception.getMessage());
            return true;
        }
        sendError(exchange, 404, "The requested page was not found.");
        return true;
    }

    private boolean registerFromForm(HttpExchange exchange, Map<String, String> form, String oldToken) throws IOException {
        String fullName = form.get("fullName");
        String email = form.get("email");
        String phone = form.get("phoneNumber");
        String accountType = form.get("accountType");
        Role role;
        try { role = Role.valueOf(accountType == null ? "" : accountType); }
        catch (IllegalArgumentException exception) {
            sendHtml(exchange, 400, HtmlPages.registration("Choose Customer or Service Provider.", fullName, email, phone, accountType, csrfFor(exchange)));
            return true;
        }
        try {
            User user = authService.register(fullName, email, phone, form.get("password"), form.get("confirmPassword"), role);
            LoginSession newSession = authService.createSession(user);
            authService.logout(oldToken);
            setSessionCookie(exchange, newSession.getToken());
            redirect(exchange, dashboardPath(user.getRole()));
        } catch (AuthService.DuplicateEmailException exception) {
            sendHtml(exchange, 409, HtmlPages.registration(exception.getMessage(), fullName, email, phone, accountType, csrfFor(exchange)));
        } catch (IllegalArgumentException exception) {
            sendHtml(exchange, 400, HtmlPages.registration(exception.getMessage(), fullName, email, phone, accountType, csrfFor(exchange)));
        }
        return true;
    }

    private boolean loginFromForm(HttpExchange exchange, Map<String, String> form, String oldToken) throws IOException {
        String email = form.get("email");
        String password = form.get("password");
        if (email == null || email.trim().isEmpty() || password == null || password.isEmpty()) {
            sendHtml(exchange, 400, HtmlPages.login("Email and password are required.", email, csrfFor(exchange)));
            return true;
        }
        try {
            User user = authService.login(email, password);
            LoginSession newSession = authService.createSession(user);
            authService.logout(oldToken);
            setSessionCookie(exchange, newSession.getToken());
            redirect(exchange, dashboardPath(user.getRole()));
        } catch (IllegalArgumentException exception) {
            sendHtml(exchange, 401, HtmlPages.login(exception.getMessage(), email, csrfFor(exchange)));
        }
        return true;
    }

    private boolean handleDynamicMutation(HttpExchange exchange, String path, Map<String, String> form) throws IOException {
        String[] parts = path.split("/");
        if (parts.length == 5 && "provider".equals(parts[1]) && "services".equals(parts[2])) {
            User provider = requireRole(exchange, Role.SERVICE_PROVIDER);
            if (provider == null) return true;
            if ("update".equals(parts[4])) {
                listingService.update(provider.getId(), parts[3], form.get("categoryId"), form.get("title"), form.get("description"), form.get("charge"));
            } else if ("deactivate".equals(parts[4])) {
                listingService.deactivate(provider.getId(), parts[3]);
            } else return false;
            redirect(exchange, "/provider/services");
            return true;
        }
        if (parts.length == 5 && "provider".equals(parts[1]) && "requests".equals(parts[2])) {
            User provider = requireRole(exchange, Role.SERVICE_PROVIDER);
            if (provider == null) return true;
            BookingStatus next;
            if ("accept".equals(parts[4])) next = BookingStatus.ACCEPTED;
            else if ("reject".equals(parts[4])) next = BookingStatus.REJECTED;
            else if ("start".equals(parts[4])) next = BookingStatus.IN_PROGRESS;
            else if ("complete".equals(parts[4])) next = BookingStatus.COMPLETED;
            else return false;
            requestService.transition(provider.getId(), parts[3], next);
            redirect(exchange, "/provider/requests");
            return true;
        }
        if (parts.length == 5 && "admin".equals(parts[1]) && "categories".equals(parts[2])) {
            User admin = requireRole(exchange, Role.ADMIN);
            if (admin == null) return true;
            if ("update".equals(parts[4])) adminService.updateCategory(admin.getId(), parts[3], form.get("name"), form.get("description"));
            else if ("deactivate".equals(parts[4])) adminService.deactivateCategory(admin.getId(), parts[3]);
            else return false;
            redirect(exchange, "/admin/categories");
            return true;
        }
        return false;
    }

    private User requireRole(HttpExchange exchange, Role role) throws IOException {
        User user = authService.findUserForSession(readSessionToken(exchange));
        if (user == null) {
            sendHtml(exchange, 401, HtmlPages.errorPage(401, "Please log in to view this page."));
            return null;
        }
        if (user.getRole() != role) {
            sendHtml(exchange, 403, HtmlPages.errorPage(403, "Your account does not have access to this page."));
            return null;
        }
        return user;
    }

    private LoginSession ensureCsrfSession(HttpExchange exchange) {
        String token = readSessionToken(exchange);
        LoginSession session = authService.getSession(token);
        if (session == null) {
            session = authService.createAnonymousSession();
            setSessionCookie(exchange, session.getToken());
        }
        return session;
    }

    private String csrfFor(HttpExchange exchange) {
        LoginSession session = authService.getSession(readSessionToken(exchange));
        return session == null ? "" : session.getCsrfToken();
    }

    private String queryParameter(HttpExchange exchange, String wantedName) throws IOException {
        String query = exchange.getRequestURI().getRawQuery();
        if (query == null || query.isEmpty()) return null;
        try {
            for (String pair : query.split("&")) {
                int separator = pair.indexOf('=');
                String key = URLDecoder.decode(separator < 0 ? pair : pair.substring(0, separator), "UTF-8");
                if (wantedName.equals(key)) return URLDecoder.decode(separator < 0 ? "" : pair.substring(separator + 1), "UTF-8");
            }
        } catch (IllegalArgumentException exception) {
            throw new BadFormException(400, "The query contains invalid URL encoding.");
        }
        return null;
    }

    private boolean isMarketplaceMutationPath(String path) {
        if ("/register".equals(path) || "/login".equals(path) || "/logout".equals(path)
                || "/customer/requests".equals(path) || "/provider/services".equals(path) || "/admin/categories".equals(path)) return true;
        String[] parts = path.split("/");
        if (parts.length != 5) return false;
        return ("provider".equals(parts[1]) && ("services".equals(parts[2]) || "requests".equals(parts[2])))
                || ("admin".equals(parts[1]) && "categories".equals(parts[2]));
    }

    private void serveHome(HttpExchange exchange) throws IOException {
        Path home = Paths.get("frontend", "index.html");
        byte[] original;
        try {
            original = Files.readAllBytes(home);
        } catch (IOException exception) {
            System.err.println("Could not read " + home + ": " + exception.getMessage());
            sendError(exchange, 500, "The homepage could not be served.");
            return;
        }
        String html = new String(original, StandardCharsets.UTF_8);
        sendHtml(exchange, 200, HtmlPages.home(html));
    }

    private void serveFile(HttpExchange exchange, Path file, String contentType) throws IOException {
        byte[] content;
        try {
            content = Files.readAllBytes(file);
        } catch (IOException exception) {
            System.err.println("Could not read " + file + ": " + exception.getMessage());
            sendError(exchange, 500, "The requested file could not be served.");
            return;
        }
        try {
            setCommonHeaders(exchange);
            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.getResponseHeaders().set("Cache-Control", "no-cache");
            exchange.sendResponseHeaders(200, content.length);
            try (OutputStream output = exchange.getResponseBody()) { output.write(content); }
        } finally {
            closeQuietly(exchange);
        }
    }

    private void handleRegistration(HttpExchange exchange) throws IOException {
        Map<String, String> form = readForm(exchange);
        String fullName = form.get("fullName");
        String email = form.get("email");
        String phone = form.get("phoneNumber");
        String accountType = form.get("accountType");
        Role requestedRole;
        try {
            requestedRole = Role.valueOf(accountType == null ? "" : accountType);
        } catch (IllegalArgumentException exception) {
            sendHtml(exchange, 400, HtmlPages.registration("Choose Customer or Service Provider.",
                    fullName, email, phone, accountType, csrfFor(exchange)));
            return;
        }
        try {
            User user = authService.register(fullName, email, phone, form.get("password"),
                    form.get("confirmPassword"), requestedRole);
            LoginSession session = authService.createSession(user);
            setSessionCookie(exchange, session.getToken());
            redirect(exchange, dashboardPath(user.getRole()));
        } catch (AuthService.DuplicateEmailException exception) {
            sendHtml(exchange, 409, HtmlPages.registration(exception.getMessage(), fullName, email, phone, accountType, csrfFor(exchange)));
        } catch (IllegalArgumentException exception) {
            sendHtml(exchange, 400, HtmlPages.registration(exception.getMessage(), fullName, email, phone, accountType, csrfFor(exchange)));
        }
    }

    private void handleLogin(HttpExchange exchange) throws IOException {
        Map<String, String> form = readForm(exchange);
        String email = form.get("email");
        String password = form.get("password");
        if (email == null || email.trim().isEmpty() || password == null || password.isEmpty()) {
            sendHtml(exchange, 400, HtmlPages.login("Email and password are required.", email, csrfFor(exchange)));
            return;
        }
        try {
            User user = authService.login(email, password);
            LoginSession session = authService.createSession(user);
            setSessionCookie(exchange, session.getToken());
            redirect(exchange, dashboardPath(user.getRole()));
        } catch (IllegalArgumentException exception) {
            sendHtml(exchange, 401, HtmlPages.login(exception.getMessage(), email, csrfFor(exchange)));
        }
    }

    private void handleLogout(HttpExchange exchange) throws IOException {
        authService.logout(readSessionToken(exchange));
        exchange.getResponseHeaders().add("Set-Cookie", SESSION_COOKIE + "=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax");
        redirect(exchange, "/");
    }

    private void handleDashboard(HttpExchange exchange, String path) throws IOException {
        User user = authService.findUserForSession(readSessionToken(exchange));
        if (user == null) {
            sendHtml(exchange, 401, HtmlPages.errorPage(401, "Please log in to view this dashboard."));
            return;
        }
        if (user.getRole() != roleForPath(path)) {
            sendHtml(exchange, 403, HtmlPages.errorPage(403, "Your account does not have access to this dashboard."));
            return;
        }
        sendHtml(exchange, 200, HtmlPages.dashboard(user, store, csrfFor(exchange)));
    }

    private Map<String, String> readForm(HttpExchange exchange) throws IOException {
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.toLowerCase().startsWith("application/x-www-form-urlencoded")) {
            throw new BadFormException(415, "Submit the form using standard form encoding.");
        }
        byte[] body = readLimited(exchange.getRequestBody());
        String encoded = new String(body, StandardCharsets.UTF_8);
        Map<String, String> form = new HashMap<String, String>();
        if (encoded.isEmpty()) return form;
        try {
            for (String pair : encoded.split("&")) {
                int separator = pair.indexOf('=');
                String key = separator < 0 ? pair : pair.substring(0, separator);
                String value = separator < 0 ? "" : pair.substring(separator + 1);
                form.put(URLDecoder.decode(key, "UTF-8"), URLDecoder.decode(value, "UTF-8"));
            }
        } catch (IllegalArgumentException exception) {
            throw new BadFormException(400, "The submitted form contains invalid encoding.");
        }
        return form;
    }

    private byte[] readLimited(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[2048];
        int read;
        while ((read = input.read(buffer)) != -1) {
            if (output.size() + read > MAX_FORM_BYTES) throw new BodyTooLargeException();
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }

    private String readSessionToken(HttpExchange exchange) {
        String cookies = exchange.getRequestHeaders().getFirst("Cookie");
        if (cookies == null) return null;
        for (String cookie : cookies.split(";")) {
            String part = cookie.trim();
            String prefix = SESSION_COOKIE + "=";
            if (part.startsWith(prefix)) return part.substring(prefix.length());
        }
        return null;
    }

    private void setSessionCookie(HttpExchange exchange, String token) {
        exchange.getResponseHeaders().add("Set-Cookie", SESSION_COOKIE + "=" + token
                + "; Path=/; Max-Age=" + SESSION_SECONDS + "; HttpOnly; SameSite=Lax"
                + secureCookieAttribute());
    }

    private String secureCookieAttribute() {
        return secureCookies ? "; Secure" : "";
    }

    private boolean readSecureCookieSetting() {
        String configuredValue = System.getenv("COOKIE_SECURE");
        if (configuredValue == null || configuredValue.trim().isEmpty()) return false;
        if ("true".equalsIgnoreCase(configuredValue.trim())) return true;
        if ("false".equalsIgnoreCase(configuredValue.trim())) return false;
        throw new IllegalArgumentException("COOKIE_SECURE must be true or false.");
    }

    private void sendHtml(HttpExchange exchange, int status, String html) throws IOException {
        byte[] body = html.getBytes(StandardCharsets.UTF_8);
        setCommonHeaders(exchange);
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream output = exchange.getResponseBody()) { output.write(body); }
        finally { closeQuietly(exchange); }
    }

    private void sendError(HttpExchange exchange, int status, String message) throws IOException {
        sendHtml(exchange, status, HtmlPages.errorPage(status, message));
    }

    private void redirect(HttpExchange exchange, String location) throws IOException {
        setCommonHeaders(exchange);
        exchange.getResponseHeaders().set("Location", location);
        exchange.sendResponseHeaders(303, -1);
        closeQuietly(exchange);
    }

    private void setCommonHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.getResponseHeaders().set("Content-Security-Policy",
                "default-src 'self'; style-src 'self'; form-action 'self'; base-uri 'none'; frame-ancestors 'none'");
    }

    private boolean isDashboardPath(String path) {
        return "/customer/dashboard".equals(path) || "/provider/dashboard".equals(path)
                || "/admin/dashboard".equals(path);
    }

    private boolean isKnownPath(String path) {
        if ("/".equals(path) || "/css/style.css".equals(path) || "/register".equals(path)
                || "/login".equals(path) || "/logout".equals(path) || isDashboardPath(path)
                || "/customer/services".equals(path) || "/customer/providers".equals(path)
                || "/customer/requests".equals(path) || "/provider/services".equals(path)
                || "/provider/requests".equals(path) || "/admin/users".equals(path)
                || "/admin/providers".equals(path) || "/admin/requests".equals(path)
                || "/admin/categories".equals(path) || isMarketplaceMutationPath(path)) return true;
        String[] parts = path.split("/");
        return parts.length == 4 && "customer".equals(parts[1]) && "providers".equals(parts[2]);
    }

    private String allowedMethods(String path) {
        if ("/logout".equals(path)) return "POST";
        if ("/register".equals(path) || "/login".equals(path) || "/customer/requests".equals(path)
                || "/provider/services".equals(path) || "/admin/categories".equals(path)) return "GET, POST";
        String[] parts = path.split("/");
        if (parts.length == 5 && ("provider".equals(parts[1]) || "admin".equals(parts[1]))) return "POST";
        return "GET";
    }

    private Role roleForPath(String path) {
        if (path.startsWith("/customer/")) return Role.CUSTOMER;
        if (path.startsWith("/provider/")) return Role.SERVICE_PROVIDER;
        return Role.ADMIN;
    }

    private String dashboardPath(Role role) {
        if (role == Role.CUSTOMER) return "/customer/dashboard";
        if (role == Role.SERVICE_PROVIDER) return "/provider/dashboard";
        return "/admin/dashboard";
    }

    private void closeQuietly(HttpExchange exchange) {
        try { exchange.close(); } catch (RuntimeException ignored) { }
    }

    private static class BadFormException extends RuntimeException {
        private final int statusCode;
        private BadFormException(int statusCode, String message) { super(message); this.statusCode = statusCode; }
    }
    private static class BodyTooLargeException extends RuntimeException { }
}
