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
import java.sql.*;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * AdminDashboardServlet - prepares metrics and recent items for admin dashboard.
 *
 * GET /admin/dashboard
 */
@WebServlet(name = "AdminDashboardServlet", urlPatterns = {"/admin/dashboard"})
public class AdminDashboardServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(AdminDashboardServlet.class);

    private DataSource dataSource;

    // Limits for lists
    private static final int UPCOMING_LIMIT = 8;
    private static final int RECENT_BOOKINGS_LIMIT = 10;

    // SQL queries
    private static final String SQL_COUNT_USERS = "SELECT COUNT(*) FROM users";
    private static final String SQL_COUNT_TRAINS = "SELECT COUNT(*) FROM trains";
    private static final String SQL_COUNT_BOOKINGS = "SELECT COUNT(*) FROM bookings";
    private static final String SQL_COUNT_TODAY_BOOKINGS = "SELECT COUNT(*) FROM bookings WHERE DATE(booked_at) = CURRENT_DATE()";
    private static final String SQL_SUM_AVAILABLE_SEATS = "SELECT SUM(available_seats) FROM schedules";

    // Upcoming schedules: assumes schedules table has departure_datetime and arrival_datetime (timestamp)
    private static final String SQL_UPCOMING_SCHEDULES =
            "SELECT s.schedule_id, s.train_id, t.name AS train_name, t.train_number, s.departure_datetime, s.arrival_datetime, s.available_seats " +
            "FROM schedules s JOIN trains t ON s.train_id = t.train_id " +
            "WHERE s.departure_datetime >= NOW() " +
            "ORDER BY s.departure_datetime ASC LIMIT ?";

    // Recent bookings
    private static final String SQL_RECENT_BOOKINGS =
            "SELECT b.booking_id, b.pnr, b.train_id, t.name AS train_name, t.train_number, " +
            "       b.source_station_code, b.dest_station_code, b.seats_booked, b.fare_total, b.status, b.booked_at " +
            "FROM bookings b JOIN trains t ON b.train_id = t.train_id " +
            "ORDER BY b.booked_at DESC LIMIT ?";

    @Override
    public void init() throws ServletException {
        super.init();
        try {
            this.dataSource = DBConnection.getDataSource();
        } catch (Exception e) {
            logger.error("Failed to obtain DataSource in AdminDashboardServlet.init()", e);
            throw new ServletException("Database initialization error", e);
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // Authorization: only admin allowed
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("user") == null) {
            resp.sendRedirect(req.getContextPath() + "/admin/login");
            return;
        }
        User user = (User) session.getAttribute("user");
        if (user == null || !"ADMIN".equalsIgnoreCase(user.getRole())) {
            resp.sendRedirect(req.getContextPath() + "/admin/login");
            return;
        }

        try (Connection conn = dataSource.getConnection()) {
            // Totals
            req.setAttribute("totalUsers", queryForLong(conn, SQL_COUNT_USERS));
            req.setAttribute("totalTrains", queryForLong(conn, SQL_COUNT_TRAINS));
            req.setAttribute("totalBookings", queryForLong(conn, SQL_COUNT_BOOKINGS));
            req.setAttribute("todayBookings", queryForLong(conn, SQL_COUNT_TODAY_BOOKINGS));

            Long seatsSum = queryForNullableLong(conn, SQL_SUM_AVAILABLE_SEATS);
            req.setAttribute("availableSeatsSummary", seatsSum != null ? seatsSum : "—");

            // Upcoming schedules
            List<ScheduleDTO> upcoming = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(SQL_UPCOMING_SCHEDULES)) {
                ps.setInt(1, UPCOMING_LIMIT);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        ScheduleDTO s = new ScheduleDTO();
                        s.setScheduleId(rs.getLong("schedule_id"));
                        s.setTrainId(rs.getInt("train_id"));
                        s.setTrainName(rs.getString("train_name"));
                        s.setTrainNumber(rs.getString("train_number"));

                        Timestamp depTs = rs.getTimestamp("departure_datetime");
                        if (depTs != null) s.setDepartureDatetime(new Date(depTs.getTime()));
                        Timestamp arrTs = rs.getTimestamp("arrival_datetime");
                        if (arrTs != null) s.setArrivalDatetime(new Date(arrTs.getTime()));

                        s.setAvailableSeats(rs.getInt("available_seats"));
                        upcoming.add(s);
                    }
                }
            } catch (SQLException e) {
                logger.warn("Unable to load upcoming schedules", e);
            }
            req.setAttribute("upcomingSchedules", upcoming);

            // Recent bookings
            List<BookingDTO> recent = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(SQL_RECENT_BOOKINGS)) {
                ps.setInt(1, RECENT_BOOKINGS_LIMIT);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        BookingDTO b = new BookingDTO();
                        b.setBookingId(rs.getLong("booking_id"));
                        b.setPnr(rs.getString("pnr"));
                        b.setTrainId(rs.getInt("train_id"));
                        b.setTrainName(rs.getString("train_name"));
                        b.setTrainNumber(rs.getString("train_number"));
                        b.setSourceStationCode(rs.getString("source_station_code"));
                        b.setDestStationCode(rs.getString("dest_station_code"));
                        b.setSeatsBooked(rs.getInt("seats_booked"));
                        b.setFareTotal(rs.getBigDecimal("fare_total"));
                        b.setStatus(rs.getString("status"));
                        Timestamp bookedTs = rs.getTimestamp("booked_at");
                        if (bookedTs != null) b.setBookedAt(new Date(bookedTs.getTime()));
                        recent.add(b);
                    }
                }
            } catch (SQLException e) {
                logger.warn("Unable to load recent bookings", e);
            }
            req.setAttribute("recentBookings", recent);

            // Forward to admin JSP
            req.getRequestDispatcher("/admin/admin-dashboard.jsp").forward(req, resp);
            return;
        } catch (SQLException e) {
            logger.error("Database error while preparing admin dashboard", e);
            req.setAttribute("error", "Unable to load dashboard data. Please try again later.");
            req.getRequestDispatcher("/admin/admin-dashboard.jsp").forward(req, resp);
        }
    }

    // Helper: execute a COUNT(*) returning long
    private long queryForLong(Connection conn, String sql) {
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) return rs.getLong(1);
        } catch (SQLException e) {
            logger.warn("queryForLong failed for SQL: {}", sql, e);
        }
        return 0L;
    }

    // Helper: returns Long or null if SQL SUM returned null
    private Long queryForNullableLong(Connection conn, String sql) {
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                long val = rs.getLong(1);
                if (rs.wasNull()) return null;
                return val;
            }
        } catch (SQLException e) {
            logger.warn("queryForNullableLong failed for SQL: {}", sql, e);
        }
        return null;
    }

    // DTOs used by JSP
    public static class ScheduleDTO {
        private long scheduleId;
        private int trainId;
        private String trainName;
        private String trainNumber;
        private Date departureDatetime;
        private Date arrivalDatetime;
        private Integer availableSeats;

        public long getScheduleId() { return scheduleId; }
        public void setScheduleId(long scheduleId) { this.scheduleId = scheduleId; }
        public int getTrainId() { return trainId; }
        public void setTrainId(int trainId) { this.trainId = trainId; }
        public String getTrainName() { return trainName; }
        public void setTrainName(String trainName) { this.trainName = trainName; }
        public String getTrainNumber() { return trainNumber; }
        public void setTrainNumber(String trainNumber) { this.trainNumber = trainNumber; }
        public Date getDepartureDatetime() { return departureDatetime; }
        public void setDepartureDatetime(Date departureDatetime) { this.departureDatetime = departureDatetime; }
        public Date getArrivalDatetime() { return arrivalDatetime; }
        public void setArrivalDatetime(Date arrivalDatetime) { this.arrivalDatetime = arrivalDatetime; }
        public Integer getAvailableSeats() { return availableSeats; }
        public void setAvailableSeats(Integer availableSeats) { this.availableSeats = availableSeats; }
    }

    public static class BookingDTO {
        private long bookingId;
        private String pnr;
        private int trainId;
        private String trainName;
        private String trainNumber;
        private String sourceStationCode;
        private String destStationCode;
        private int seatsBooked;
        private java.math.BigDecimal fareTotal;
        private String status;
        private Date bookedAt;

        public long getBookingId() { return bookingId; }
        public void setBookingId(long bookingId) { this.bookingId = bookingId; }
        public String getPnr() { return pnr; }
        public void setPnr(String pnr) { this.pnr = pnr; }
        public int getTrainId() { return trainId; }
        public void setTrainId(int trainId) { this.trainId = trainId; }
        public String getTrainName() { return trainName; }
        public void setTrainName(String trainName) { this.trainName = trainName; }
        public String getTrainNumber() { return trainNumber; }
        public void setTrainNumber(String trainNumber) { this.trainNumber = trainNumber; }
        public String getSourceStationCode() { return sourceStationCode; }
        public void setSourceStationCode(String sourceStationCode) { this.sourceStationCode = sourceStationCode; }
        public String getDestStationCode() { return destStationCode; }
        public void setDestStationCode(String destStationCode) { this.destStationCode = destStationCode; }
        public int getSeatsBooked() { return seatsBooked; }
        public void setSeatsBooked(int seatsBooked) { this.seatsBooked = seatsBooked; }
        public java.math.BigDecimal getFareTotal() { return fareTotal; }
        public void setFareTotal(java.math.BigDecimal fareTotal) { this.fareTotal = fareTotal; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public Date getBookedAt() { return bookedAt; }
        public void setBookedAt(Date bookedAt) { this.bookedAt = bookedAt; }
    }
}

