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
import java.util.UUID;

/**
 * PaymentServlet - handles simulated payments for bookings.
 *
 * Endpoint: POST /payment
 *
 * Expected parameters:
 *   - bookingId (long)   : required
 *   - amount   (decimal) : optional (if omitted, uses booking.fare_total)
 *   - method   (string)  : e.g. CARD, UPI, WALLET (required)
 *
 * Behavior (simplified / simulative):
 *  - Validates user/session and ownership (or ADMIN).
 *  - Inserts a payments record with status = PENDING.
 *  - Simulates payment gateway call (synchronous here) and updates status to SUCCESS or FAILED.
 *  - On SUCCESS: sets payments.paid_at = NOW() and marks booking.status = CONFIRMED (if not already).
 *  - On failure: leaves booking as-is and sets payment status = FAILED.
 *
 * IMPORTANT:
 *  - Replace the "simulate payment" section with real gateway integration in production.
 *  - Consider CSRF protection and stronger validation in production.
 */
@WebServlet(name = "PaymentServlet", urlPatterns = {"/payment"})
public class PaymentServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(PaymentServlet.class);

    private static final String SQL_SELECT_BOOKING_FOR_UPDATE =
            "SELECT booking_id, user_id, train_id, schedule_id, seats_booked, fare_total, status " +
            "FROM bookings WHERE booking_id = ? FOR UPDATE";

    private static final String SQL_INSERT_PAYMENT =
            "INSERT INTO payments (booking_id, amount, payment_method, provider_reference, status, paid_at) " +
            "VALUES (?, ?, ?, ?, ?, ?)";
    // We'll insert with paid_at = NULL for PENDING initially, then update on success.

    private static final String SQL_UPDATE_PAYMENT_STATUS =
            "UPDATE payments SET status = ?, provider_reference = ?, paid_at = ? WHERE payment_id = ?";

    private static final String SQL_UPDATE_BOOKING_TO_CONFIRMED =
            "UPDATE bookings SET status = 'CONFIRMED' WHERE booking_id = ? AND status <> 'CONFIRMED'";

    private DataSource dataSource;

    @Override
    public void init() throws ServletException {
        super.init();
        try {
            this.dataSource = DBConnection.getDataSource();
        } catch (Exception e) {
            logger.error("Failed to obtain DataSource in PaymentServlet.init()", e);
            throw new ServletException("Database initialization error", e);
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // For simplicity: forward to payment page or show an error.
        req.getRequestDispatcher("/payment.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // require login
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("user") == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        User currentUser = (User) session.getAttribute("user");

        String bookingIdParam = safeTrim(req.getParameter("bookingId"));
        String amountParam = safeTrim(req.getParameter("amount"));
        String method = safeTrim(req.getParameter("method"));

        if (bookingIdParam == null || bookingIdParam.isEmpty() || method == null || method.isEmpty()) {
            req.setAttribute("error", "Missing payment parameters.");
            req.getRequestDispatcher("/payment.jsp").forward(req, resp);
            return;
        }

        long bookingId;
        try {
            bookingId = Long.parseLong(bookingIdParam);
        } catch (NumberFormatException ex) {
            req.setAttribute("error", "Invalid bookingId.");
            req.getRequestDispatcher("/payment.jsp").forward(req, resp);
            return;
        }

        BigDecimal amount = null;
        if (amountParam != null && !amountParam.isEmpty()) {
            try {
                amount = new BigDecimal(amountParam);
                if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                    req.setAttribute("error", "Amount must be positive.");
                    req.getRequestDispatcher("/payment.jsp").forward(req, resp);
                    return;
                }
            } catch (NumberFormatException ex) {
                req.setAttribute("error", "Invalid amount format.");
                req.getRequestDispatcher("/payment.jsp").forward(req, resp);
                return;
            }
        }

        // Start transactional flow
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);

            try (PreparedStatement psSel = conn.prepareStatement(SQL_SELECT_BOOKING_FOR_UPDATE)) {
                psSel.setLong(1, bookingId);
                try (ResultSet rs = psSel.executeQuery()) {
                    if (!rs.next()) {
                        conn.rollback();
                        req.setAttribute("error", "Booking not found.");
                        req.getRequestDispatcher("/payment.jsp").forward(req, resp);
                        return;
                    }

                    int bookingUserId = rs.getInt("user_id");
                    BigDecimal bookingFareTotal = rs.getBigDecimal("fare_total");
                    String bookingStatus = rs.getString("status");

                    // Authorization: only owner or admin
                    boolean isOwner = bookingUserId == currentUser.getUserId();
                    boolean isAdmin = "ADMIN".equalsIgnoreCase(currentUser.getRole());
                    if (!isOwner && !isAdmin) {
                        conn.rollback();
                        req.setAttribute("error", "You are not authorized to pay for this booking.");
                        req.getRequestDispatcher("/payment.jsp").forward(req, resp);
                        return;
                    }

                    // If amount not provided, use booking fare_total
                    if (amount == null) {
                        amount = bookingFareTotal != null ? bookingFareTotal : BigDecimal.ZERO;
                    }

                    // 1) Insert a payment row with status = PENDING (paid_at = NULL)
                    long paymentId;
                    String providerRef = "INIT-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
                    try (PreparedStatement psInsert = conn.prepareStatement(SQL_INSERT_PAYMENT, Statement.RETURN_GENERATED_KEYS)) {
                        psInsert.setLong(1, bookingId);
                        psInsert.setBigDecimal(2, amount);
                        psInsert.setString(3, method.toUpperCase());
                        psInsert.setString(4, providerRef);
                        psInsert.setString(5, "PENDING");
                        psInsert.setTimestamp(6, null); // paid_at null for pending
                        int affected = psInsert.executeUpdate();
                        if (affected == 0) {
                            conn.rollback();
                            req.setAttribute("error", "Failed to create payment record.");
                            req.getRequestDispatcher("/payment.jsp").forward(req, resp);
                            return;
                        }
                        try (ResultSet gen = psInsert.getGeneratedKeys()) {
                            if (gen.next()) paymentId = gen.getLong(1);
                            else {
                                conn.rollback();
                                req.setAttribute("error", "Failed to create payment record (no id).");
                                req.getRequestDispatcher("/payment.jsp").forward(req, resp);
                                return;
                            }
                        }
                    }

                    // 2) Simulate payment gateway call
                    // In production, replace this block with real gateway integration and handle callbacks/webhooks.
                    boolean paymentSuccess = simulatePaymentGateway(amount, method, bookingId, paymentId);

                    // provider reference for final result
                    String finalProviderRef = "GW-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);

                    if (paymentSuccess) {
                        // update payment to SUCCESS, set paid_at = NOW()
                        try (PreparedStatement psUpdate = conn.prepareStatement(SQL_UPDATE_PAYMENT_STATUS)) {
                            psUpdate.setString(1, "SUCCESS");
                            psUpdate.setString(2, finalProviderRef);
                            psUpdate.setTimestamp(3, new Timestamp(System.currentTimeMillis()));
                            psUpdate.setLong(4, paymentId);
                            psUpdate.executeUpdate();
                        }

                        // Optionally set booking status to CONFIRMED if it isn't already
                        try (PreparedStatement psConf = conn.prepareStatement(SQL_UPDATE_BOOKING_TO_CONFIRMED)) {
                            psConf.setLong(1, bookingId);
                            psConf.executeUpdate();
                        }

                        conn.commit();
                        logger.info("Payment SUCCESS: paymentId={}, bookingId={}, userId={}, amount={}, method={}",
                                paymentId, bookingId, currentUser.getUserId(), amount, method);

                        // Redirect to a success page
                        String redirect = req.getContextPath() + "/payment-success?bookingId=" + bookingId + "&paymentId=" + paymentId;
                        resp.sendRedirect(redirect);
                        return;

                    } else {
                        // Update payment to FAILED
                        try (PreparedStatement psUpdate = conn.prepareStatement(SQL_UPDATE_PAYMENT_STATUS)) {
                            psUpdate.setString(1, "FAILED");
                            psUpdate.setString(2, finalProviderRef);
                            psUpdate.setTimestamp(3, new Timestamp(System.currentTimeMillis()));
                            psUpdate.setLong(4, paymentId);
                            psUpdate.executeUpdate();
                        }

                        conn.commit(); // commit failed payment record update
                        logger.warn("Payment FAILED: paymentId={}, bookingId={}, userId={}, amount={}, method={}",
                                paymentId, bookingId, currentUser.getUserId(), amount, method);

                        req.setAttribute("error", "Payment failed. Please try another payment method.");
                        req.getRequestDispatcher("/payment.jsp").forward(req, resp);
                        return;
                    }
                }
            } catch (SQLException ex) {
                try {
                    conn.rollback();
                } catch (SQLException rb) {
                    logger.error("Rollback failed after payment exception", rb);
                }
                logger.error("Database error during payment for bookingId={}", bookingId, ex);
                req.setAttribute("error", "Internal error while processing payment. Please try again later.");
                req.getRequestDispatcher("/payment.jsp").forward(req, resp);
                return;
            } finally {
                try {
                    conn.setAutoCommit(true);
                } catch (SQLException e) {
                    logger.debug("Failed to reset autoCommit", e);
                }
            }
        } catch (SQLException e) {
            logger.error("Unable to obtain DB connection for payment", e);
            req.setAttribute("error", "Internal error while processing payment. Please try again later.");
            req.getRequestDispatcher("/payment.jsp").forward(req, resp);
        }
    }

    /**
     * Simulates a payment gateway.
     * Replace with real integration; this sample simply returns true (success) for CARD and UPI,
     * and false for unknown/unsupported methods — this is arbitrary and for local testing only.
     */
    private boolean simulatePaymentGateway(BigDecimal amount, String method, long bookingId, long paymentId) {
        // Simple deterministic simulation to help testing:
        String m = method == null ? "" : method.trim().toUpperCase();
        switch (m) {
            case "CARD":
            case "UPI":
            case "WALLET":
                // pretend success
                return true;
            default:
                // treat unknown methods as failed
                return false;
        }
    }

    private static String safeTrim(String s) {
        return s == null ? null : s.trim();
    }
}
