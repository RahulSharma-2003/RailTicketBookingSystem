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
 * AdminLoginServlet - handles admin login requests.
 *
 * GET  /admin/login -> show admin-login.jsp
 * POST /admin/login -> authenticate and redirect to /admin/dashboard on success
 *
 * Accepts either 'email' or 'username' parameter from the login form.
 * Supports a "remember" checkbox to create a short-lived cookie (demo only).
 */
@WebServlet(name = "AdminLoginServlet", urlPatterns = {"/admin/login"})
public class AdminLoginServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(AdminLoginServlet.class);

    // Search user by email OR name (demo). If you have a dedicated username column, replace 'name' accordingly.
    private static final String SQL_FIND_BY_EMAIL_OR_NAME =
            "SELECT user_id, name, email, password_hash, phone, role, created_at " +
            "FROM users WHERE email = ? OR name = ? LIMIT 1";

    private DataSource dataSource;

    @Override
    public void init() throws ServletException {
        super.init();
        try {
            this.dataSource = DBConnection.getDataSource();
        } catch (Exception e) {
            logger.error("Failed to obtain DataSource in AdminLoginServlet.init()", e);
            throw new ServletException("Unable to initialize database connection", e);
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // If already logged in and admin, redirect to admin dashboard
        HttpSession session = req.getSession(false);
        if (session != null && session.getAttribute("user") != null) {
            Object u = session.getAttribute("user");
            if (u instanceof User && "ADMIN".equalsIgnoreCase(((User) u).getRole())) {
                resp.sendRedirect(req.getContextPath() + "/admin/dashboard");
                return;
            }
        }
        req.getRequestDispatcher("/admin/admin-login.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // Read either username or email (admin-login.jsp uses "username")
        String usernameParam = trimParam(req.getParameter("username"));
        String emailParam = trimParam(req.getParameter("email"));
        String identifier = (usernameParam != null && !usernameParam.isEmpty()) ? usernameParam : emailParam;
        String password = req.getParameter("password"); // don't trim password
        String remember = req.getParameter("remember");

        if (identifier == null || identifier.isEmpty() || password == null || password.isEmpty()) {
            req.setAttribute("error", "Please enter both username/email and password.");
            req.getRequestDispatcher("/admin/admin-login.jsp").forward(req, resp);
            return;
        }

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_EMAIL_OR_NAME)) {

            // Bind identifier to both params (search by email OR name)
            ps.setString(1, identifier);
            ps.setString(2, identifier);

            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    logger.info("Admin login failed: no such user identifier={}", identifier);
                    req.setAttribute("error", "Invalid credentials or not an admin.");
                    req.getRequestDispatcher("/admin/admin-login.jsp").forward(req, resp);
                    return;
                }

                String role = rs.getString("role");
                String passwordHash = rs.getString("password_hash");

                if (role == null || !"ADMIN".equalsIgnoreCase(role)) {
                    logger.warn("Non-admin attempted admin login: identifier={}, role={}", identifier, role);
                    req.setAttribute("error", "Invalid credentials or not an admin.");
                    req.getRequestDispatcher("/admin/admin-login.jsp").forward(req, resp);
                    return;
                }

                boolean matched = false;
                try {
                    matched = BCrypt.checkpw(password, passwordHash);
                } catch (IllegalArgumentException ex) {
                    logger.error("BCrypt error while verifying admin password for {}: {}", identifier, ex.getMessage());
                }

                if (!matched) {
                    logger.info("Admin login failed for {} (wrong password)", identifier);
                    req.setAttribute("error", "Invalid credentials or not an admin.");
                    req.getRequestDispatcher("/admin/admin-login.jsp").forward(req, resp);
                    return;
                }

                // Build user object (omit password hash when storing in session)
                User user = new User();
                user.setUserId(rs.getInt("user_id"));
                user.setName(rs.getString("name"));
                user.setEmail(rs.getString("email"));
                user.setPhone(rs.getString("phone"));
                user.setRole(role);
                user.setPasswordHash(null);

                // create session and set user
                HttpSession session = req.getSession(true);
                session.setAttribute("user", user);
                session.setMaxInactiveInterval(30 * 60); // 30 minutes

                // Remember-me cookie (demo): create a simple cookie if requested
                if (remember != null && ("on".equalsIgnoreCase(remember) || "true".equalsIgnoreCase(remember))) {
                    Cookie rememberCookie = new Cookie("rb_admin", String.valueOf(user.getUserId()));
                    rememberCookie.setHttpOnly(true);
                    rememberCookie.setPath(req.getContextPath().isEmpty() ? "/" : req.getContextPath());
                    // For demo: 7 days
                    rememberCookie.setMaxAge(7 * 24 * 60 * 60);
                    // In production, sign/encrypt cookie and set Secure flag when using HTTPS:
                    // rememberCookie.setSecure(true);
                    resp.addCookie(rememberCookie);
                }

                logger.info("Admin logged in: id={}, email={}", user.getUserId(), user.getEmail());
                resp.sendRedirect(req.getContextPath() + "/admin/dashboard");
                return;
            }

        } catch (SQLException e) {
            logger.error("Database error during admin login for identifier: " + identifier, e);
            req.setAttribute("error", "Internal server error. Please try again later.");
            req.getRequestDispatcher("/admin/admin-login.jsp").forward(req, resp);
        }
    }

    private static String trimParam(String s) {
        return s == null ? null : s.trim();
    }
}
