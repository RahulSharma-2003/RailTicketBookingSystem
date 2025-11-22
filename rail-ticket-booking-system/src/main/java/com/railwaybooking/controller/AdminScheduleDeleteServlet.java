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
 * AdminScheduleDeleteServlet - safely deletes a schedule if no active bookings exist.
 *
 * POST /admin/schedules/delete
 *
 * Request params:
 *   - scheduleId (long) required
 *
 * Behavior:
 *  - Only ADMIN may perform deletion.
 *  - Checks for bookings with status CONFIRMED or PENDING for this schedule and refuses deletion if any exist.
 *  - Attempts deletion and handles integrity constraint errors.
 *  - Redirects to /admin/schedules with message on success, or forwards back to manage JSP with error on failure.
 */
@WebServlet(name = "AdminScheduleDeleteServlet", urlPatterns = {"/admin/schedules/delete"})
public class AdminScheduleDeleteServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(AdminScheduleDeleteServlet.class);

    private DataSource dataSource;

    // Count bookings for schedule that are active (CONFIRMED / PENDING)
    private static final String SQL_COUNT_ACTIVE_BOOKINGS_FOR_SCHEDULE =
            "SELECT COUNT(*) FROM bookings WHERE schedule_id = ? AND status IN ('CONFIRMED','PENDING')";

    // Optional: check if travel_date already passed (deny deleting past schedules)
    private static final String SQL_SELECT_TRAVEL_DATE =
            "SELECT travel_date FROM schedules WHERE schedule_id = ? LIMIT 1";

    // Delete schedule
    private static final String SQL_DELETE_SCHEDULE =
            "DELETE FROM schedules WHERE schedule_id = ?";

    @Override
    public void init() throws ServletException {
        super.init();
        try {
            this.dataSource = DBConnection.getDataSource();
        } catch (Exception e) {
            logger.error("Failed to obtain DataSource in AdminScheduleDeleteServlet.init()", e);
            throw new ServletException("Database initialization error", e);
        }
    }

    // Disallow GET for deletion to avoid accidental deletes; redirect to list
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.sendRedirect(req.getContextPath() + "/admin/schedules");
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

        String scheduleIdStr = safeTrim(req.getParameter("scheduleId"));
        if (scheduleIdStr == null || scheduleIdStr.isEmpty()) {
            req.setAttribute("error", "Missing scheduleId parameter.");
            req.getRequestDispatcher("/admin/manage-schedules.jsp").forward(req, resp);
            return;
        }

        long scheduleId;
        try {
            scheduleId = Long.parseLong(scheduleIdStr);
        } catch (NumberFormatException e) {
            req.setAttribute("error", "Invalid scheduleId parameter.");
            req.getRequestDispatcher("/admin/manage-schedules.jsp").forward(req, resp);
            return;
        }

        try (Connection conn = dataSource.getConnection()) {

            // Optional: check if travel_date is in the past and deny deleting past schedules (policy)
            try (PreparedStatement psDate = conn.prepareStatement(SQL_SELECT_TRAVEL_DATE)) {
                psDate.setLong(1, scheduleId);
                try (ResultSet rs = psDate.executeQuery()) {
                    if (rs.next()) {
                        Date travelDate = rs.getDate("travel_date");
                        if (travelDate != null) {
                            // if travel date already passed, we typically don't delete historical schedules
                            // Uncomment below block if you want to prevent deleting past schedules:
                            /*
                            if (travelDate.before(new java.util.Date())) {
                                req.setAttribute("error", "Cannot delete schedule: travel date has already passed.");
                                req.getRequestDispatcher("/admin/manage-schedules.jsp").forward(req, resp);
                                return;
                            }
                            */
                        }
                    } else {
                        req.setAttribute("error", "Schedule not found.");
                        req.getRequestDispatcher("/admin/manage-schedules.jsp").forward(req, resp);
                        return;
                    }
                }
            }

            // Check active bookings for the schedule
            try (PreparedStatement psCount = conn.prepareStatement(SQL_COUNT_ACTIVE_BOOKINGS_FOR_SCHEDULE)) {
                psCount.setLong(1, scheduleId);
                try (ResultSet rs = psCount.executeQuery()) {
                    if (rs.next()) {
                        int bookingCount = rs.getInt(1);
                        if (bookingCount > 0) {
                            req.setAttribute("error", "Cannot delete schedule: there are " + bookingCount + " active bookings (CONFIRMED/PENDING). Cancel or remove bookings first.");
                            req.getRequestDispatcher("/admin/manage-schedules.jsp").forward(req, resp);
                            return;
                        }
                    }
                }
            }

            // No active bookings — attempt deletion
            try (PreparedStatement psDel = conn.prepareStatement(SQL_DELETE_SCHEDULE)) {
                psDel.setLong(1, scheduleId);
                int affected = psDel.executeUpdate();
                if (affected == 0) {
                    req.setAttribute("error", "Schedule not found or already deleted.");
                    req.getRequestDispatcher("/admin/manage-schedules.jsp").forward(req, resp);
                    return;
                }

                // Success — redirect back with success flag
                resp.sendRedirect(req.getContextPath() + "/admin/schedules?deleted=1&scheduleId=" + scheduleId);
                return;
            } catch (SQLException delEx) {
                logger.error("Error deleting schedule id=" + scheduleId, delEx);
                String userMsg = "Failed to delete schedule due to database constraints. Ensure related data are removed first.";
                if (delEx instanceof SQLIntegrityConstraintViolationException ||
                        (delEx.getMessage() != null && delEx.getMessage().toLowerCase().contains("foreign"))) {
                    userMsg = "Cannot delete schedule because related records exist. Remove related items first.";
                }
                req.setAttribute("error", userMsg);
                req.getRequestDispatcher("/admin/manage-schedules.jsp").forward(req, resp);
                return;
            }

        } catch (SQLException e) {
            logger.error("Database error while attempting to delete schedule id=" + scheduleId, e);
            req.setAttribute("error", "Internal server error while deleting schedule. Please try again later.");
            req.getRequestDispatcher("/admin/manage-schedules.jsp").forward(req, resp);
        }
    }

    private static String safeTrim(String s) {
        return s == null ? null : s.trim();
    }
}
