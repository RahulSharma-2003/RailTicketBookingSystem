package com.railwaybooking.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.Objects;

/**
 * Booking model for Rail Ticket Booking System.
 *
 * Maps to the `bookings` table:
 *  - booking_id (BIGINT)
 *  - pnr (VARCHAR)
 *  - user_id (INT)
 *  - train_id (INT)
 *  - schedule_id (BIGINT)
 *  - source_station_code (VARCHAR)
 *  - dest_station_code (VARCHAR)
 *  - seats_booked (INT)
 *  - fare_per_seat (DECIMAL)
 *  - fare_total (DECIMAL)
 *  - status (ENUM)
 *  - booked_at (TIMESTAMP)
 *  - cancelled_at (TIMESTAMP)
 *  - remarks (VARCHAR)
 */
public class Booking implements Serializable {
    private static final long serialVersionUID = 1L;

    private long bookingId;
    private String pnr;
    private int userId;
    private int trainId;
    private long scheduleId;
    private String sourceStationCode;
    private String destStationCode;
    private int seatsBooked;
    private BigDecimal farePerSeat;
    private BigDecimal fareTotal;
    private String status; // CONFIRMED, CANCELLED, FAILED, REFUNDED
    private Timestamp bookedAt;
    private Timestamp cancelledAt;
    private String remarks;

    public Booking() { }

    public Booking(long bookingId, String pnr, int userId, int trainId, long scheduleId,
                   String sourceStationCode, String destStationCode, int seatsBooked,
                   BigDecimal farePerSeat, BigDecimal fareTotal, String status,
                   Timestamp bookedAt, Timestamp cancelledAt, String remarks) {
        this.bookingId = bookingId;
        this.pnr = pnr;
        this.userId = userId;
        this.trainId = trainId;
        this.scheduleId = scheduleId;
        this.sourceStationCode = sourceStationCode;
        this.destStationCode = destStationCode;
        this.seatsBooked = seatsBooked;
        this.farePerSeat = farePerSeat;
        this.fareTotal = fareTotal;
        this.status = status;
        this.bookedAt = bookedAt;
        this.cancelledAt = cancelledAt;
        this.remarks = remarks;
    }

    public long getBookingId() {
        return bookingId;
    }

    public Booking setBookingId(long bookingId) {
        this.bookingId = bookingId;
        return this;
    }

    public String getPnr() {
        return pnr;
    }

    public Booking setPnr(String pnr) {
        this.pnr = pnr;
        return this;
    }

    public int getUserId() {
        return userId;
    }

    public Booking setUserId(int userId) {
        this.userId = userId;
        return this;
    }

    public int getTrainId() {
        return trainId;
    }

    public Booking setTrainId(int trainId) {
        this.trainId = trainId;
        return this;
    }

    public long getScheduleId() {
        return scheduleId;
    }

    public Booking setScheduleId(long scheduleId) {
        this.scheduleId = scheduleId;
        return this;
    }

    public String getSourceStationCode() {
        return sourceStationCode;
    }

    public Booking setSourceStationCode(String sourceStationCode) {
        this.sourceStationCode = sourceStationCode;
        return this;
    }

    public String getDestStationCode() {
        return destStationCode;
    }

    public Booking setDestStationCode(String destStationCode) {
        this.destStationCode = destStationCode;
        return this;
    }

    public int getSeatsBooked() {
        return seatsBooked;
    }

    public Booking setSeatsBooked(int seatsBooked) {
        this.seatsBooked = seatsBooked;
        return this;
    }

    public BigDecimal getFarePerSeat() {
        return farePerSeat;
    }

    public Booking setFarePerSeat(BigDecimal farePerSeat) {
        this.farePerSeat = farePerSeat;
        return this;
    }

    public BigDecimal getFareTotal() {
        return fareTotal;
    }

    public Booking setFareTotal(BigDecimal fareTotal) {
        this.fareTotal = fareTotal;
        return this;
    }

    public String getStatus() {
        return status;
    }

    public Booking setStatus(String status) {
        this.status = status;
        return this;
    }

    public Timestamp getBookedAt() {
        return bookedAt;
    }

    public Booking setBookedAt(Timestamp bookedAt) {
        this.bookedAt = bookedAt;
        return this;
    }

    public Timestamp getCancelledAt() {
        return cancelledAt;
    }

    public Booking setCancelledAt(Timestamp cancelledAt) {
        this.cancelledAt = cancelledAt;
        return this;
    }

    public String getRemarks() {
        return remarks;
    }

    public Booking setRemarks(String remarks) {
        this.remarks = remarks;
        return this;
    }

    // Convenience helpers
    public boolean isConfirmed() {
        return status != null && "CONFIRMED".equalsIgnoreCase(status);
    }

    public boolean isCancelled() {
        return status != null && "CANCELLED".equalsIgnoreCase(status);
    }

    public boolean isRefunded() {
        return status != null && "REFUNDED".equalsIgnoreCase(status);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        Booking booking = (Booking) o;
        if (this.bookingId != 0 || booking.bookingId != 0) {
            return this.bookingId == booking.bookingId;
        }
        return Objects.equals(this.pnr, booking.pnr);
    }

    @Override
    public int hashCode() {
        if (this.bookingId != 0) {
            return Long.hashCode(this.bookingId);
        }
        return Objects.hashCode(this.pnr);
    }

    @Override
    public String toString() {
        return "Booking{" +
                "bookingId=" + bookingId +
                ", pnr='" + pnr + '\'' +
                ", userId=" + userId +
                ", trainId=" + trainId +
                ", scheduleId=" + scheduleId +
                ", sourceStationCode='" + sourceStationCode + '\'' +
                ", destStationCode='" + destStationCode + '\'' +
                ", seatsBooked=" + seatsBooked +
                ", farePerSeat=" + farePerSeat +
                ", fareTotal=" + fareTotal +
                ", status='" + status + '\'' +
                ", bookedAt=" + bookedAt +
                ", cancelledAt=" + cancelledAt +
                ", remarks='" + remarks + '\'' +
                '}';
    }
}
