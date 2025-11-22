package com.railwaybooking.model;

import java.io.Serializable;
import java.sql.Timestamp;
import java.util.Objects;

/**
 * User model for Rail Ticket Booking System.
 *
 * Stored in session as "user" by login/register servlets.
 */
public class User implements Serializable {
    private static final long serialVersionUID = 1L;

    private int userId;
    private String name;
    private String email;
    /**
     * passwordHash holds the bcrypt (or other) hashed password.
     * Be careful: do not include this in logs or toString().
     */
    private String passwordHash;
    private String phone;
    /**
     * Role values: "USER", "ADMIN"
     */
    private String role;
    private Timestamp createdAt;
    private Timestamp updatedAt;

    public User() {}

    public User(int userId, String name, String email, String passwordHash, String phone, String role,
                Timestamp createdAt, Timestamp updatedAt) {
        this.userId = userId;
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
        this.phone = phone;
        this.role = role;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    // ----- Getters and setters -----
    public int getUserId() {
        return userId;
    }

    public User setUserId(int userId) {
        this.userId = userId;
        return this;
    }

    public String getName() {
        return name;
    }

    public User setName(String name) {
        this.name = name;
        return this;
    }

    public String getEmail() {
        return email;
    }

    public User setEmail(String email) {
        this.email = email;
        return this;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public User setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
        return this;
    }

    public String getPhone() {
        return phone;
    }

    public User setPhone(String phone) {
        this.phone = phone;
        return this;
    }

    public String getRole() {
        return role;
    }

    public User setRole(String role) {
        this.role = role;
        return this;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public User setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
        return this;
    }

    public Timestamp getUpdatedAt() {
        return updatedAt;
    }

    public User setUpdatedAt(Timestamp updatedAt) {
        this.updatedAt = updatedAt;
        return this;
    }

    // ----- helpers -----
    public boolean isAdmin() {
        return role != null && role.equalsIgnoreCase("ADMIN");
    }

    public boolean isUser() {
        return role == null || role.equalsIgnoreCase("USER");
    }

    // ----- equals/hashCode (do not include passwordHash) -----
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        User user = (User) o;
        // If userId is set (non-zero), use it. Otherwise fall back to email comparison.
        if (this.userId != 0 || user.userId != 0) {
            return this.userId == user.userId;
        }
        return Objects.equals(this.email, user.email);
    }

    @Override
    public int hashCode() {
        if (this.userId != 0) {
            return Integer.hashCode(this.userId);
        }
        return Objects.hashCode(this.email);
    }

    @Override
    public String toString() {
        return "User{" +
                "userId=" + userId +
                ", name='" + name + '\'' +
                ", email='" + email + '\'' +
                ", phone='" + phone + '\'' +
                ", role='" + role + '\'' +
                ", createdAt=" + createdAt +
                ", updatedAt=" + updatedAt +
                '}';
    }
}
