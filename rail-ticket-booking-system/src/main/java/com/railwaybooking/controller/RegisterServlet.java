package com.railwaybooking.controller;

import com.railwaybooking.model.User;
import com.railwaybooking.service.UserService;
import com.railwaybooking.util.PasswordUtil;
import com.railwaybooking.util.ValidationUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

/**
 * RegisterServlet - handle user registration.
 *
 * GET  /register -> show register.jsp (located at /WEB-INF/views/register.jsp)
 * POST /register -> validate, create user via UserService, redirect to /login?registered=true
 */
@WebServlet(name = "RegisterServlet", urlPatterns = {"/register"})
public class RegisterServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(RegisterServlet.class);

    private UserService userService;

    @Override
    public void init() throws ServletException {
        super.init();
        // Use default UserService (which uses DBConnection.getDataSource()).
        this.userService = new UserService();
    }

    @Override
    protected void doGet(HttpServletRequest req, javax.servlet.http.HttpServletResponse resp) throws ServletException, IOException {
        // Show registration page (JSP under WEB-INF)
        req.getRequestDispatcher("/WEB-INF/views/register.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, javax.servlet.http.HttpServletResponse resp) throws ServletException, IOException {
        // Ensure proper encoding
        req.setCharacterEncoding("UTF-8");
        resp.setCharacterEncoding("UTF-8");

        // Read parameters (do not trim passwords)
        String name = safeTrim(req.getParameter("name"));
        String email = safeTrim(req.getParameter("email"));
        String password = req.getParameter("password");
        String confirm = req.getParameter("confirmPassword");
        String phone = safeTrim(req.getParameter("phone"));

        Map<String, String> fieldErrors = new HashMap<>();

        // Basic required-field checks
        if (name == null || name.isEmpty()) fieldErrors.put("name", "Full name is required.");
        if (email == null || email.isEmpty()) fieldErrors.put("email", "Email is required.");
        if (password == null || password.isEmpty()) fieldErrors.put("password", "Password is required.");
        if (confirm == null || confirm.isEmpty()) fieldErrors.put("confirmPassword", "Please confirm password.");

        // Validate email format
        if (!fieldErrors.containsKey("email") && !ValidationUtil.isValidEmail(email)) {
            fieldErrors.put("email", "Please enter a valid email address.");
        }

        // Validate password match & strength
        if (!fieldErrors.containsKey("password") && !fieldErrors.containsKey("confirmPassword")) {
            if (!password.equals(confirm)) {
                fieldErrors.put("confirmPassword", "Passwords do not match.");
            } else if (!PasswordUtil.isStrongPassword(password)) {
                fieldErrors.put("password", "Password is weak. Use at least 8 chars with letters, digits and special characters.");
            }
        }

        // Optional: validate phone if provided
        if (phone != null && !phone.isEmpty() && !ValidationUtil.isValidPhone(phone)) {
            fieldErrors.put("phone", "Please enter a valid phone number.");
        }

        // If validation failed, forward back to JSP with fieldErrors and original params
        if (!fieldErrors.isEmpty()) {
            req.setAttribute("fieldErrors", fieldErrors);
            // Keep submitted values (JSP uses param.* — but we also set attributes for convenience)
            req.setAttribute("prefillName", name);
            req.setAttribute("prefillEmail", email);
            req.setAttribute("prefillPhone", phone);
            req.getRequestDispatcher("/WEB-INF/views/register.jsp").forward(req, resp);
            return;
        }

        // Normalize email for storage/lookup
        String normEmail = ValidationUtil.normalizeEmail(email);

        // Prepare user model
        User user = new User();
        user.setName(name);
        user.setEmail(normEmail);
        user.setPhone(phone);
        user.setRole("USER"); // default role

        try {
            // Delegate registration (hashing + uniqueness checks) to UserService
            int userId = userService.registerUser(user, password);

            logger.info("User registered successfully: id={}, email={}", userId, normEmail);

            // Redirect to login with flag (client shows success)
            resp.sendRedirect(req.getContextPath() + "/login?registered=true");
        } catch (IllegalArgumentException ex) {
            // Business/validation error from service (e.g. email already exists)
            logger.info("Registration failed for email={}: {}", normEmail, ex.getMessage());
            req.setAttribute("error", ex.getMessage());
            req.getRequestDispatcher("/WEB-INF/views/register.jsp").forward(req, resp);
        } catch (SQLException ex) {
            // DB error
            logger.error("Database error during registration for email=" + normEmail, ex);
            req.setAttribute("error", "An internal error occurred. Please try again later.");
            req.getRequestDispatcher("/WEB-INF/views/register.jsp").forward(req, resp);
        } catch (Exception ex) {
            // Catch-all
            logger.error("Unexpected error during registration", ex);
            req.setAttribute("error", "An unexpected error occurred. Please try again later.");
            req.getRequestDispatcher("/WEB-INF/views/register.jsp").forward(req, resp);
        }
    }

    // Helper: null-safe trim
    private static String safeTrim(String s) {
        return (s == null) ? null : s.trim();
    }
}
