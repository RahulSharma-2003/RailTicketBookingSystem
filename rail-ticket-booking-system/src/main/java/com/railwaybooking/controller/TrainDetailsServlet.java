package com.railwaybooking.controller;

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
import java.util.ArrayList;
import java.util.List;

/**
 * TrainDetailsServlet - shows train metadata, route (stations) and schedules.
 *
 * URL: /train?id={trainId}&schedule={optionalScheduleId}
 *
 * Request attributes (set by this servlet):
 *   - train           : TrainDTO
 *   - routes          : List<RouteDTO> (ordered by station_order)
 *   - schedules       : List<ScheduleDTO> (upcoming schedules for the train)
 *   - selectedScheduleId (optional): Long
 *
 * Forward to: /train-details.jsp
 */
@WebServlet(name = "TrainDetailsServlet", urlPatterns = {"/train"})
public class TrainDetailsServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(TrainDetailsServlet.class);

    private static final String SQL_SELECT_TRAIN =
            "SELECT train_id, train_number, name, total_seats, seat_fare, created_at FROM trains WHERE train_id = ? LIMIT 1";

    private static final String SQL_SELECT_ROUTES =
            "SELECT route_id, station_code, station_name, station_order, arrival_time, departure_time, distance_km " +
            "FROM routes WHERE train_id = ? ORDER BY station_order";

    private static final String SQL_SELECT_SCHEDULES_UPCOMING =
            "SELECT schedule_id, travel_date, departure_datetime, arrival_datetime, available_seats, seat_fare, status " +
            "FROM schedules WHERE train_id = ? AND travel_date >= ? ORDER BY travel_date LIMIT 50";

    private DataSource dataSource;

    @Override
    public void init() throws ServletException {
        super.init();
        try {
            this.dataSource = DBConnection.getDataSource();
        } catch (Exception e) {
            logger.error("Failed to obtain DataSource in TrainDetailsServlet.init()", e);
            throw new ServletException("Database initialization error", e);
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String idParam = req.getParameter("id");
        String scheduleParam = req.getParameter("schedule");

        if (idParam == null || idParam.trim().isEmpty()) {
            req.setAttribute("error", "Train id is required.");
            req.getRequestDispatcher("/search.jsp").forward(req, resp);
            return;
        }

        int trainId;
        try {
            trainId = Integer.parseInt(idParam);
        } catch (NumberFormatException ex) {
            req.setAttribute("error", "Invalid train id.");
            req.getRequestDispatcher("/search.jsp").forward(req, resp);
            return;
        }

        Long selectedScheduleId = null;
        if (scheduleParam != null && !scheduleParam.trim().isEmpty()) {
            try {
                selectedScheduleId = Long.parseLong(scheduleParam);
            } catch (NumberFormatException ex) {
                // ignore and proceed without selected schedule
                selectedScheduleId = null;
            }
        }

        try (Connection conn = dataSource.getConnection()) {
            // 1) Load train
            TrainDTO train = null;
            try (PreparedStatement ps = conn.prepareStatement(SQL_SELECT_TRAIN)) {
                ps.setInt(1, trainId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        train = new TrainDTO();
                        train.setTrainId(rs.getInt("train_id"));
                        train.setTrainNumber(rs.getString("train_number"));
                        train.setName(rs.getString("name"));
                        train.setTotalSeats(rs.getInt("total_seats"));
                        train.setSeatFare(rs.getBigDecimal("seat_fare"));
                        train.setCreatedAt(rs.getTimestamp("created_at"));
                    } else {
                        req.setAttribute("error", "Train not found.");
                        req.getRequestDispatcher("/search.jsp").forward(req, resp);
                        return;
                    }
                }
            }

            // 2) Load routes (stations)
            List<RouteDTO> routes = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(SQL_SELECT_ROUTES)) {
                ps.setInt(1, trainId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        RouteDTO r = new RouteDTO();
                        r.setRouteId(rs.getInt("route_id"));
                        r.setStationCode(rs.getString("station_code"));
                        r.setStationName(rs.getString("station_name"));
                        r.setStationOrder(rs.getInt("station_order"));
                        Time arrival = rs.getTime("arrival_time");
                        Time departure = rs.getTime("departure_time");
                        r.setArrivalTime(arrival != null ? arrival.toString() : null);
                        r.setDepartureTime(departure != null ? departure.toString() : null);
                        r.setDistanceKm(rs.getInt("distance_km"));
                        routes.add(r);
                    }
                }
            }

            // 3) Load upcoming schedules (from today onwards)
            List<ScheduleDTO> schedules = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(SQL_SELECT_SCHEDULES_UPCOMING)) {
                ps.setInt(1, trainId);
                ps.setDate(2, Date.valueOf(LocalDate.now()));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        ScheduleDTO s = new ScheduleDTO();
                        s.setScheduleId(rs.getLong("schedule_id"));
                        Date travelDate = rs.getDate("travel_date");
                        s.setTravelDate(travelDate != null ? travelDate.toLocalDate() : null);
                        Timestamp dep = rs.getTimestamp("departure_datetime");
                        Timestamp arr = rs.getTimestamp("arrival_datetime");
                        s.setDepartureDatetime(dep);
                        s.setArrivalDatetime(arr);
                        s.setAvailableSeats(rs.getInt("available_seats"));
                        s.setSeatFare(rs.getBigDecimal("seat_fare"));
                        s.setStatus(rs.getString("status"));
                        schedules.add(s);
                    }
                }
            }

            // set request attributes
            req.setAttribute("train", train);
            req.setAttribute("routes", routes);
            req.setAttribute("schedules", schedules);
            if (selectedScheduleId != null) {
                req.setAttribute("selectedScheduleId", selectedScheduleId);
            }

            // forward to JSP
            req.getRequestDispatcher("/train-details.jsp").forward(req, resp);

        } catch (SQLException e) {
            logger.error("Database error while loading train details for id={}", trainId, e);
            req.setAttribute("error", "Internal server error while loading train details. Please try again later.");
            req.getRequestDispatcher("/search.jsp").forward(req, resp);
        }
    }

    // ---- DTO classes (move to model package if preferred) ----

    public static class TrainDTO {
        private int trainId;
        private String trainNumber;
        private String name;
        private int totalSeats;
        private BigDecimal seatFare;
        private Timestamp createdAt;

        public int getTrainId() { return trainId; }
        public void setTrainId(int trainId) { this.trainId = trainId; }
        public String getTrainNumber() { return trainNumber; }
        public void setTrainNumber(String trainNumber) { this.trainNumber = trainNumber; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public int getTotalSeats() { return totalSeats; }
        public void setTotalSeats(int totalSeats) { this.totalSeats = totalSeats; }
        public BigDecimal getSeatFare() { return seatFare; }
        public void setSeatFare(BigDecimal seatFare) { this.seatFare = seatFare; }
        public Timestamp getCreatedAt() { return createdAt; }
        public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }
    }

    public static class RouteDTO {
        private int routeId;
        private String stationCode;
        private String stationName;
        private int stationOrder;
        private String arrivalTime;   // "HH:MM:SS" or null
        private String departureTime; // "HH:MM:SS" or null
        private int distanceKm;

        public int getRouteId() { return routeId; }
        public void setRouteId(int routeId) { this.routeId = routeId; }
        public String getStationCode() { return stationCode; }
        public void setStationCode(String stationCode) { this.stationCode = stationCode; }
        public String getStationName() { return stationName; }
        public void setStationName(String stationName) { this.stationName = stationName; }
        public int getStationOrder() { return stationOrder; }
        public void setStationOrder(int stationOrder) { this.stationOrder = stationOrder; }
        public String getArrivalTime() { return arrivalTime; }
        public void setArrivalTime(String arrivalTime) { this.arrivalTime = arrivalTime; }
        public String getDepartureTime() { return departureTime; }
        public void setDepartureTime(String departureTime) { this.departureTime = departureTime; }
        public int getDistanceKm() { return distanceKm; }
        public void setDistanceKm(int distanceKm) { this.distanceKm = distanceKm; }
    }

    public static class ScheduleDTO {
        private long scheduleId;
        private LocalDate travelDate;
        private Timestamp departureDatetime;
        private Timestamp arrivalDatetime;
        private int availableSeats;
        private BigDecimal seatFare;
        private String status;

        public long getScheduleId() { return scheduleId; }
        public void setScheduleId(long scheduleId) { this.scheduleId = scheduleId; }
        public LocalDate getTravelDate() { return travelDate; }
        public void setTravelDate(LocalDate travelDate) { this.travelDate = travelDate; }
        public Timestamp getDepartureDatetime() { return departureDatetime; }
        public void setDepartureDatetime(Timestamp departureDatetime) { this.departureDatetime = departureDatetime; }
        public Timestamp getArrivalDatetime() { return arrivalDatetime; }
        public void setArrivalDatetime(Timestamp arrivalDatetime) { this.arrivalDatetime = arrivalDatetime; }
        public int getAvailableSeats() { return availableSeats; }
        public void setAvailableSeats(int availableSeats) { this.availableSeats = availableSeats; }
        public BigDecimal getSeatFare() { return seatFare; }
        public void setSeatFare(BigDecimal seatFare) { this.seatFare = seatFare; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
    }
}
