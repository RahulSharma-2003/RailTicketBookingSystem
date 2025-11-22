package com.railwaybooking.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.Objects;

/**
 * Payment model for Rail Ticket Booking System.
 *
 * Maps to the `payments` table:
 *  - payment_id (BIGINT)
 *  - booking_id (BIGINT)
 *  - amount (DECIMAL)
 *  - payment_method (VARCHAR)     -- e.g., CARD, UPI, WALLET, REFUND
 *  - provider_reference (VARCHAR) -- external gateway reference or our generated one
 *  - status (VARCHAR)             -- PENDING, SUCCESS, FAILED, REFUNDED, etc.
 *  - paid_at (TIMESTAMP)          -- time payment was completed (nullable)
 *  - created_at (TIMESTAMP)       -- when record was created
 */
public class Payment implements Serializable {
    private static final long serialVersionUID = 1L;

    private long paymentId;
    private long bookingId;
    private BigDecimal amount;
    private String paymentMethod;
    private String providerReference;
    private String status;
    private Timestamp paidAt;
    private Timestamp createdAt;

    public Payment() {}

    public Payment(long paymentId, long bookingId, BigDecimal amount, String paymentMethod,
                   String providerReference, String status, Timestamp paidAt, Timestamp createdAt) {
        this.paymentId = paymentId;
        this.bookingId = bookingId;
        this.amount = amount;
        this.paymentMethod = paymentMethod;
        this.providerReference = providerReference;
        this.status = status;
        this.paidAt = paidAt;
        this.createdAt = createdAt;
    }

    public long getPaymentId() {
        return paymentId;
    }

    public Payment setPaymentId(long paymentId) {
        this.paymentId = paymentId;
        return this;
    }

    public long getBookingId() {
        return bookingId;
    }

    public Payment setBookingId(long bookingId) {
        this.bookingId = bookingId;
        return this;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Payment setAmount(BigDecimal amount) {
        this.amount = amount;
        return this;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public Payment setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
        return this;
    }

    public String getProviderReference() {
        return providerReference;
    }

    public Payment setProviderReference(String providerReference) {
        this.providerReference = providerReference;
        return this;
    }

    public String getStatus() {
        return status;
    }

    public Payment setStatus(String status) {
        this.status = status;
        return this;
    }

    public Timestamp getPaidAt() {
        return paidAt;
    }

    public Payment setPaidAt(Timestamp paidAt) {
        this.paidAt = paidAt;
        return this;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public Payment setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
        return this;
    }

    // Convenience helpers
    public boolean isPending() {
        return status != null && "PENDING".equalsIgnoreCase(status);
    }

    public boolean isSuccess() {
        return status != null && "SUCCESS".equalsIgnoreCase(status);
    }

    public boolean isFailed() {
        return status != null && "FAILED".equalsIgnoreCase(status);
    }

    public boolean isRefunded() {
        return status != null && "REFUNDED".equalsIgnoreCase(status);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        Payment payment = (Payment) o;
        if (this.paymentId != 0 || payment.paymentId != 0) {
            return this.paymentId == payment.paymentId;
        }
        return this.bookingId == payment.bookingId
                && Objects.equals(this.providerReference, payment.providerReference)
                && Objects.equals(this.amount, payment.amount);
    }

    @Override
    public int hashCode() {
        if (this.paymentId != 0) {
            return Long.hashCode(this.paymentId);
        }
        return Objects.hash(bookingId, providerReference, amount);
    }

    @Override
    public String toString() {
        return "Payment{" +
                "paymentId=" + paymentId +
                ", bookingId=" + bookingId +
                ", amount=" + amount +
                ", paymentMethod='" + paymentMethod + '\'' +
                ", providerReference='" + providerReference + '\'' +
                ", status='" + status + '\'' +
                ", paidAt=" + paidAt +
                ", createdAt=" + createdAt +
                '}';
    }
}
