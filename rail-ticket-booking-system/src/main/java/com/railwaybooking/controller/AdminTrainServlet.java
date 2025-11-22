package com.railwaybooking.controller;

import com.railwaybooking.model.User;
import com.railwaybooking.util.DBConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import javax.sql.DataSource;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;

/**
 * AdminTrainServlet
 *
 * GET  /admin/trains/new   -> show add-train.jsp
 * POST /admin/trains       -> handle create train form submission
 *
 * Requires ADMIN role.
 */
@WebServlet(name = "AdminTrainServlet", urlPatterns = {"/admin/trains", "/admin/trains/new"})
public class AdminTrainServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(AdminTrainServlet.class);

    // Insert SQL - adapt column names to your schema if different
    private static final String SQL_INSERT_TRAIN =
            "INSERT INTO trains (train_number, name, type, total_seats, seat_fare, description, created_at) " +
            "VALUES (?, ?, ?, ?, ?, ?, NOW())";

    private DataSource dataSource;

    @Override
    public void init() throws ServletException {
        super.init();
        try {
            this.dataSource = DBConnection.getDataSource();
        } catch (Exception e) {
            logger.error("Failed to obtain DataSource in AdminTrainServlet.init()", e);
            throw new ServletException("Database initialization error", e);
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // Authorization: only ADMIN
        HttpSession session = req.getSession(false);
        if (!isAdminSession(session)) {
            resp.sendRedirect(req.getContextPath() + "/admin/login");
            return;
        }

        // Forward to add form
        req.getRequestDispatcher("/admin/add-train.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // Authorization: only ADMIN
        HttpSession session = req.getSession(false);
        if (!isAdminSession(session)) {
            resp.sendRedirect(req.getContextPath() + "/admin/login");
            return;
        }

        // Read and trim parameters
        String trainNumber = safeTrim(req.getParameter("trainNumber"));
        String name = safeTrim(req.getParameter("name"));
        String type = safeTrim(req.getParameter("type"));
        String totalSeatsStr = safeTrim(req.getParameter("totalSeats"));
        String seatFareStr = safeTrim(req.getParameter("seatFare"));
        String description = safeTrim(req.getParameter("description"));
        String defaultRoute = safeTrim(req.getParameter("defaultRoute")); // optional, ignore here

        // Keep submitted values so form can show them again
        req.setAttribute("trainNumber", trainNumber);
        req.setAttribute("name", name);
        req.setAttribute("type", type);
        req.setAttribute("totalSeats", totalSeatsStr);
        req.setAttribute("seatFare", seatFareStr);
        req.setAttribute("description", description);
        req.setAttribute("defaultRoute", defaultRoute);

        // Validate required fields
        if (trainNumber == null || trainNumber.isEmpty() ||
            name == null || name.isEmpty() ||
            totalSeatsStr == null || totalSeatsStr.isEmpty() ||
            seatFareStr == null || seatFareStr.isEmpty()) {

            req.setAttribute("error", "Please fill in all required fields: Train number, Train name, Seats and Fare.");
            req.getRequestDispatcher("/admin/add-train.jsp").forward(req, resp);
            return;
        }

        // Parse numeric values
        int totalSeats;
        BigDecimal seatFare;
        try {
            totalSeats = Integer.parseInt(totalSeatsStr);
            if (totalSeats <= 0) throw new NumberFormatException("totalSeats <= 0");
        } catch (NumberFormatException e) {
            req.setAttribute("error", "Invalid value for Seats. Please enter a positive integer.");
            req.getRequestDispatcher("/admin/add-train.jsp").forward(req, resp);
            return;
        }

        try {
            // Use BigDecimal for currency
            seatFare = new BigDecimal(seatFareStr);
            if (seatFare.compareTo(BigDecimal.ZERO) < 0) throw new NumberFormatException("negative fare");
        } catch (NumberFormatException e) {
            req.setAttribute("error", "Invalid value for Fare. Please enter a non-negative number (e.g. 350.50).");
            req.getRequestDispatcher("/admin/add-train.jsp").forward(req, resp);
            return;
        }

        // Insert into DB
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT_TRAIN)) {

            ps.setString(1, trainNumber);
            ps.setString(2, name);
            ps.setString(3, type);
            ps.setInt(4, totalSeats);
            ps.setBigDecimal(5, seatFare);
            ps.setString(6, description);

            int affected = ps.executeUpdate();
            if (affected == 0) {
                logger.warn("Insert train affected 0 rows for trainNumber={}", trainNumber);
                req.setAttribute("error", "Failed to create train. Please try again.");
                req.getRequestDispatcher("/admin/add-train.jsp").forward(req, resp);
                return;
            }

            // Successfully created - you can optionally create default route rows if provided.
            // For now, redirect to train list with success message.
            resp.sendRedirect(req.getContextPath() + "/admin/trains?created=1");
            return;

        } catch (SQLIntegrityConstraintViolationException dup) {
            logger.info("Attempt to create duplicate train number: {}", trainNumber);
            req.setAttribute("error", "Train number already exists. Please choose a unique train number.");
            req.getRequestDispatcher("/admin/add-train.jsp").forward(req, resp);
            return;
        } catch (SQLException e) {
            logger.error("Database error while creating train " + trainNumber, e);
            req.setAttribute("error", "Internal server error while creating train. Please try again later.");
            req.getRequestDispatcher("/admin/add-train.jsp").forward(req, resp);
            return;
        }
    }

    private boolean isAdminSession(HttpSession session) {
        if (session == null) return false;
        Object u = session.getAttribute("user");
        if (u instanceof User) {
            User user = (User) u;
            return "ADMIN".equalsIgnoreCase(user.getRole());
        }
        return false;
    }

    private static String safeTrim(String s) {
        return s == null ? null : s.trim();
    }
}
