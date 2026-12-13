package com.localservice.service;

import com.localservice.model.Role;
import com.localservice.model.ServiceCategory;
import com.localservice.model.ServiceProvider;
import com.localservice.model.User;
import com.localservice.store.InMemoryStore;

import java.util.List;

/** Admin-only user and category management operations. */
public class AdminService {
    private final InMemoryStore store;

    public AdminService(InMemoryStore store) { this.store = store; }

    public List<User> getUsers(String adminId) { requireAdmin(adminId); return store.getAllUsers(); }
    public List<ServiceProvider> getProviders(String adminId) { requireAdmin(adminId); return store.getAllProviders(); }
    public List<ServiceCategory> getCategories(String adminId) { requireAdmin(adminId); return store.getAllCategories(); }

    public void addCategory(String adminId, String name, String description) {
        requireAdmin(adminId);
        String[] fields = validateCategory(name, description);
        if (!store.addCategory(fields[0], fields[1])) throw new DuplicateCategoryException("A category with this name already exists.");
    }

    public void updateCategory(String adminId, String categoryId, String name, String description) {
        requireAdmin(adminId);
        String[] fields = validateCategory(name, description);
        ServiceCategory category = store.findCategory(categoryId);
        if (category == null) throw new ListingService.NotFoundException("Category not found.");
        if (!category.isActive()) throw new IllegalStateException("Inactive categories cannot be edited.");
        if (!store.updateCategory(categoryId, fields[0], fields[1])) {
            throw new DuplicateCategoryException("A category with this name already exists.");
        }
    }

    public void deactivateCategory(String adminId, String categoryId) {
        requireAdmin(adminId);
        if (store.findCategory(categoryId) == null) throw new ListingService.NotFoundException("Category not found.");
        if (!store.deactivateCategory(categoryId)) throw new IllegalStateException("This category is already inactive.");
    }

    private void requireAdmin(String adminId) {
        User user = store.findUserById(adminId);
        if (user == null || user.getRole() != Role.ADMIN) {
            throw new ListingService.AccessDeniedException("Administrator access is required.");
        }
    }

    private String[] validateCategory(String name, String description) {
        if (name == null || name.trim().length() < 2 || name.trim().length() > 60) {
            throw new IllegalArgumentException("Category name must contain 2 to 60 characters.");
        }
        if (description == null || description.trim().length() < 5 || description.trim().length() > 250) {
            throw new IllegalArgumentException("Category description must contain 5 to 250 characters.");
        }
        return new String[] { name.trim(), description.trim() };
    }

    public static class DuplicateCategoryException extends IllegalArgumentException {
        public DuplicateCategoryException(String message) { super(message); }
    }
}
