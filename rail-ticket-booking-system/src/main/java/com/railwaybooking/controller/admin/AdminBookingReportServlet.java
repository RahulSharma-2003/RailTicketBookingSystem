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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * AdminBookingReportServlet - Generates booking reports for admin users.
 *
 * URL: /admin/booking-reports
 *
 * Optional query parameters:
 *   - from       : YYYY-MM-DD (inclusive)
 *   - to         : YYYY-MM-DD (inclusive)
 *   - trainId    : integer
 *   - status     : booking status (CONFIRMED, CANCELLED, etc.)
 *   - userEmail  : partial email match
 *   - page       : 1-based page number (default 1)
 *   - pageSize   : results per page (default 100)
 *
 * Forwards to: /admin/booking-reports.jsp
 * Request attributes:
 *   - reports   : List<BookingReportDTO>
 *   - total     : (optional) total count if requested
 */
@WebServlet(name = "AdminBookingReportServlet", urlPatterns = {"/admin/booking-reports"})
public class AdminBookingReportServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(AdminBookingReportServlet.class);

    private DataSource dataSource;

    @Override
    public void init() throws ServletException {
        super.init();
        try {
            this.dataSource = DBConnection.getDataSource();
        } catch (Exception e) {
            logger.error("Failed to obtain DataSource in AdminBookingReportServlet.init()", e);
            throw new ServletException("Database initialization error", e);
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // Admin check
        HttpSession session = req.getSession(false);
        if (!isAdmin(session)) {
            resp.sendRedirect(req.getContextPath() + "/admin/login");
            return;
        }

        // Read filter parameters
        String fromStr = safeTrim(req.getParameter("from"));
        String toStr = safeTrim(req.getParameter("to"));
        String trainIdStr = safeTrim(req.getParameter("trainId"));
        String status = safeTrim(req.getParameter("status"));
        String userEmail = safeTrim(req.getParameter("userEmail"));

        int page = 1;
        int pageSize = 100;
        try {
            String pageStr = safeTrim(req.getParameter("page"));
            String pageSizeStr = safeTrim(req.getParameter("pageSize"));
            if (pageStr != null) page = Math.max(1, Integer.parseInt(pageStr));
            if (pageSizeStr != null) pageSize = Math.max(10, Math.min(1000, Integer.parseInt(pageSizeStr)));
        } catch (NumberFormatException nfe) {
            // ignore and use defaults
        }

        LocalDate fromDate = null;
        LocalDate toDate = null;
        try {
            if (fromStr != null && !fromStr.isEmpty()) fromDate = LocalDate.parse(fromStr);
            if (toStr != null && !toStr.isEmpty()) toDate = LocalDate.parse(toStr);
        } catch (Exception e) {
            req.setAttribute("error", "Invalid date format for filters. Use YYYY-MM-DD.");
            req.getRequestDispatcher("/admin/booking-reports.jsp").forward(req, resp);
            return;
        }

        Integer trainId = null;
        try {
            if (trainIdStr != null && !trainIdStr.isEmpty()) trainId = Integer.parseInt(trainIdStr);
        } catch (NumberFormatException nfe) {
            req.setAttribute("error", "Invalid trainId filter.");
            req.getRequestDispatcher("/admin/booking-reports.jsp").forward(req, resp);
            return;
        }

        // Build SQL with optional filters
        StringBuilder sql = new StringBuilder();
        sql.append("SELECT b.booking_id, b.pnr, b.user_id, u.name AS user_name, u.email AS user_email, ")
           .append(" b.train_id, t.train_number, t.name AS train_name, b.schedule_id, s.travel_date, ")
           .append(" b.source_station_code, b.dest_station_code, b.seats_booked, b.fare_per_seat, b.fare_total, ")
           .append(" b.status AS booking_status, b.booked_at, b.cancelled_at, ")
           // latest payment status (correlated subquery)
           .append(" (SELECT p.status FROM payments p WHERE p.booking_id = b.booking_id ORDER BY p.payment_id DESC LIMIT 1) AS payment_status ")
           .append("FROM bookings b ")
           .append("JOIN users u ON b.user_id = u.user_id ")
           .append("JOIN trains t ON b.train_id = t.train_id ")
           .append("LEFT JOIN schedules s ON b.schedule_id = s.schedule_id ")
           .append("WHERE 1=1 ");

        List<Object> params = new ArrayList<>();

        if (fromDate != null) {
            sql.append(" AND b.booked_at >= ? ");
            params.add(Timestamp.valueOf(fromDate.atStartOfDay()));
        }
        if (toDate != null) {
            // include entire day for 'to' by adding 1 day minus 1 second (or use next day start)
            sql.append(" AND b.booked_at < ? ");
            params.add(Timestamp.valueOf(toDate.plusDays(1).atStartOfDay()));
        }
        if (trainId != null) {
            sql.append(" AND b.train_id = ? ");
            params.add(trainId);
        }
        if (status != null && !status.isEmpty()) {
            sql.append(" AND b.status = ? ");
            params.add(status.toUpperCase());
        }
        if (userEmail != null && !userEmail.isEmpty()) {
            sql.append(" AND u.email LIKE ? ");
            params.add("%" + userEmail + "%");
        }

        sql.append(" ORDER BY b.booked_at DESC ");
        sql.append(" LIMIT ? OFFSET ? ");

        // Add pagination params
        params.add(pageSize);
        params.add((page - 1) * pageSize);

        List<BookingReportDTO> reports = new ArrayList<>();

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            // set params
            for (int i = 0; i < params.size(); i++) {
                Object p = params.get(i);
                int idx = i + 1;
                if (p instanceof Integer) {
                    ps.setInt(idx, (Integer) p);
                } else if (p instanceof Long) {
                    ps.setLong(idx, (Long) p);
                } else if (p instanceof String) {
                    ps.setString(idx, (String) p);
                } else if (p instanceof Timestamp) {
                    ps.setTimestamp(idx, (Timestamp) p);
                } else {
                    ps.setObject(idx, p);
                }
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BookingReportDTO d = new BookingReportDTO();
                    d.setBookingId(rs.getLong("booking_id"));
                    d.setPnr(rs.getString("pnr"));
                    d.setUserId(rs.getInt("user_id"));
                    d.setUserName(rs.getString("user_name"));
                    d.setUserEmail(rs.getString("user_email"));
                    d.setTrainId(rs.getInt("train_id"));
                    d.setTrainNumber(rs.getString("train_number"));
                    d.setTrainName(rs.getString("train_name"));
                    d.setScheduleId(rs.getLong("schedule_id"));
                    Date travelDateSql = rs.getDate("travel_date");
                    d.setTravelDate(travelDateSql != null ? travelDateSql.toLocalDate() : null);
                    d.setSource(rs.getString("source_station_code"));
                    d.setDestination(rs.getString("dest_station_code"));
                    d.setSeatsBooked(rs.getInt("seats_booked"));
                    d.setFarePerSeat(rs.getBigDecimal("fare_per_seat"));
                    d.setFareTotal(rs.getBigDecimal("fare_total"));
                    d.setBookingStatus(rs.getString("booking_status"));
                    Timestamp bookedAt = rs.getTimestamp("booked_at");
                    d.setBookedAt(bookedAt != null ? bookedAt.toLocalDateTime() : null);
                    Timestamp cancelledAt = rs.getTimestamp("cancelled_at");
                    d.setCancelledAt(cancelledAt != null ? cancelledAt.toLocalDateTime() : null);
                    d.setPaymentStatus(rs.getString("payment_status"));

                    reports.add(d);
                }
            }

            req.setAttribute("reports", reports);
            req.setAttribute("page", page);
            req.setAttribute("pageSize", pageSize);
            req.setAttribute("filters", new ReportFilters(fromStr, toStr, trainIdStr, status, userEmail));
            req.getRequestDispatcher("/admin/booking-reports.jsp").forward(req, resp);
            return;

        } catch (SQLException e) {
            logger.error("Database error generating booking report", e);
            req.setAttribute("error", "Internal server error while generating report. Please try again later.");
            req.getRequestDispatcher("/admin/booking-reports.jsp").forward(req, resp);
        }
    }

    private boolean isAdmin(HttpSession session) {
        if (session == null) return false;
        Object o = session.getAttribute("user");
        if (o == null || !(o instanceof User)) return false;
        User user = (User) o;
        return "ADMIN".equalsIgnoreCase(user.getRole());
    }

    private static String safeTrim(String s) {
        return s == null ? null : s.trim();
    }

    // DTOs

    public static class BookingReportDTO {
        private long bookingId;
        private String pnr;
        private int userId;
        private String userName;
        private String userEmail;
        private int trainId;
        private String trainNumber;
        private String trainName;
        private long scheduleId;
        private java.time.LocalDate travelDate;
        private String source;
        private String destination;
        private int seatsBooked;
        private BigDecimal farePerSeat;
        private BigDecimal fareTotal;
        private String bookingStatus;
        private java.time.LocalDateTime bookedAt;
        private java.time.LocalDateTime cancelledAt;
        private String paymentStatus;

        // getters & setters
        public long getBookingId() { return bookingId; }
        public void setBookingId(long bookingId) { this.bookingId = bookingId; }
        public String getPnr() { return pnr; }
        public void setPnr(String pnr) { this.pnr = pnr; }
        public int getUserId() { return userId; }
        public void setUserId(int userId) { this.userId = userId; }
        public String getUserName() { return userName; }
        public void setUserName(String userName) { this.userName = userName; }
        public String getUserEmail() { return userEmail; }
        public void setUserEmail(String userEmail) { this.userEmail = userEmail; }
        public int getTrainId() { return trainId; }
        public void setTrainId(int trainId) { this.trainId = trainId; }
        public String getTrainNumber() { return trainNumber; }
        public void setTrainNumber(String trainNumber) { this.trainNumber = trainNumber; }
        public String getTrainName() { return trainName; }
        public void setTrainName(String trainName) { this.trainName = trainName; }
        public long getScheduleId() { return scheduleId; }
        public void setScheduleId(long scheduleId) { this.scheduleId = scheduleId; }
        public java.time.LocalDate getTravelDate() { return travelDate; }
        public void setTravelDate(java.time.LocalDate travelDate) { this.travelDate = travelDate; }
        public String getSource() { return source; }
        public void setSource(String source) { this.source = source; }
        public String getDestination() { return destination; }
        public void setDestination(String destination) { this.destination = destination; }
        public int getSeatsBooked() { return seatsBooked; }
        public void setSeatsBooked(int seatsBooked) { this.seatsBooked = seatsBooked; }
        public BigDecimal getFarePerSeat() { return farePerSeat; }
        public void setFarePerSeat(BigDecimal farePerSeat) { this.farePerSeat = farePerSeat; }
        public BigDecimal getFareTotal() { return fareTotal; }
        public void setFareTotal(BigDecimal fareTotal) { this.fareTotal = fareTotal; }
        public String getBookingStatus() { return bookingStatus; }
        public void setBookingStatus(String bookingStatus) { this.bookingStatus = bookingStatus; }
        public java.time.LocalDateTime getBookedAt() { return bookedAt; }
        public void setBookedAt(java.time.LocalDateTime bookedAt) { this.bookedAt = bookedAt; }
        public java.time.LocalDateTime getCancelledAt() { return cancelledAt; }
        public void setCancelledAt(java.time.LocalDateTime cancelledAt) { this.cancelledAt = cancelledAt; }
        public String getPaymentStatus() { return paymentStatus; }
        public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
    }

    // Holds filter values for echoing back to the view
    public static class ReportFilters {
        private final String from;
        private final String to;
        private final String trainId;
        private final String status;
        private final String userEmail;

        public ReportFilters(String from, String to, String trainId, String status, String userEmail) {
            this.from = from;
            this.to = to;
            this.trainId = trainId;
            this.status = status;
            this.userEmail = userEmail;
        }

        public String getFrom() { return from; }
        public String getTo() { return to; }
        public String getTrainId() { return trainId; }
        public String getStatus() { return status; }
        public String getUserEmail() { return userEmail; }
    }
}
