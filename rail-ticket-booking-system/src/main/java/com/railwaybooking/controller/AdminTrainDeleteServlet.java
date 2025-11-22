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
import java.sql.*;

/**
 * AdminTrainDeleteServlet - safely deletes a train if no upcoming schedules/bookings exist.
 *
 * POST /admin/trains/delete
 *
 * Request params:
 *   - trainId (long) required
 *
 * Behavior:
 *  - Only ADMIN may perform deletion.
 *  - Checks for upcoming schedules and related active bookings; refuses deletion if any exist.
 *  - Attempts deletion and handles integrity constraint errors.
 *  - Redirects to /admin/trains with message on success, or forwards back to manage JSP with error on failure.
 */
@WebServlet(name = "AdminTrainDeleteServlet", urlPatterns = {"/admin/trains/delete"})
public class AdminTrainDeleteServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(AdminTrainDeleteServlet.class);

    private DataSource dataSource;

    // SQL to check upcoming schedules for the train
    private static final String SQL_COUNT_UPCOMING_SCHEDULES =
            "SELECT COUNT(*) FROM schedules s WHERE s.train_id = ? AND (s.departure_datetime IS NULL OR s.departure_datetime >= NOW())";

    // SQL to check active bookings tied to upcoming schedules (CONFIRMED or PENDING)
    private static final String SQL_COUNT_ACTIVE_BOOKINGS =
            "SELECT COUNT(*) FROM bookings b " +
            "JOIN schedules s ON b.schedule_id = s.schedule_id " +
            "WHERE s.train_id = ? AND (s.departure_datetime IS NULL OR s.departure_datetime >= NOW()) " +
            "AND b.status IN ('CONFIRMED','PENDING')";

    // Delete train
    private static final String SQL_DELETE_TRAIN =
            "DELETE FROM trains WHERE train_id = ?";

    @Override
    public void init() throws ServletException {
        super.init();
        try {
            this.dataSource = DBConnection.getDataSource();
        } catch (Exception e) {
            logger.error("Failed to obtain DataSource in AdminTrainDeleteServlet.init()", e);
            throw new ServletException("Database initialization error", e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // Admin auth
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("user") == null) {
            resp.sendRedirect(req.getContextPath() + "/admin/login");
            return;
        }
        Object u = session.getAttribute("user");
        if (!(u instanceof User) || !"ADMIN".equalsIgnoreCase(((User) u).getRole())) {
            resp.sendRedirect(req.getContextPath() + "/admin/login");
            return;
        }

        String trainIdStr = safeTrim(req.getParameter("trainId"));
        if (trainIdStr == null || trainIdStr.isEmpty()) {
            req.setAttribute("error", "Missing trainId parameter.");
            req.getRequestDispatcher("/admin/manage-trains.jsp").forward(req, resp);
            return;
        }

        long trainId;
        try {
            trainId = Long.parseLong(trainIdStr);
        } catch (NumberFormatException e) {
            req.setAttribute("error", "Invalid trainId parameter.");
            req.getRequestDispatcher("/admin/manage-trains.jsp").forward(req, resp);
            return;
        }

        try (Connection conn = dataSource.getConnection()) {
            // Check upcoming schedules
            try (PreparedStatement psSched = conn.prepareStatement(SQL_COUNT_UPCOMING_SCHEDULES)) {
                psSched.setLong(1, trainId);
                try (ResultSet rs = psSched.executeQuery()) {
                    if (rs.next()) {
                        int schedCount = rs.getInt(1);
                        if (schedCount > 0) {
                            req.setAttribute("error", "Cannot delete train: there are " + schedCount + " upcoming schedules. Remove schedules first.");
                            req.getRequestDispatcher("/admin/manage-trains.jsp").forward(req, resp);
                            return;
                        }
                    }
                }
            }

            // Check active bookings on upcoming schedules
            try (PreparedStatement psBook = conn.prepareStatement(SQL_COUNT_ACTIVE_BOOKINGS)) {
                psBook.setLong(1, trainId);
                try (ResultSet rs = psBook.executeQuery()) {
                    if (rs.next()) {
                        int bookingCount = rs.getInt(1);
                        if (bookingCount > 0) {
                            req.setAttribute("error", "Cannot delete train: there are " + bookingCount + " active bookings for upcoming schedules. Cancel bookings first.");
                            req.getRequestDispatcher("/admin/manage-trains.jsp").forward(req, resp);
                            return;
                        }
                    }
                }
            }

            // All checks passed — attempt deletion
            try (PreparedStatement psDel = conn.prepareStatement(SQL_DELETE_TRAIN)) {
                psDel.setLong(1, trainId);
                int affected = psDel.executeUpdate();
                if (affected == 0) {
                    // Train not found
                    req.setAttribute("error", "Train not found or already deleted.");
                    req.getRequestDispatcher("/admin/manage-trains.jsp").forward(req, resp);
                    return;
                }

                // Success — redirect to list with message
                String redirect = req.getContextPath() + "/admin/trains?deleted=1&trainId=" + trainId;
                resp.sendRedirect(redirect);
                return;
            } catch (SQLException delEx) {
                // Integrity constraint / FK issues or other SQL exceptions
                logger.error("Error deleting train id=" + trainId, delEx);
                String userMsg = "Failed to delete train due to database constraints. Ensure related data (routes, schedules, bookings) are removed first.";
                // Provide more specific message if integrity constraint
                if (delEx instanceof SQLIntegrityConstraintViolationException ||
                        (delEx.getMessage() != null && delEx.getMessage().toLowerCase().contains("foreign"))) {
                    userMsg = "Cannot delete train because related records exist (schedules, routes or bookings). Remove related items first.";
                }
                req.setAttribute("error", userMsg);
                req.getRequestDispatcher("/admin/manage-trains.jsp").forward(req, resp);
                return;
            }

        } catch (SQLException e) {
            logger.error("Database error while attempting to delete train id=" + trainId, e);
            req.setAttribute("error", "Internal server error while deleting train. Please try again later.");
            req.getRequestDispatcher("/admin/manage-trains.jsp").forward(req, resp);
        }
    }

    // disallow GET for deletion to avoid accidental deletes; redirect to list
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.sendRedirect(req.getContextPath() + "/admin/trains");
    }

    private static String safeTrim(String s) {
        return s == null ? null : s.trim();
    }
}
