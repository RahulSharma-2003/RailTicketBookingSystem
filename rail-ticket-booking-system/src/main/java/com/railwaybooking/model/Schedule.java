package com.railwaybooking.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Schedule model for Rail Ticket Booking System.
 *
 * Maps to the `schedules` table:
 *  - schedule_id (BIGINT)
 *  - train_id (INT)
 *  - travel_date (DATE)
 *  - departure_datetime (DATETIME / TIMESTAMP)
 *  - arrival_datetime (DATETIME / TIMESTAMP)
 *  - available_seats (INT)
 *  - seat_fare (DECIMAL)
 *  - status (ENUM)
 *  - created_at, updated_at (TIMESTAMP)
 */
public class Schedule implements Serializable {
    private static final long serialVersionUID = 1L;

    private long scheduleId;
    private int trainId;
    private LocalDate travelDate;
    private Timestamp departureDatetime; // nullable
    private Timestamp arrivalDatetime;   // nullable
    private int availableSeats;
    private BigDecimal seatFare;
    private String status;               // SCHEDULED, CANCELLED, COMPLETED, etc.
    private Timestamp createdAt;
    private Timestamp updatedAt;

    public Schedule() {}

    public Schedule(long scheduleId, int trainId, LocalDate travelDate, Timestamp departureDatetime,
                    Timestamp arrivalDatetime, int availableSeats, BigDecimal seatFare, String status,
                    Timestamp createdAt, Timestamp updatedAt) {
        this.scheduleId = scheduleId;
        this.trainId = trainId;
        this.travelDate = travelDate;
        this.departureDatetime = departureDatetime;
        this.arrivalDatetime = arrivalDatetime;
        this.availableSeats = availableSeats;
        this.seatFare = seatFare;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public long getScheduleId() {
        return scheduleId;
    }

    public Schedule setScheduleId(long scheduleId) {
        this.scheduleId = scheduleId;
        return this;
    }

    public int getTrainId() {
        return trainId;
    }

    public Schedule setTrainId(int trainId) {
        this.trainId = trainId;
        return this;
    }

    public LocalDate getTravelDate() {
        return travelDate;
    }

    public Schedule setTravelDate(LocalDate travelDate) {
        this.travelDate = travelDate;
        return this;
    }

    public Timestamp getDepartureDatetime() {
        return departureDatetime;
    }

    public Schedule setDepartureDatetime(Timestamp departureDatetime) {
        this.departureDatetime = departureDatetime;
        return this;
    }

    public Timestamp getArrivalDatetime() {
        return arrivalDatetime;
    }

    public Schedule setArrivalDatetime(Timestamp arrivalDatetime) {
        this.arrivalDatetime = arrivalDatetime;
        return this;
    }

    public int getAvailableSeats() {
        return availableSeats;
    }

    public Schedule setAvailableSeats(int availableSeats) {
        this.availableSeats = availableSeats;
        return this;
    }

    public BigDecimal getSeatFare() {
        return seatFare;
    }

    public Schedule setSeatFare(BigDecimal seatFare) {
        this.seatFare = seatFare;
        return this;
    }

    public String getStatus() {
        return status;
    }

    public Schedule setStatus(String status) {
        this.status = status;
        return this;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public Schedule setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
        return this;
    }

    public Timestamp getUpdatedAt() {
        return updatedAt;
    }

    public Schedule setUpdatedAt(Timestamp updatedAt) {
        this.updatedAt = updatedAt;
        return this;
    }

    /**
     * Convenience: returns effective fare (schedule override if present, otherwise null).
     * You can compute final fare at service layer using train.seatFare fallback.
     */
    public BigDecimal getEffectiveFare() {
        return seatFare;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        Schedule schedule = (Schedule) o;
        if (this.scheduleId != 0 || schedule.scheduleId != 0) {
            return this.scheduleId == schedule.scheduleId;
        }
        return this.trainId == schedule.trainId
               && Objects.equals(this.travelDate, schedule.travelDate)
               && Objects.equals(this.departureDatetime, schedule.departureDatetime);
    }

    @Override
    public int hashCode() {
        if (this.scheduleId != 0) {
            return Long.hashCode(this.scheduleId);
        }
        return Objects.hash(trainId, travelDate, departureDatetime);
    }

    @Override
    public String toString() {
        return "Schedule{" +
                "scheduleId=" + scheduleId +
                ", trainId=" + trainId +
                ", travelDate=" + travelDate +
                ", departureDatetime=" + departureDatetime +
                ", arrivalDatetime=" + arrivalDatetime +
                ", availableSeats=" + availableSeats +
                ", seatFare=" + seatFare +
                ", status='" + status + '\'' +
                ", createdAt=" + createdAt +
                ", updatedAt=" + updatedAt +
                '}';
    }
}
