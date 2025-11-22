package com.railwaybooking.controller;

import com.railwaybooking.model.User;
import com.railwaybooking.util.DBConnection;
import org.mindrot.jbcrypt.BCrypt;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import javax.sql.DataSource;
import java.io.IOException;
import java.sql.*;

/**
 * LoginServlet - handles POST login requests.
 *
 * Expects form parameters:
 *   - email
 *   - password
 *
 * On success:
 *   - sets session attribute "user" (com.railwaybooking.model.User)
 *   - redirects to /admin/dashboard if role == ADMIN, otherwise to /home
 *
 * On failure:
 *   - forwards back to /login.jsp with request attribute "error"
 */
@WebServlet(name = "LoginServlet", urlPatterns = {"/login"})
public class LoginServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(LoginServlet.class);

    // SQL to load user by email
    private static final String SQL_FIND_BY_EMAIL =
            "SELECT user_id, name, email, password_hash, phone, role, created_at " +
            "FROM users WHERE email = ? LIMIT 1";

    private DataSource dataSource;

    @Override
    public void init() throws ServletException {
        super.init();
        // Expect DBConnection util to provide a DataSource; implement DBConnection.getDataSource()
        try {
            this.dataSource = DBConnection.getDataSource();
        } catch (Exception e) {
            logger.error("Failed to obtain DataSource in LoginServlet.init()", e);
            throw new ServletException("Unable to initialize database connection", e);
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // If already logged in, redirect to appropriate home
        HttpSession session = req.getSession(false);
        if (session != null && session.getAttribute("user") != null) {
            Object u = session.getAttribute("user");
            if (u instanceof User && "ADMIN".equals(((User) u).getRole())) {
                resp.sendRedirect(req.getContextPath() + "/admin/dashboard");
            } else {
                resp.sendRedirect(req.getContextPath() + "/home");
            }
            return;
        }
        // show login page
        req.getRequestDispatcher("/login.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // Read and validate parameters
        String email = trimParam(req.getParameter("email"));
        String password = req.getParameter("password"); // don't trim passwords (leading/trailing may be significant)

        if (email == null || email.isEmpty() || password == null || password.isEmpty()) {
            req.setAttribute("error", "Please enter both email and password.");
            req.getRequestDispatcher("/login.jsp").forward(req, resp);
            return;
        }

        // Query DB for user by email
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_EMAIL)) {

            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    // user not found
                    logger.info("Login failed for non-existent email: {}", email);
                    req.setAttribute("error", "Invalid email or password.");
                    req.getRequestDispatcher("/login.jsp").forward(req, resp);
                    return;
                }

                // build User object from DB
                User user = new User();
                user.setUserId(rs.getInt("user_id"));
                user.setName(rs.getString("name"));
                user.setEmail(rs.getString("email"));
                user.setPasswordHash(rs.getString("password_hash")); // optional to keep
                user.setPhone(rs.getString("phone"));
                user.setRole(rs.getString("role"));

                String passwordHash = rs.getString("password_hash");
                if (passwordHash == null || passwordHash.isEmpty()) {
                    logger.warn("User {} has empty password_hash", email);
                    req.setAttribute("error", "Invalid email or password.");
                    req.getRequestDispatcher("/login.jsp").forward(req, resp);
                    return;
                }

                // Verify password using BCrypt
                boolean matched = false;
                try {
                    matched = BCrypt.checkpw(password, passwordHash);
                } catch (IllegalArgumentException ex) {
                    // If hash format is invalid, avoid crashing
                    logger.error("BCrypt error while verifying password for user {}: {}", email, ex.getMessage());
                }

                if (!matched) {
                    logger.info("Login failed for email: {} (wrong password)", email);
                    req.setAttribute("error", "Invalid email or password.");
                    req.getRequestDispatcher("/login.jsp").forward(req, resp);
                    return;
                }

                // Authenticated: create / update session
                HttpSession session = req.getSession(true);
                // Remove sensitive info before placing into session
                user.setPasswordHash(null);
                session.setAttribute("user", user);
                session.setMaxInactiveInterval(30 * 60); // 30 minutes

                logger.info("User {} (id={}) logged in, role={}", user.getEmail(), user.getUserId(), user.getRole());

                // Redirect based on role
                if ("ADMIN".equalsIgnoreCase(user.getRole())) {
                    resp.sendRedirect(req.getContextPath() + "/admin/dashboard");
                } else {
                    resp.sendRedirect(req.getContextPath() + "/home");
                }
            }
        } catch (SQLException e) {
            logger.error("Database error during login for email: " + email, e);
            req.setAttribute("error", "Internal server error. Please try again later.");
            req.getRequestDispatcher("/login.jsp").forward(req, resp);
        }
    }

    /**
     * Helper to safely trim a parameter (null-safe).
     */
    private static String trimParam(String s) {
        return s == null ? null : s.trim();
    }
}
