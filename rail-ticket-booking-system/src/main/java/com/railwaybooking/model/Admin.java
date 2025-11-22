package com.railwaybooking.model;

import java.io.Serializable;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Admin model for Rail Ticket Booking System.
 *
 * This class extends User to represent administrative accounts and
 * optionally carry admin-specific metadata (adminLevel, permissions).
 *
 * Note: Your application may not need a separate Admin class — an admin
 * can be represented by a User with role="ADMIN". This class is provided
 * for convenience if you want to attach admin-only metadata.
 */
public class Admin extends User implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * A simple admin level / rank. Higher number => more privileges (app-defined).
     * Optional; default = 1.
     */
    private int adminLevel = 1;

    /**
     * List of explicit permission strings (e.g. "MANAGE_TRAINS", "VIEW_REPORTS").
     * Optional — keep small for session storage; prefer authority checks via role in most cases.
     */
    private List<String> permissions = new ArrayList<>();

    public Admin() {
        // Ensure role reflects admin status by default
        this.setRole("ADMIN");
    }

    public Admin(int userId, String name, String email, String passwordHash, String phone,
                 int adminLevel, List<String> permissions, Timestamp createdAt, Timestamp updatedAt) {
        // populate User fields via setters for fluent style
        this.setUserId(userId)
            .setName(name)
            .setEmail(email)
            .setPasswordHash(passwordHash)
            .setPhone(phone)
            .setRole("ADMIN")
            .setCreatedAt(createdAt)
            .setUpdatedAt(updatedAt);

        this.adminLevel = adminLevel;
        if (permissions != null) {
            this.permissions = new ArrayList<>(permissions);
        } else {
            this.permissions = new ArrayList<>();
        }
    }

    public int getAdminLevel() {
        return adminLevel;
    }

    public Admin setAdminLevel(int adminLevel) {
        this.adminLevel = adminLevel;
        return this;
    }

    public List<String> getPermissions() {
        return Collections.unmodifiableList(permissions);
    }

    public Admin setPermissions(List<String> permissions) {
        this.permissions = permissions == null ? new ArrayList<>() : new ArrayList<>(permissions);
        return this;
    }

    public Admin addPermission(String permission) {
        if (permission == null || permission.isBlank()) return this;
        if (!this.permissions.contains(permission)) this.permissions.add(permission);
        return this;
    }

    public Admin removePermission(String permission) {
        this.permissions.remove(permission);
        return this;
    }

    public boolean hasPermission(String permission) {
        if (permission == null) return false;
        return this.permissions.stream().anyMatch(p -> p.equalsIgnoreCase(permission));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        // Admin extends User — rely on User equality for id/email, then compare adminLevel
        if (!super.equals(o)) return false;
        Admin admin = (Admin) o;
        return adminLevel == admin.adminLevel;
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), adminLevel);
    }

    @Override
    public String toString() {
        return "Admin{" +
                "userId=" + getUserId() +
                ", name='" + getName() + '\'' +
                ", email='" + getEmail() + '\'' +
                ", phone='" + getPhone() + '\'' +
                ", adminLevel=" + adminLevel +
                ", permissions=" + permissions +
                ", createdAt=" + getCreatedAt() +
                ", updatedAt=" + getUpdatedAt() +
                '}';
    }
}
