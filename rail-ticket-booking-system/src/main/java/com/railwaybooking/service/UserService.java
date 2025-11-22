package com.railwaybooking.service;

import com.railwaybooking.dao.UserDAO;
import com.railwaybooking.model.User;
import com.railwaybooking.util.DBConnection;
import org.mindrot.jbcrypt.BCrypt;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * UserService - business logic around users.
 *
 * Responsibilities:
 *  - register new users (hashes password)
 *  - authenticate users (verify password)
 *  - change password
 *  - update profile
 *  - simple wrappers around UserDAO operations
 *
 * This class delegates persistence work to UserDAO.
 */
public class UserService {
    private static final Logger logger = LoggerFactory.getLogger(UserService.class);

    private final UserDAO userDAO;

    /**
     * Default constructor - uses DBConnection.getDataSource()
     */
    public UserService() {
        DataSource ds = DBConnection.getDataSource();
        this.userDAO = new UserDAO(ds);
    }

    /**
     * Constructor for injecting a custom UserDAO (useful for tests).
     */
    public UserService(UserDAO userDAO) {
        this.userDAO = userDAO;
    }

    /**
     * Register a new user.
     *
     * @param user         User object (name, email, phone, role optional). user.userId is ignored.
     * @param plainPassword plain text password (will be hashed). must be non-null/non-empty.
     * @return generated user id
     * @throws SQLException if DB error occurs
     * @throws IllegalArgumentException if input invalid or email already exists
     */
    public int registerUser(User user, String plainPassword) throws SQLException {
        if (user == null) throw new IllegalArgumentException("user is required");
        if (plainPassword == null || plainPassword.isBlank())
            throw new IllegalArgumentException("password is required");

        String email = user.getEmail();
        if (email == null || email.isBlank()) throw new IllegalArgumentException("email is required");

        // normalize email
        email = email.trim().toLowerCase();
        user.setEmail(email);

        // check existing
        if (userDAO.existsByEmail(email)) {
            throw new IllegalArgumentException("Email already registered: " + email);
        }

        // hash password
        String hashed = BCrypt.hashpw(plainPassword, BCrypt.gensalt(12));
        user.setPasswordHash(hashed);

        // ensure role default
        if (user.getRole() == null || user.getRole().isBlank()) {
            user.setRole("USER");
        } else {
            user.setRole(user.getRole().trim().toUpperCase());
        }

        int id = userDAO.createUser(user);
        logger.info("Registered new user id={} email={}", id, email);
        return id;
    }

    /**
     * Authenticate a user by email + password.
     *
     * @param email email
     * @param plainPassword plain text password
     * @return Optional<User> (present when authenticated). The returned User will have passwordHash set to null.
     * @throws SQLException if DB error occurs
     */
    public Optional<User> authenticate(String email, String plainPassword) throws SQLException {
        if (email == null || email.isBlank() || plainPassword == null) return Optional.empty();
        Optional<User> maybe = userDAO.findByEmail(email.trim().toLowerCase());
        if (maybe.isEmpty()) return Optional.empty();
        User u = maybe.get();
        String storedHash = u.getPasswordHash();
        boolean ok = false;
        try {
            ok = storedHash != null && BCrypt.checkpw(plainPassword, storedHash);
        } catch (IllegalArgumentException ex) {
            logger.warn("BCrypt error while verifying password for email={}", email, ex);
            ok = false;
        }
        if (!ok) return Optional.empty();

        // Do not expose passwordHash to session callers
        u.setPasswordHash(null);
        return Optional.of(u);
    }

    /**
     * Change password for a user. Verifies oldPassword first.
     *
     * @param userId user id
     * @param oldPassword current password (plain)
     * @param newPassword new password (plain)
     * @return true if changed
     * @throws SQLException on DB error
     * @throws IllegalArgumentException if inputs invalid or verification fails
     */
    public boolean changePassword(int userId, String oldPassword, String newPassword) throws SQLException {
        if (userId <= 0) throw new IllegalArgumentException("invalid userId");
        if (oldPassword == null || newPassword == null) throw new IllegalArgumentException("passwords required");
        if (newPassword.isBlank()) throw new IllegalArgumentException("new password cannot be empty");

        Optional<User> maybe = userDAO.findById(userId);
        if (maybe.isEmpty()) throw new IllegalArgumentException("user not found: " + userId);
        User u = maybe.get();
        String storedHash = u.getPasswordHash();
        boolean ok;
        try {
            ok = storedHash != null && BCrypt.checkpw(oldPassword, storedHash);
        } catch (IllegalArgumentException ex) {
            logger.warn("BCrypt error while verifying old password for userId={}", userId, ex);
            ok = false;
        }
        if (!ok) throw new IllegalArgumentException("current password is incorrect");

        String newHash = BCrypt.hashpw(newPassword, BCrypt.gensalt(12));
        u.setPasswordHash(newHash);
        boolean updated = userDAO.updateUser(u);
        if (updated) logger.info("Password changed for userId={}", userId);
        return updated;
    }

    /**
     * Update user profile. This method will not modify password. If password update required,
     * call changePassword().
     *
     * Note: email changes are allowed but must not collide with existing email of another user.
     *
     * @param user user object with userId set
     * @return true if updated
     * @throws SQLException on DB error
     * @throws IllegalArgumentException on invalid input or email collision
     */
    public boolean updateProfile(User user) throws SQLException {
        if (user == null) throw new IllegalArgumentException("user is required");
        if (user.getUserId() == 0) throw new IllegalArgumentException("userId is required");

        // Normalize email
        String email = user.getEmail();
        if (email != null) {
            email = email.trim().toLowerCase();
            user.setEmail(email);
        } else {
            throw new IllegalArgumentException("email is required");
        }

        // Check email collision (if email changed)
        Optional<User> existing = userDAO.findById(user.getUserId());
        if (existing.isEmpty()) throw new IllegalArgumentException("user not found: " + user.getUserId());
        User current = existing.get();
        if (!email.equalsIgnoreCase(current.getEmail())) {
            // email changed - ensure uniqueness
            if (userDAO.existsByEmail(email)) {
                throw new IllegalArgumentException("email is already used by another account");
            }
        }

        // Keep passwordHash as-is if caller hasn't set it (DAO.updateUser expects passwordHash present)
        if (user.getPasswordHash() == null) {
            user.setPasswordHash(current.getPasswordHash());
        }

        boolean updated = userDAO.updateUser(user);
        if (updated) logger.info("User profile updated userId={}", user.getUserId());
        return updated;
    }

    /**
     * Get user by id.
     *
     * @param userId id
     * @return Optional<User> (passwordHash will be present; caller can null it before storing in session)
     * @throws SQLException on DB error
     */
    public Optional<User> getById(int userId) throws SQLException {
        return userDAO.findById(userId);
    }

    /**
     * Find by email.
     *
     * @param email email
     * @return Optional<User>
     * @throws SQLException on DB error
     */
    public Optional<User> findByEmail(String email) throws SQLException {
        if (email == null) return Optional.empty();
        return userDAO.findByEmail(email.trim().toLowerCase());
    }

    /**
     * List all users (admin).
     *
     * @return list of users
     * @throws SQLException on DB error
     */
    public List<User> listAllUsers() throws SQLException {
        return userDAO.listAllUsers();
    }

    /**
     * Delete a user (admin).
     *
     * @param userId id
     * @return true if deleted
     * @throws SQLException on DB error
     */
    public boolean deleteUser(int userId) throws SQLException {
        if (userId <= 0) throw new IllegalArgumentException("invalid userId");
        return userDAO.deleteUser(userId);
    }
}
