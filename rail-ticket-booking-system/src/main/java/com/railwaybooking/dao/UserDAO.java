package com.railwaybooking.dao;

import com.railwaybooking.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * UserDAO - Data Access Object for 'users' table.
 *
 * Usage:
 *   DataSource ds = DBConnection.getDataSource();
 *   UserDAO userDao = new UserDAO(ds);
 *
 * Methods throw SQLException - callers (servlets/services) typically handle/log them.
 */
public class UserDAO {
    private static final Logger logger = LoggerFactory.getLogger(UserDAO.class);

    private final DataSource dataSource;

    // SQL statements
    private static final String SQL_FIND_BY_EMAIL =
            "SELECT user_id, name, email, password_hash, phone, role, created_at, updated_at FROM users WHERE email = ? LIMIT 1";

    private static final String SQL_FIND_BY_ID =
            "SELECT user_id, name, email, password_hash, phone, role, created_at, updated_at FROM users WHERE user_id = ? LIMIT 1";

    private static final String SQL_EXISTS_BY_EMAIL =
            "SELECT 1 FROM users WHERE email = ? LIMIT 1";

    private static final String SQL_INSERT_USER =
            "INSERT INTO users (name, email, password_hash, phone, role) VALUES (?, ?, ?, ?, ?)";

    private static final String SQL_UPDATE_USER =
            "UPDATE users SET name = ?, email = ?, password_hash = ?, phone = ?, role = ?, updated_at = NOW() WHERE user_id = ?";

    private static final String SQL_DELETE_USER =
            "DELETE FROM users WHERE user_id = ?";

    private static final String SQL_LIST_ALL =
            "SELECT user_id, name, email, password_hash, phone, role, created_at, updated_at FROM users ORDER BY created_at DESC";

    public UserDAO(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Find a user by email.
     *
     * @param email email to search
     * @return Optional<User>
     * @throws SQLException on DB errors
     */
    public Optional<User> findByEmail(String email) throws SQLException {
        if (email == null) return Optional.empty();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_EMAIL)) {
            ps.setString(1, email.trim().toLowerCase());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                } else {
                    return Optional.empty();
                }
            }
        }
    }

    /**
     * Find a user by id.
     *
     * @param userId user id
     * @return Optional<User>
     * @throws SQLException on DB errors
     */
    public Optional<User> findById(int userId) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_ID)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                } else {
                    return Optional.empty();
                }
            }
        }
    }

    /**
     * Returns true if a user with the given email exists.
     *
     * @param email email to check
     * @return boolean
     * @throws SQLException on DB errors
     */
    public boolean existsByEmail(String email) throws SQLException {
        if (email == null) return false;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_EXISTS_BY_EMAIL)) {
            ps.setString(1, email.trim().toLowerCase());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /**
     * Create a new user.
     *
     * Note: caller must provide the hashed password (bcrypt).
     *
     * @param user user to create (id ignored)
     * @return generated user_id
     * @throws SQLException on DB errors
     */
    public int createUser(User user) throws SQLException {
        if (user == null) throw new IllegalArgumentException("user is null");
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT_USER, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getName());
            ps.setString(2, user.getEmail() != null ? user.getEmail().trim().toLowerCase() : null);
            ps.setString(3, user.getPasswordHash());
            ps.setString(4, user.getPhone());
            ps.setString(5, user.getRole() != null ? user.getRole().toUpperCase() : "USER");

            int affected = ps.executeUpdate();
            if (affected == 0) {
                throw new SQLException("Creating user failed, no rows affected.");
            }
            try (ResultSet gk = ps.getGeneratedKeys()) {
                if (gk.next()) {
                    int id = gk.getInt(1);
                    user.setUserId(id);
                    return id;
                } else {
                    throw new SQLException("Creating user failed, no ID obtained.");
                }
            }
        }
    }

    /**
     * Update an existing user.
     *
     * Note: you may pass a null passwordHash if you don't want to update password:
     * in that case call getUser and set existing hash, or provide a wrapper method.
     *
     * @param user user with userId set
     * @return true if updated
     * @throws SQLException on DB errors
     */
    public boolean updateUser(User user) throws SQLException {
        if (user == null) throw new IllegalArgumentException("user is null");
        if (user.getUserId() == 0) throw new IllegalArgumentException("userId is required for update");

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_UPDATE_USER)) {
            ps.setString(1, user.getName());
            ps.setString(2, user.getEmail() != null ? user.getEmail().trim().toLowerCase() : null);
            ps.setString(3, user.getPasswordHash());
            ps.setString(4, user.getPhone());
            ps.setString(5, user.getRole() != null ? user.getRole().toUpperCase() : "USER");
            ps.setInt(6, user.getUserId());

            int updated = ps.executeUpdate();
            return updated > 0;
        }
    }

    /**
     * Delete a user by id.
     *
     * @param userId id to delete
     * @return true if deleted
     * @throws SQLException on DB errors
     */
    public boolean deleteUser(int userId) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_DELETE_USER)) {
            ps.setInt(1, userId);
            int deleted = ps.executeUpdate();
            return deleted > 0;
        }
    }

    /**
     * List all users (ordered by created_at desc).
     *
     * @return list of users (may be empty)
     * @throws SQLException on DB errors
     */
    public List<User> listAllUsers() throws SQLException {
        List<User> list = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_LIST_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        }
        return list;
    }

    // -------------------------
    // Internal helpers
    // -------------------------
    private User mapRow(ResultSet rs) throws SQLException {
        User u = new User();
        u.setUserId(rs.getInt("user_id"));
        u.setName(rs.getString("name"));
        u.setEmail(rs.getString("email"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setPhone(rs.getString("phone"));
        u.setRole(rs.getString("role"));
        u.setCreatedAt(rs.getTimestamp("created_at"));
        u.setUpdatedAt(rs.getTimestamp("updated_at"));
        return u;
    }
}
