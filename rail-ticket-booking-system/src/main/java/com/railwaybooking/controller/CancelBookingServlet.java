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
import java.sql.*;
import java.time.LocalDate;

/**
 * CancelBookingServlet - cancels an existing booking transactionally.
 *
 * URL mappings: /cancel and /cancel-booking
 *
 * Use POST in production (CSRF protection). GET is supported for convenience.
 */
@WebServlet(name = "CancelBookingServlet", urlPatterns = {"/cancel", "/cancel-booking"})
public class CancelBookingServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(CancelBookingServlet.class);

    private static final String SQL_SELECT_BOOKING_FOR_UPDATE =
            "SELECT b.booking_id, b.user_id, b.schedule_id, b.train_id, b.seats_booked, b.fare_total, b.status, " +
            "       s.travel_date, s.available_seats " +
            "FROM bookings b " +
            "JOIN schedules s ON b.schedule_id = s.schedule_id " +
            "WHERE b.booking_id = ? FOR UPDATE";

    private static final String SQL_UPDATE_SCHEDULE_INCREMENT =
            "UPDATE schedules SET available_seats = available_seats + ? WHERE schedule_id = ?";

    private static final String SQL_UPDATE_BOOKING_CANCEL =
            "UPDATE bookings SET status = 'CANCELLED', cancelled_at = NOW(), remarks = ? WHERE booking_id = ?";

    private static final String SQL_INSERT_REFUND_PAYMENT =
            "INSERT INTO payments (booking_id, amount, payment_method, provider_reference, status, paid_at) " +
            "VALUES (?, ?, ?, ?, ?, NOW())";

    private DataSource dataSource;

    @Override
    public void init() throws ServletException {
        super.init();
        try {
            this.dataSource = DBConnection.getDataSource();
        } catch (Exception e) {
            logger.error("Failed to obtain DataSource in CancelBookingServlet.init()", e);
            throw new ServletException("Unable to initialize database connection", e);
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // Support GET for convenience, but prefer POST (CSRF)
        doCancel(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        doCancel(req, resp);
    }

    private void doCancel(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // Ensure user logged in
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("user") == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        User currentUser = (User) session.getAttribute("user");

        String bookingIdStr = trim(req.getParameter("bookingId"));
        if (bookingIdStr == null || bookingIdStr.isEmpty()) {
            req.setAttribute("error", "Missing booking id.");
            req.getRequestDispatcher("/WEB-INF/views/my-bookings.jsp").forward(req, resp);
            return;
        }

        long bookingId;
        try {
            bookingId = Long.parseLong(bookingIdStr);
        } catch (NumberFormatException ex) {
            req.setAttribute("error", "Invalid booking id.");
            req.getRequestDispatcher("/WEB-INF/views/my-bookings.jsp").forward(req, resp);
            return;
        }

        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement psSelect = conn.prepareStatement(SQL_SELECT_BOOKING_FOR_UPDATE)) {
                psSelect.setLong(1, bookingId);

                try (ResultSet rs = psSelect.executeQuery()) {
                    if (!rs.next()) {
                        conn.rollback();
                        req.setAttribute("error", "Booking not found.");
                        req.getRequestDispatcher("/WEB-INF/views/my-bookings.jsp").forward(req, resp);
                        return;
                    }

                    long dbBookingId = rs.getLong("booking_id");
                    int bookingUserId = rs.getInt("user_id");
                    long scheduleId = rs.getLong("schedule_id");
                    int seatsBooked = rs.getInt("seats_booked");
                    BigDecimal fareTotal = rs.getBigDecimal("fare_total");
                    String status = rs.getString("status");
                    java.sql.Date travelDateSql = rs.getDate("travel_date");
                    int availableSeats = rs.getInt("available_seats");

                    boolean isOwner = (bookingUserId == currentUser.getUserId());
                    boolean isAdmin = "ADMIN".equalsIgnoreCase(currentUser.getRole());
                    if (!isOwner && !isAdmin) {
                        conn.rollback();
                        req.setAttribute("error", "You are not authorized to cancel this booking.");
                        req.getRequestDispatcher("/WEB-INF/views/my-bookings.jsp").forward(req, resp);
                        return;
                    }

                    if (!"CONFIRMED".equalsIgnoreCase(status)) {
                        conn.rollback();
                        req.setAttribute("error", "This booking cannot be cancelled (status=" + status + ").");
                        req.getRequestDispatcher("/WEB-INF/views/my-bookings.jsp").forward(req, resp);
                        return;
                    }

                    // Policy: disallow cancellation if travel date is before today.
                    LocalDate travelDate = (travelDateSql != null) ? travelDateSql.toLocalDate() : null;
                    if (travelDate != null && travelDate.isBefore(LocalDate.now())) {
                        conn.rollback();
                        req.setAttribute("error", "Cannot cancel booking: travel date has already passed.");
                        req.getRequestDispatcher("/WEB-INF/views/my-bookings.jsp").forward(req, resp);
                        return;
                    }

                    // Increment schedule available seats
                    try (PreparedStatement psUpdSched = conn.prepareStatement(SQL_UPDATE_SCHEDULE_INCREMENT)) {
                        psUpdSched.setInt(1, seatsBooked);
                        psUpdSched.setLong(2, scheduleId);
                        int updated = psUpdSched.executeUpdate();
                        if (updated == 0) {
                            conn.rollback();
                            req.setAttribute("error", "Failed to update schedule availability.");
                            req.getRequestDispatcher("/WEB-INF/views/my-bookings.jsp").forward(req, resp);
                            return;
                        }
                    }

                    // Update booking as cancelled
                    String remark = "Cancelled by " + currentUser.getEmail();
                    try (PreparedStatement psCancel = conn.prepareStatement(SQL_UPDATE_BOOKING_CANCEL)) {
                        psCancel.setString(1, remark);
                        psCancel.setLong(2, dbBookingId);
                        int cancelled = psCancel.executeUpdate();
                        if (cancelled == 0) {
                            conn.rollback();
                            req.setAttribute("error", "Failed to cancel booking.");
                            req.getRequestDispatcher("/WEB-INF/views/my-bookings.jsp").forward(req, resp);
                            return;
                        }
                    }

                    // Insert refund payment record (simulated full refund)
                    BigDecimal refundAmount = fareTotal != null ? fareTotal : BigDecimal.ZERO;
                    String providerRef = "REFUND-" + dbBookingId + "-" + System.currentTimeMillis();
                    try (PreparedStatement psRefund = conn.prepareStatement(SQL_INSERT_REFUND_PAYMENT)) {
                        psRefund.setLong(1, dbBookingId);
                        psRefund.setBigDecimal(2, refundAmount);
                        psRefund.setString(3, "REFUND");
                        psRefund.setString(4, providerRef);
                        psRefund.setString(5, "REFUNDED");
                        psRefund.executeUpdate();
                    }

                    // commit
                    conn.commit();

                    logger.info("Booking cancelled: bookingId={}, scheduleId={}, userId={}, seatsReturned={}, refund={}",
                            dbBookingId, scheduleId, bookingUserId, seatsBooked, refundAmount);

                    // Redirect to appropriate page
                    String redirect;
                    if (isAdmin) {
                        redirect = req.getContextPath() + "/admin/bookings?cancelled=true&bookingId=" + dbBookingId;
                    } else {
                        redirect = req.getContextPath() + "/my-bookings?cancelled=true&bookingId=" + dbBookingId;
                    }
                    resp.sendRedirect(redirect);
                    return;
                }
            } catch (SQLException e) {
                try { conn.rollback(); } catch (SQLException rb) { logger.error("Rollback failed", rb); }
                logger.error("Database error while cancelling bookingId={}", bookingId, e);
                req.setAttribute("error", "Internal server error while cancelling booking. Please try again later.");
                req.getRequestDispatcher("/WEB-INF/views/my-bookings.jsp").forward(req, resp);
                return;
            } finally {
                try { conn.setAutoCommit(true); } catch (SQLException e) { logger.warn("Failed to reset autoCommit", e); }
            }
        } catch (SQLException e) {
            logger.error("Unable to obtain DB connection to cancel bookingId={}", bookingId, e);
            req.setAttribute("error", "Internal server error. Please try again later.");
            req.getRequestDispatcher("/WEB-INF/views/my-bookings.jsp").forward(req, resp);
        }
    }

    private static String trim(String s) {
        return s == null ? null : s.trim();
    }
}
