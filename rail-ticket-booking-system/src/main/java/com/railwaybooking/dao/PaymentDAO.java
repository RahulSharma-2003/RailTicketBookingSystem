package com.railwaybooking.dao;

import com.railwaybooking.model.Payment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * PaymentDAO - Data Access Object for the `payments` table.
 *
 * Responsibilities:
 *  - CRUD for payments
 *  - Helpers to create payments within transactions (accepts Connection)
 *  - Query latest payment for a booking
 *
 * Methods throw SQLException — callers (servlets/services) should handle/log them.
 *
 * Expected table columns:
 *  payment_id, booking_id, amount, payment_method, provider_reference, status, paid_at, created_at
 */
public class PaymentDAO {
    private static final Logger logger = LoggerFactory.getLogger(PaymentDAO.class);

    private final DataSource dataSource;

    private static final String SQL_FIND_BY_ID =
            "SELECT payment_id, booking_id, amount, payment_method, provider_reference, status, paid_at, created_at " +
            "FROM payments WHERE payment_id = ? LIMIT 1";

    private static final String SQL_LIST_BY_BOOKING_ID =
            "SELECT payment_id, booking_id, amount, payment_method, provider_reference, status, paid_at, created_at " +
            "FROM payments WHERE booking_id = ? ORDER BY payment_id DESC";

    private static final String SQL_INSERT =
            "INSERT INTO payments (booking_id, amount, payment_method, provider_reference, status, paid_at) " +
            "VALUES (?, ?, ?, ?, ?, ?)";

    private static final String SQL_UPDATE_STATUS =
            "UPDATE payments SET status = ?, provider_reference = ?, paid_at = ? WHERE payment_id = ?";

    private static final String SQL_FIND_LATEST_BY_BOOKING_ID =
            "SELECT payment_id, booking_id, amount, payment_method, provider_reference, status, paid_at, created_at " +
            "FROM payments WHERE booking_id = ? ORDER BY payment_id DESC LIMIT 1";

    private static final String SQL_LIST_ALL =
            "SELECT payment_id, booking_id, amount, payment_method, provider_reference, status, paid_at, created_at " +
            "FROM payments ORDER BY created_at DESC";

    public PaymentDAO(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Find payment by id.
     */
    public Optional<Payment> findById(long paymentId) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_ID)) {
            ps.setLong(1, paymentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return Optional.of(mapRow(rs));
                return Optional.empty();
            }
        }
    }

    /**
     * List payments for a booking (most recent first).
     */
    public List<Payment> listByBookingId(long bookingId) throws SQLException {
        List<Payment> list = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_LIST_BY_BOOKING_ID)) {
            ps.setLong(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapRow(rs));
            }
        }
        return list;
    }

    /**
     * Create a payment (non-transactional convenience method).
     * Returns generated payment_id.
     */
    public long create(Payment payment) throws SQLException {
        try (Connection conn = dataSource.getConnection()) {
            return create(conn, payment);
        }
    }

    /**
     * Create a payment using the provided Connection (transactional flows).
     * Caller is responsible for commit/rollback and closing the connection.
     *
     * The `paid_at` parameter may be null for PENDING payments.
     */
    public long create(Connection conn, Payment payment) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, payment.getBookingId());
            ps.setBigDecimal(2, payment.getAmount() != null ? payment.getAmount() : BigDecimal.ZERO);
            ps.setString(3, payment.getPaymentMethod());
            ps.setString(4, payment.getProviderReference());
            ps.setString(5, payment.getStatus());
            if (payment.getPaidAt() != null) ps.setTimestamp(6, payment.getPaidAt());
            else ps.setTimestamp(6, null);

            int affected = ps.executeUpdate();
            if (affected == 0) {
                throw new SQLException("Creating payment failed, no rows affected.");
            }
            try (ResultSet gk = ps.getGeneratedKeys()) {
                if (gk.next()) {
                    long id = gk.getLong(1);
                    payment.setPaymentId(id);
                    return id;
                } else {
                    throw new SQLException("Creating payment failed, no ID obtained.");
                }
            }
        }
    }

    /**
     * Update payment status and provider_reference/paid_at.
     * Non-transactional convenience method.
     */
    public boolean updateStatus(long paymentId, String status, String providerReference, Timestamp paidAt) throws SQLException {
        try (Connection conn = dataSource.getConnection()) {
            return updateStatus(conn, paymentId, status, providerReference, paidAt);
        }
    }

    /**
     * Update payment status using provided connection (transactional).
     */
    public boolean updateStatus(Connection conn, long paymentId, String status, String providerReference, Timestamp paidAt) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(SQL_UPDATE_STATUS)) {
            ps.setString(1, status);
            ps.setString(2, providerReference);
            if (paidAt != null) ps.setTimestamp(3, paidAt);
            else ps.setTimestamp(3, null);
            ps.setLong(4, paymentId);
            int updated = ps.executeUpdate();
            return updated > 0;
        }
    }

    /**
     * Find the latest payment for a booking (by payment_id desc).
     */
    public Optional<Payment> findLatestByBookingId(long bookingId) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_LATEST_BY_BOOKING_ID)) {
            ps.setLong(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return Optional.of(mapRow(rs));
                return Optional.empty();
            }
        }
    }

    /**
     * List all payments (admin).
     */
    public List<Payment> listAll() throws SQLException {
        List<Payment> list = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_LIST_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(mapRow(rs));
        }
        return list;
    }

    // -------------------------
    // Internal mapper
    // -------------------------
    private Payment mapRow(ResultSet rs) throws SQLException {
        Payment p = new Payment();
        p.setPaymentId(rs.getLong("payment_id"));
        p.setBookingId(rs.getLong("booking_id"));
        BigDecimal amt = rs.getBigDecimal("amount");
        if (amt != null) p.setAmount(amt);
        p.setPaymentMethod(rs.getString("payment_method"));
        p.setProviderReference(rs.getString("provider_reference"));
        p.setStatus(rs.getString("status"));
        p.setPaidAt(rs.getTimestamp("paid_at"));
        p.setCreatedAt(rs.getTimestamp("created_at"));
        return p;
    }
}
