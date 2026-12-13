package com.localservice.server;

import com.localservice.model.Role;
import com.localservice.model.User;
import com.localservice.store.InMemoryStore;

/** Builds the small server-rendered pages used by the account milestone. */
final class HtmlPages {
    private HtmlPages() { }

    static String home(String originalHtml) {
        return originalHtml.replace("href=\"#roles\">Login", "href=\"/login\">Login")
                .replace("href=\"#roles\">Register", "href=\"/register\">Register")
                .replace("href=\"#roles\">Join as a Provider", "href=\"/register\">Join as a Provider");
    }

    static String registration(String error, String fullName, String email, String phone, String selectedRole, String csrf) {
        String role = selectedRole == null ? "CUSTOMER" : selectedRole;
        String customerSelected = "CUSTOMER".equals(role) ? " selected" : "";
        String providerSelected = "SERVICE_PROVIDER".equals(role) ? " selected" : "";
        return pageStart("Create an account") + authHeader() + "<main class=\"auth-shell\"><section class=\"auth-card\">"
                + "<p class=\"eyebrow\">JOIN YOUR LOCAL COMMUNITY</p><h1>Create your account</h1>"
                + "<p class=\"auth-intro\">Connect with trusted people and services in your neighbourhood.</p>"
                + errorBox(error) + "<form method=\"post\" action=\"/register\"><input type=\"hidden\" name=\"_csrf\" value=\"" + escape(csrf) + "\">"
                + input("Full name", "fullName", "text", fullName, "autocomplete=\"name\" maxlength=\"80\" required")
                + input("Email", "email", "email", email, "autocomplete=\"email\" maxlength=\"254\" required")
                + input("Phone number", "phoneNumber", "tel", phone, "autocomplete=\"tel\" maxlength=\"20\" required")
                + "<label class=\"form-field\"><span>Account type</span><select name=\"accountType\" required>"
                + "<option value=\"CUSTOMER\"" + customerSelected + ">Customer</option>"
                + "<option value=\"SERVICE_PROVIDER\"" + providerSelected + ">Service Provider</option></select></label>"
                + input("Password", "password", "password", "", "autocomplete=\"new-password\" minlength=\"8\" maxlength=\"128\" required")
                + input("Confirm password", "confirmPassword", "password", "", "autocomplete=\"new-password\" minlength=\"8\" maxlength=\"128\" required")
                + "<button class=\"button auth-submit\" type=\"submit\">Create account <span>→</span></button></form>"
                + "<p class=\"auth-switch\">Already registered? <a href=\"/login\">Log in</a></p></section></main>" + pageEnd();
    }

    static String login(String error, String email, String csrf) {
        return pageStart("Log in") + authHeader() + "<main class=\"auth-shell auth-login-shell\"><section class=\"auth-card\">"
                + "<p class=\"eyebrow\">WELCOME BACK</p><h1>Log in</h1>"
                + "<p class=\"auth-intro\">Pick up where your local connections left off.</p>" + errorBox(error)
                + "<form method=\"post\" action=\"/login\"><input type=\"hidden\" name=\"_csrf\" value=\"" + escape(csrf) + "\">"
                + input("Email", "email", "email", email, "autocomplete=\"username\" maxlength=\"254\" required")
                + input("Password", "password", "password", "", "autocomplete=\"current-password\" maxlength=\"128\" required")
                + "<button class=\"button auth-submit\" type=\"submit\">Log in <span>→</span></button></form>"
                + "<p class=\"auth-switch\">New to Local Service Connect? <a href=\"/register\">Create an account</a></p></section></main>" + pageEnd();
    }

    static String dashboard(User user, InMemoryStore store, String csrf) {
        String name = escape(user.getFullName());
        String role = user.getRole().name();
        String content;
        if (user.getRole() == Role.CUSTOMER) {
            content = "<div class=\"dashboard-grid\"><article class=\"dashboard-card dashboard-feature\"><span class=\"dash-icon\">⌕</span>"
                    + "<p class=\"eyebrow\">FIND A HANDY HAND</p><h2>Browse services</h2><p>Explore local services and find a professional for your next task.</p>"
                    + "<span class=\"coming-soon\">Coming in the next milestone</span></article>"
                    + placeholderCard("◎", "My requests", "Your service requests will appear here.") + "</div>";
        } else if (user.getRole() == Role.SERVICE_PROVIDER) {
            content = "<div class=\"dashboard-grid\"><article class=\"dashboard-card dashboard-feature\"><span class=\"dash-icon\">⌂</span>"
                    + "<p class=\"eyebrow\">YOUR PROFESSIONAL SPACE</p><h2>My profile</h2><p>Keep your professional information ready for the local community.</p>"
                    + "<div class=\"profile-summary\"><span>PROFILE</span><strong>" + name + "</strong><small>" + escape(user.getEmail()) + " · " + escape(user.getPhoneNumber()) + "</small></div></article>"
                    + placeholderCard("✳", "My services", "Add and manage the services you offer in a future milestone.")
                    + placeholderCard("↗", "Customer requests", "Requests from customers will appear here.") + "</div>";
        } else {
            content = "<div class=\"stat-grid\"><article class=\"stat-card\"><span>Total users</span><strong>" + store.getTotalUserCount() + "</strong></article>"
                    + "<article class=\"stat-card\"><span>Customers</span><strong>" + store.getCountForRole(Role.CUSTOMER) + "</strong></article>"
                    + "<article class=\"stat-card\"><span>Service providers</span><strong>" + store.getCountForRole(Role.SERVICE_PROVIDER) + "</strong></article></div>"
                    + "<div class=\"dashboard-grid admin-grid\">" + placeholderCard("♙", "Manage providers", "Provider administration will be added in a future milestone.")
                    + placeholderCard("◈", "Manage categories", "Service category management will be added in a future milestone.") + "</div>";
        }
        return pageStart("Dashboard") + "<header class=\"dash-header\"><a class=\"brand\" href=\"/\"><span class=\"brand-mark\">L</span><span>Local Service <strong>Connect</strong></span></a>"
                + "<div class=\"dash-header-actions\"><span class=\"role-pill\">" + escape(role.replace('_', ' ')) + "</span><form method=\"post\" action=\"/logout\"><input type=\"hidden\" name=\"_csrf\" value=\"" + escape(csrf) + "\"><button class=\"logout-button\" type=\"submit\">Log out <span>↗</span></button></form></div></header>"
                + "<main class=\"dashboard-main\"><div class=\"dashboard-wrap\"><p class=\"eyebrow\">WELCOME, " + name + "</p><h1>" + escape(user.getDashboardTitle()) + "</h1>"
                + "<p class=\"dashboard-lead\">" + escape(user.getDashboardDescription()) + "</p>" + dashboardLinks(user.getRole()) + content + "</div></main>" + pageEnd();
    }

    static String errorPage(int status, String message) {
        return pageStart("Request error") + authHeader() + "<main class=\"auth-shell\"><section class=\"auth-card error-card\"><p class=\"eyebrow\">LOCAL SERVICE CONNECT</p>"
                + "<h1>" + status + "</h1><p class=\"auth-intro\">" + escape(message) + "</p><a class=\"button auth-submit\" href=\"/\">Return home</a></section></main>" + pageEnd();
    }

    static String escape(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static String placeholderCard(String icon, String title, String description) {
        return "<article class=\"dashboard-card\"><span class=\"dash-icon\">" + icon + "</span><p class=\"eyebrow\">YOUR ACCOUNT</p><h2>" + title
                + "</h2><p>" + description + "</p><span class=\"coming-soon\">Coming in the next milestone</span></article>";
    }

    private static String input(String label, String name, String type, String value, String attributes) {
        return "<label class=\"form-field\"><span>" + label + "</span><input type=\"" + type + "\" name=\"" + name + "\" value=\"" + escape(value)
                + "\" " + attributes + "></label>";
    }

    private static String errorBox(String error) {
        return error == null ? "" : "<p class=\"form-error\" role=\"alert\">" + escape(error) + "</p>";
    }

    private static String pageStart(String title) {
        return "<!doctype html><html lang=\"en\"><head><meta charset=\"UTF-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><title>"
                + escape(title) + " | Local Service Connect</title><link rel=\"stylesheet\" href=\"/css/style.css\"></head><body>";
    }

    private static String authHeader() {
        return "<header class=\"site-header\"><nav class=\"nav container\"><a class=\"brand\" href=\"/\"><span class=\"brand-mark\">L</span>"
                + "<span>Local Service <strong>Connect</strong></span></a><div class=\"nav-links\"><a href=\"/\">Home</a></div></nav></header>";
    }

    private static String pageEnd() { return "</body></html>"; }

    private static String dashboardLinks(Role role) {
        StringBuilder links = new StringBuilder("<nav class=\"dashboard-links\" aria-label=\"Dashboard sections\">");
        if (role == Role.CUSTOMER) {
            links.append("<a href=\"/customer/services\">Browse services <span>→</span></a><a href=\"/customer/providers\">Find providers <span>→</span></a><a href=\"/customer/requests\">My requests <span>→</span></a>");
        } else if (role == Role.SERVICE_PROVIDER) {
            links.append("<a href=\"/provider/services\">Manage my services <span>→</span></a><a href=\"/provider/requests\">Customer requests <span>→</span></a>");
        } else {
            links.append("<a href=\"/admin/users\">Users <span>→</span></a><a href=\"/admin/providers\">Providers <span>→</span></a><a href=\"/admin/requests\">Requests <span>→</span></a><a href=\"/admin/categories\">Categories <span>→</span></a>");
        }
        return links.append("</nav>").toString();
    }
}
