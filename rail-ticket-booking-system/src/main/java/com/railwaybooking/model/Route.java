package com.railwaybooking.model;

import java.io.Serializable;
import java.sql.Timestamp;
import java.time.LocalTime;
import java.util.Objects;

/**
 * Route model representing a single station stop (an ordered element of a train's route).
 *
 * Maps to the `routes` table:
 *  - route_id (PK)
 *  - train_id (FK)
 *  - station_code
 *  - station_name
 *  - station_order
 *  - arrival_time
 *  - departure_time
 *  - distance_km
 *  - created_at
 */
public class Route implements Serializable {
    private static final long serialVersionUID = 1L;

    private int routeId;
    private int trainId;
    private String stationCode;
    private String stationName;
    private int stationOrder;
    private LocalTime arrivalTime;    // nullable
    private LocalTime departureTime;  // nullable
    private Integer distanceKm;       // nullable
    private Timestamp createdAt;

    public Route() { }

    public Route(int routeId, int trainId, String stationCode, String stationName, int stationOrder,
                 LocalTime arrivalTime, LocalTime departureTime, Integer distanceKm, Timestamp createdAt) {
        this.routeId = routeId;
        this.trainId = trainId;
        this.stationCode = stationCode;
        this.stationName = stationName;
        this.stationOrder = stationOrder;
        this.arrivalTime = arrivalTime;
        this.departureTime = departureTime;
        this.distanceKm = distanceKm;
        this.createdAt = createdAt;
    }

    public int getRouteId() {
        return routeId;
    }

    public Route setRouteId(int routeId) {
        this.routeId = routeId;
        return this;
    }

    public int getTrainId() {
        return trainId;
    }

    public Route setTrainId(int trainId) {
        this.trainId = trainId;
        return this;
    }

    public String getStationCode() {
        return stationCode;
    }

    public Route setStationCode(String stationCode) {
        this.stationCode = stationCode;
        return this;
    }

    public String getStationName() {
        return stationName;
    }

    public Route setStationName(String stationName) {
        this.stationName = stationName;
        return this;
    }

    public int getStationOrder() {
        return stationOrder;
    }

    public Route setStationOrder(int stationOrder) {
        this.stationOrder = stationOrder;
        return this;
    }

    public LocalTime getArrivalTime() {
        return arrivalTime;
    }

    public Route setArrivalTime(LocalTime arrivalTime) {
        this.arrivalTime = arrivalTime;
        return this;
    }

    public LocalTime getDepartureTime() {
        return departureTime;
    }

    public Route setDepartureTime(LocalTime departureTime) {
        this.departureTime = departureTime;
        return this;
    }

    public Integer getDistanceKm() {
        return distanceKm;
    }

    public Route setDistanceKm(Integer distanceKm) {
        this.distanceKm = distanceKm;
        return this;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public Route setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
        return this;
    }

    /**
     * Helpful convenience: returns true if this is the origin (station_order == 1)
     */
    public boolean isOrigin() {
        return this.stationOrder == 1;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        Route route = (Route) o;
        // Prefer identity by routeId when available; otherwise by trainId+stationOrder
        if (this.routeId != 0 || route.routeId != 0) {
            return this.routeId == route.routeId;
        }
        return this.trainId == route.trainId && this.stationOrder == route.stationOrder;
    }

    @Override
    public int hashCode() {
        if (this.routeId != 0) {
            return Integer.hashCode(this.routeId);
        }
        return Objects.hash(trainId, stationOrder);
    }

    @Override
    public String toString() {
        return "Route{" +
                "routeId=" + routeId +
                ", trainId=" + trainId +
                ", stationCode='" + stationCode + '\'' +
                ", stationName='" + stationName + '\'' +
                ", stationOrder=" + stationOrder +
                ", arrivalTime=" + arrivalTime +
                ", departureTime=" + departureTime +
                ", distanceKm=" + distanceKm +
                ", createdAt=" + createdAt +
                '}';
    }
}
