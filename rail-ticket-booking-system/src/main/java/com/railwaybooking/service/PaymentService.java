package com.railwaybooking.service;

import com.railwaybooking.dao.BookingDAO;
import com.railwaybooking.dao.PaymentDAO;
import com.railwaybooking.model.Payment;
import com.railwaybooking.util.DBConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

/**
 * PaymentService - business logic for payments.
 *
 * Responsibilities:
 *  - create payment records (PENDING)
 *  - process payment result (mark SUCCESS/FAILED and update booking status when appropriate)
 *  - issue refunds (create REFUNDED payment record and optionally update booking status)
 *  - simple wrappers around PaymentDAO + BookingDAO with transactional behavior where needed
 *
 * Notes:
 *  - Replace simulateIntegration(...) with real gateway integration or webhook handling.
 *  - Methods throw SQLException for the caller to handle; callers (servlets/controllers) should
 *    handle mapping to HTTP responses and user-visible messages.
 */
public class PaymentService {
    private static final Logger logger = LoggerFactory.getLogger(PaymentService.class);

    private final DataSource dataSource;
    private final PaymentDAO paymentDAO;
    private final BookingDAO bookingDAO;

    /**
     * Default constructor - uses DBConnection.getDataSource()
     */
    public PaymentService() {
        this.dataSource = DBConnection.getDataSource();
        this.paymentDAO = new PaymentDAO(this.dataSource);
        this.bookingDAO = new BookingDAO(this.dataSource);
    }

    /**
     * Constructor for injecting DAOs (useful for testing).
     */
    public PaymentService(DataSource ds, PaymentDAO paymentDAO, BookingDAO bookingDAO) {
        this.dataSource = ds;
        this.paymentDAO = paymentDAO;
        this.bookingDAO = bookingDAO;
    }

    /**
     * Create a payment record with status = PENDING.
     *
     * This is a convenience method that opens its own connection and returns the created Payment with id populated.
     *
     * @param bookingId booking id
     * @param amount amount to charge
     * @param method payment method (CARD/UPI/WALLET, etc.)
     * @param providerReference initial provider reference or null
     * @return created Payment (with paymentId set)
     * @throws SQLException on DB errors
     */
    public Payment createPendingPayment(long bookingId, BigDecimal amount, String method, String providerReference) throws SQLException {
        if (bookingId <= 0) throw new IllegalArgumentException("invalid bookingId");
        if (amount == null || amount.compareTo(BigDecimal.ZERO) < 0) throw new IllegalArgumentException("invalid amount");
        if (method == null || method.isBlank()) method = "UNKNOWN";

        Payment p = new Payment();
        p.setBookingId(bookingId);
        p.setAmount(amount);
        p.setPaymentMethod(method.toUpperCase());
        p.setProviderReference(providerReference);
        p.setStatus("PENDING");
        p.setPaidAt(null);
        long id = paymentDAO.create(p);
        p.setPaymentId(id);
        logger.info("Created PENDING payment id={} bookingId={} amount={} method={}", id, bookingId, amount, method);
        return p;
    }

    /**
     * Process a completed payment (called by synchronous flow or webhook).
     *
     * This method updates the payment status to SUCCESS or FAILED, sets provider_reference and paid_at,
     * and if the payment succeeded, it marks the booking as CONFIRMED (if not already).
     *
     * All operations are performed transactionally.
     *
     * @param paymentId id of the payment record created earlier
     * @param success true if payment succeeded
     * @param providerReference provider reference (gateway id)
     * @param paidAt timestamp when payment was settled (nullable => now)
     * @return true if processing succeeded (DB updated)
     * @throws SQLException on DB errors
     */
    public boolean processPaymentResult(long paymentId, boolean success, String providerReference, Timestamp paidAt) throws SQLException {
        if (paymentId <= 0) throw new IllegalArgumentException("invalid paymentId");
        if (providerReference == null) providerReference = "GW-UNKNOWN";

        Connection conn = null;
        try {
            conn = dataSource.getConnection();
            conn.setAutoCommit(false);

            Timestamp finalPaidAt = (paidAt != null) ? paidAt : new Timestamp(System.currentTimeMillis());

            String status = success ? "SUCCESS" : "FAILED";
            boolean updated = paymentDAO.updateStatus(conn, paymentId, status, providerReference, finalPaidAt);
            if (!updated) {
                conn.rollback();
                logger.warn("Failed to update payment status for paymentId={}", paymentId);
                return false;
            }

            if (success) {
                // find payment to know bookingId
                Optional<Payment> maybe = paymentDAO.findById(paymentId);
                if (maybe.isEmpty()) {
                    conn.rollback();
                    throw new SQLException("Payment record not found after update: " + paymentId);
                }
                long bookingId = maybe.get().getBookingId();

                // Mark booking as CONFIRMED if not already
                boolean bookingUpdated = bookingDAO.updateStatus(conn, bookingId, "CONFIRMED", "Payment successful (paymentId=" + paymentId + ")");
                if (!bookingUpdated) {
                    // It's possible booking is already CONFIRMED; we treat that as OK.
                    logger.info("Booking status may not have changed (bookingId={}) — update returned false", bookingId);
                }
            }

            conn.commit();
            logger.info("Processed payment result paymentId={} success={}", paymentId, success);
            return true;
        } catch (SQLException | RuntimeException ex) {
            if (conn != null) {
                try { conn.rollback(); } catch (SQLException e) { logger.error("Rollback failed", e); }
            }
            logger.error("Error processing payment result paymentId=" + paymentId, ex);
            throw ex;
        } finally {
            if (conn != null) {
                try { conn.setAutoCommit(true); conn.close(); } catch (SQLException e) { logger.warn("Failed to close connection", e); }
            }
        }
    }

    /**
     * Issue a refund for a booking. This creates a REFUNDED payment record and optionally
     * marks the booking as REFUNDED. The operation is performed transactionally.
     *
     * Note: actual money transfer must be performed with the payment gateway separately.
     *
     * @param bookingId booking to refund
     * @param amount refund amount (if null, uses full amount from latest payment or zero)
     * @param providerReference external provider reference for refund (optional)
     * @param markBookingRefunded whether to set booking.status = REFUNDED
     * @return created Payment (refund) with id set
     * @throws SQLException on DB errors
     */
    public Payment refund(long bookingId, BigDecimal amount, String providerReference, boolean markBookingRefunded) throws SQLException {
        if (bookingId <= 0) throw new IllegalArgumentException("invalid bookingId");

        Connection conn = null;
        try {
            conn = dataSource.getConnection();
            conn.setAutoCommit(false);

            // If amount not provided, try to use latest payment amount (best-effort)
            if (amount == null) {
                Optional<Payment> latest = paymentDAO.findLatestByBookingId(bookingId);
                if (latest.isPresent() && latest.get().getAmount() != null) {
                    amount = latest.get().getAmount();
                } else {
                    amount = BigDecimal.ZERO;
                }
            }

            if (providerReference == null) providerReference = "REFUND-" + System.currentTimeMillis();

            Payment refund = new Payment();
            refund.setBookingId(bookingId);
            refund.setAmount(amount);
            refund.setPaymentMethod("REFUND");
            refund.setProviderReference(providerReference);
            refund.setStatus("REFUNDED");
            refund.setPaidAt(new Timestamp(System.currentTimeMillis()));

            long refundId = paymentDAO.create(conn, refund);
            refund.setPaymentId(refundId);

            if (markBookingRefunded) {
                boolean ok = bookingDAO.updateStatus(conn, bookingId, "REFUNDED", "Refund issued (paymentId=" + refundId + ")");
                if (!ok) {
                    logger.warn("Could not mark booking REFUNDED for bookingId={}", bookingId);
                }
            }

            conn.commit();
            logger.info("Refund created paymentId={} bookingId={} amount={}", refundId, bookingId, amount);
            return refund;
        } catch (SQLException | RuntimeException ex) {
            if (conn != null) {
                try { conn.rollback(); } catch (SQLException e) { logger.error("Rollback failed", e); }
            }
            logger.error("Error issuing refund for bookingId=" + bookingId, ex);
            throw ex;
        } finally {
            if (conn != null) {
                try { conn.setAutoCommit(true); conn.close(); } catch (SQLException e) { logger.warn("Failed to close connection", e); }
            }
        }
    }

    /**
     * Get latest payment for a booking.
     *
     * @param bookingId booking id
     * @return Optional<Payment>
     * @throws SQLException on DB errors
     */
    public Optional<Payment> getLatestPaymentForBooking(long bookingId) throws SQLException {
        return paymentDAO.findLatestByBookingId(bookingId);
    }

    /**
     * List payments for a booking.
     *
     * @param bookingId booking id
     * @return list of payments (may be empty)
     * @throws SQLException on DB errors
     */
    public List<Payment> listPaymentsForBooking(long bookingId) throws SQLException {
        return paymentDAO.listByBookingId(bookingId);
    }

    /**
     * Admin: list all payments.
     *
     * @return list of payments
     * @throws SQLException on DB errors
     */
    public List<Payment> listAllPayments() throws SQLException {
        return paymentDAO.listAll();
    }

    // -----------------------
    // Helpers for simulation/testing (not for production)
    // -----------------------

    /**
     * Simulate a synchronous gateway call. In production you should remove this method
     * and integrate with a real payment gateway and webhook/callback handling.
     *
     * This method simply accepts CARD/UPI/WALLET and fails otherwise.
     */
    public static boolean simulateIntegration(BigDecimal amount, String method) {
        if (method == null) return false;
        String m = method.trim().toUpperCase();
        switch (m) {
            case "CARD":
            case "UPI":
            case "WALLET":
                return true;
            default:
                return false;
        }
    }
}
