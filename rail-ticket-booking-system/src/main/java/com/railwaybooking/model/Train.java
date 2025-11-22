package com.railwaybooking.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.sql.Timestamp;

/**
 * Train model for Rail Ticket Booking System.
 *
 * Represents a record from the `trains` table.
 */
public class Train implements Serializable {
    private static final long serialVersionUID = 1L;

    private int trainId;
    private String trainNumber;
    private String name;
    private int totalSeats;
    private BigDecimal seatFare;
    private Timestamp createdAt;
    private Timestamp updatedAt;

    public Train() {}

    public Train(int trainId, String trainNumber, String name, int totalSeats,
                 BigDecimal seatFare, Timestamp createdAt, Timestamp updatedAt) {
        this.trainId = trainId;
        this.trainNumber = trainNumber;
        this.name = name;
        this.totalSeats = totalSeats;
        this.satFare = seatFare;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public int getTrainId() {
        return trainId;
    }

    public Train setTrainId(int trainId) {
        this.trainId = trainId;
        return this;
    }

    public String getTrainNumber() {
        return trainNumber;
    }

    public Train setTrainNumber(String trainNumber) {
        this.trainNumber = trainNumber;
        return this;
    }

    public String getName() {
        return name;
    }

    public Train setName(String name) {
        this.name = name;
        return this;
    }

    public int getTotalSeats() {
        return totalSeats;
    }

    public Train setTotalSeats(int totalSeats) {
        this.totalSeats = totalSeats;
        return this;
    }

    public BigDecimal getSeatFare() {
        return seatFare;
    }

    public Train setSeatFare(BigDecimal seatFare) {
        this.seatFare = seatFare;
        return this;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public Train setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
        return this;
    }

    public Timestamp getUpdatedAt() {
        return updatedAt;
    }

    public Train setUpdatedAt(Timestamp updatedAt) {
        this.updatedAt = updatedAt;
        return this;
    }

    @Override
    public String toString() {
        return "Train{" +
                "trainId=" + trainId +
                ", trainNumber='" + trainNumber + '\'' +
                ", name='" + name + '\'' +
                ", totalSeats=" + totalSeats +
                ", seatFare=" + seatFare +
                ", createdAt=" + createdAt +
                ", updatedAt=" + updatedAt +
                '}';
    }
}
