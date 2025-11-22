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
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * UserBookingsServlet - lists bookings for the current user (or all bookings for ADMIN).
 *
 * URLs supported: /mybookings and /my-bookings
 *
 * Forwards to: /WEB-INF/views/my-bookings.jsp with request attribute "bookings" (List<BookingDTO>).
 */
@WebServlet(name = "UserBookingsServlet", urlPatterns = {"/mybookings", "/my-bookings"})
public class UserBookingsServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(UserBookingsServlet.class);

    private static final String VIEW_PATH = "/WEB-INF/views/my-bookings.jsp";

    private static final String SQL_SELECT_USER_BOOKINGS =
            "SELECT b.booking_id, b.pnr, b.user_id, b.train_id, t.train_number, t.name AS train_name, " +
            "       b.schedule_id, s.travel_date, b.source_station_code, b.dest_station_code, b.seats_booked, " +
            "       b.fare_per_seat, b.fare_total, b.status AS booking_status, b.booked_at, b.cancelled_at, " +
            "       (SELECT p.status FROM payments p WHERE p.booking_id = b.booking_id ORDER BY p.payment_id DESC LIMIT 1) AS payment_status " +
            "FROM bookings b " +
            "JOIN trains t ON b.train_id = t.train_id " +
            "JOIN schedules s ON b.schedule_id = s.schedule_id " +
            "WHERE b.user_id = ? " +
            "ORDER BY b.booked_at DESC";

    private static final String SQL_SELECT_ALL_BOOKINGS =
            "SELECT b.booking_id, b.pnr, b.user_id, b.train_id, t.train_number, t.name AS train_name, " +
            "       b.schedule_id, s.travel_date, b.source_station_code, b.dest_station_code, b.seats_booked, " +
            "       b.fare_per_seat, b.fare_total, b.status AS booking_status, b.booked_at, b.cancelled_at, " +
            "       (SELECT p.status FROM payments p WHERE p.booking_id = b.booking_id ORDER BY p.payment_id DESC LIMIT 1) AS payment_status " +
            "FROM bookings b " +
            "JOIN trains t ON b.train_id = t.train_id " +
            "JOIN schedules s ON b.schedule_id = s.schedule_id " +
            "ORDER BY b.booked_at DESC";

    private static final String SQL_SELECT_BOOKINGS_FOR_USERID =
            "SELECT b.booking_id, b.pnr, b.user_id, b.train_id, t.train_number, t.name AS train_name, " +
            "       b.schedule_id, s.travel_date, b.source_station_code, b.dest_station_code, b.seats_booked, " +
            "       b.fare_per_seat, b.fare_total, b.status AS booking_status, b.booked_at, b.cancelled_at, " +
            "       (SELECT p.status FROM payments p WHERE p.booking_id = b.booking_id ORDER BY p.payment_id DESC LIMIT 1) AS payment_status " +
            "FROM bookings b " +
            "JOIN trains t ON b.train_id = t.train_id " +
            "JOIN schedules s ON b.schedule_id = s.schedule_id " +
            "WHERE b.user_id = ? " +
            "ORDER BY b.booked_at DESC";

    private DataSource dataSource;

    @Override
    public void init() throws ServletException {
        super.init();
        try {
            this.dataSource = DBConnection.getDataSource();
        } catch (Exception e) {
            logger.error("Failed to obtain DataSource in UserBookingsServlet.init()", e);
            throw new ServletException("Database initialization error", e);
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // Ensure user logged in
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("user") == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        User currentUser = (User) session.getAttribute("user");

        List<BookingDTO> bookings = new ArrayList<>();

        // If ADMIN, may show all bookings or bookings for a specific user (userId param)
        boolean isAdmin = "ADMIN".equalsIgnoreCase(currentUser.getRole());
        String userIdParam = safeTrim(req.getParameter("userId"));

        try (Connection conn = dataSource.getConnection()) {
            PreparedStatement ps = null;
            try {
                if (isAdmin) {
                    if (userIdParam != null && !userIdParam.isEmpty()) {
                        int targetUserId;
                        try {
                            targetUserId = Integer.parseInt(userIdParam);
                        } catch (NumberFormatException nfe) {
                            req.setAttribute("error", "Invalid userId parameter.");
                            req.getRequestDispatcher(VIEW_PATH).forward(req, resp);
                            return;
                        }
                        ps = conn.prepareStatement(SQL_SELECT_BOOKINGS_FOR_USERID);
                        ps.setInt(1, targetUserId);
                    } else {
                        ps = conn.prepareStatement(SQL_SELECT_ALL_BOOKINGS);
                    }
                } else {
                    ps = conn.prepareStatement(SQL_SELECT_USER_BOOKINGS);
                    ps.setInt(1, currentUser.getUserId());
                }

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        bookings.add(mapBooking(rs));
                    }
                }
            } finally {
                if (ps != null) {
                    try { ps.close(); } catch (SQLException e) { logger.debug("Failed to close PreparedStatement", e); }
                }
            }

            req.setAttribute("bookings", bookings);
            req.getRequestDispatcher(VIEW_PATH).forward(req, resp);
            return;

        } catch (SQLException e) {
            logger.error("Database error while loading bookings for userId={}", currentUser.getUserId(), e);
            req.setAttribute("error", "Internal server error while loading bookings. Please try again later.");
            req.getRequestDispatcher(VIEW_PATH).forward(req, resp);
        }
    }

    /**
     * Map current ResultSet row to BookingDTO.
     */
    private BookingDTO mapBooking(ResultSet rs) throws SQLException {
        BookingDTO b = new BookingDTO();
        b.setBookingId(rs.getLong("booking_id"));
        b.setPnr(rs.getString("pnr"));
        b.setUserId(rs.getInt("user_id"));
        b.setTrainId(rs.getInt("train_id"));
        b.setTrainNumber(rs.getString("train_number"));
        b.setTrainName(rs.getString("train_name"));

        java.sql.Date tDate = rs.getDate("travel_date");
        if (tDate != null) {
            b.setTravelDate(new Date(tDate.getTime())); // java.util.Date for JSP formatting convenience
        }

        b.setScheduleId(rs.getLong("schedule_id"));
        b.setSourceStationCode(rs.getString("source_station_code"));
        b.setDestStationCode(rs.getString("dest_station_code"));
        b.setSeatsBooked(rs.getInt("seats_booked"));
        b.setFarePerSeat(rs.getBigDecimal("fare_per_seat"));
        b.setFareTotal(rs.getBigDecimal("fare_total"));

        String bookingStatus = rs.getString("booking_status");
        b.setStatus(bookingStatus); // matches JSP usage b.status

        Timestamp bookedTs = rs.getTimestamp("booked_at");
        if (bookedTs != null) b.setBookedAt(new Date(bookedTs.getTime())); // java.util.Date for fmt:formatDate

        Timestamp cancelledTs = rs.getTimestamp("cancelled_at");
        if (cancelledTs != null) b.setCancelledAt(new Date(cancelledTs.getTime()));

        b.setPaymentStatus(rs.getString("payment_status"));

        return b;
    }

    // DTO class for use in JSP (fields & getters match JSP usage)
    public static class BookingDTO {
        private long bookingId;
        private String pnr;
        private int userId;
        private int trainId;
        private String trainNumber;
        private String trainName;
        private long scheduleId;
        private Date travelDate; // java.util.Date for JSP formatting convenience
        private String sourceStationCode;
        private String destStationCode;
        private int seatsBooked;
        private BigDecimal farePerSeat;
        private BigDecimal fareTotal;
        private String status; // named 'status' to match JSP usage (b.status)
        private Date bookedAt; // java.util.Date so fmt:formatDate works
        private Date cancelledAt;
        private String paymentStatus;

        // Getters / setters (complete)
        public long getBookingId() { return bookingId; }
        public void setBookingId(long bookingId) { this.bookingId = bookingId; }

        public String getPnr() { return pnr; }
        public void setPnr(String pnr) { this.pnr = pnr; }

        public int getUserId() { return userId; }
        public void setUserId(int userId) { this.userId = userId; }

        public int getTrainId() { return trainId; }
        public void setTrainId(int trainId) { this.trainId = trainId; }

        public String getTrainNumber() { return trainNumber; }
        public void setTrainNumber(String trainNumber) { this.trainNumber = trainNumber; }

        public String getTrainName() { return trainName; }
        public void setTrainName(String trainName) { this.trainName = trainName; }

        public long getScheduleId() { return scheduleId; }
        public void setScheduleId(long scheduleId) { this.scheduleId = scheduleId; }

        public Date getTravelDate() { return travelDate; }
        public void setTravelDate(Date travelDate) { this.travelDate = travelDate; }

        public String getSourceStationCode() { return sourceStationCode; }
        public void setSourceStationCode(String sourceStationCode) { this.sourceStationCode = sourceStationCode; }

        public String getDestStationCode() { return destStationCode; }
        public void setDestStationCode(String destStationCode) { this.destStationCode = destStationCode; }

        public int getSeatsBooked() { return seatsBooked; }
        public void setSeatsBooked(int seatsBooked) { this.seatsBooked = seatsBooked; }

        public BigDecimal getFarePerSeat() { return farePerSeat; }
        public void setFarePerSeat(BigDecimal farePerSeat) { this.farePerSeat = farePerSeat; }

        public BigDecimal getFareTotal() { return fareTotal; }
        public void setFareTotal(BigDecimal fareTotal) { this.fareTotal = fareTotal; }

        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }

        public Date getBookedAt() { return bookedAt; }
        public void setBookedAt(Date bookedAt) { this.bookedAt = bookedAt; }

        public Date getCancelledAt() { return cancelledAt; }
        public void setCancelledAt(Date cancelledAt) { this.cancelledAt = cancelledAt; }

        public String getPaymentStatus() { return paymentStatus; }
        public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
    }

    private static String safeTrim(String s) {
        return s == null ? null : s.trim();
    }
}
