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
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * AdminBookingReportServlet - produces booking reports for admins.
 *
 * URL: /admin/reports/bookings
 *
 * Query params:
 *   - from (YYYY-MM-DD)   optional
 *   - to   (YYYY-MM-DD)   optional
 *   - trainId (int)       optional
 *   - status  (CONFIRMED|CANCELLED|REFUNDED|FAILED) optional
 *   - email   (string, partial match) optional
 *   - page, pageSize      optional paging
 *   - export=csv          optional CSV export
 */
@WebServlet(name = "AdminBookingReportServlet", urlPatterns = {"/admin/reports/bookings"})
public class AdminBookingReportServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(AdminBookingReportServlet.class);

    private static final int DEFAULT_PAGE = 1;
    private static final int DEFAULT_PAGE_SIZE = 25;
    private static final int MAX_PAGE_SIZE = 500;

    private DataSource dataSource;

    // Base select for listing reports (joins users, trains, schedules)
    private static final String SQL_BASE_SELECT =
            "SELECT b.booking_id, b.pnr, u.name AS user_name, u.email AS user_email, " +
            "       t.name AS train_name, t.train_number, s.travel_date, b.source_station_code, b.dest_station_code, " +
            "       b.seats_booked, b.fare_total, b.status AS booking_status, " +
            "       (SELECT p.status FROM payments p WHERE p.booking_id = b.booking_id ORDER BY p.payment_id DESC LIMIT 1) AS payment_status, " +
            "       b.booked_at " +
            "FROM bookings b " +
            "JOIN users u ON b.user_id = u.user_id " +
            "JOIN trains t ON b.train_id = t.train_id " +
            "JOIN schedules s ON b.schedule_id = s.schedule_id ";

    // Count and sum base (we will append same WHERE)
    private static final String SQL_BASE_COUNT = "SELECT COUNT(*) FROM bookings b JOIN users u ON b.user_id = u.user_id JOIN trains t ON b.train_id = t.train_id JOIN schedules s ON b.schedule_id = s.schedule_id ";
    private static final String SQL_BASE_SUM = "SELECT COALESCE(SUM(b.fare_total),0) FROM bookings b JOIN users u ON b.user_id = u.user_id JOIN trains t ON b.train_id = t.train_id JOIN schedules s ON b.schedule_id = s.schedule_id ";

    // Optional: load train list for filter dropdown
    private static final String SQL_SELECT_TRAINS = "SELECT train_id, train_number, name FROM trains ORDER BY train_number";

    @Override
    public void init() throws ServletException {
        super.init();
        try {
            dataSource = DBConnection.getDataSource();
        } catch (Exception e) {
            logger.error("Failed to obtain DataSource in AdminBookingReportServlet.init()", e);
            throw new ServletException("Database initialization error", e);
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // Admin auth
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("user") == null) {
            resp.sendRedirect(req.getContextPath() + "/admin/login");
            return;
        }
        Object u = session.getAttribute("user");
        if (!(u instanceof User) || !"ADMIN".equalsIgnoreCase(((User) u).getRole())) {
            resp.sendRedirect(req.getContextPath() + "/admin/login");
            return;
        }

        String fromStr = safeTrim(req.getParameter("from"));
        String toStr = safeTrim(req.getParameter("to"));
        String trainIdStr = safeTrim(req.getParameter("trainId"));
        String status = safeTrim(req.getParameter("status"));
        String email = safeTrim(req.getParameter("email"));
        String export = safeTrim(req.getParameter("export"));

        int page = DEFAULT_PAGE;
        int pageSize = DEFAULT_PAGE_SIZE;
        try {
            String p = req.getParameter("page");
            if (p != null) page = Math.max(1, Integer.parseInt(p));
        } catch (NumberFormatException ignored) {}
        try {
            String ps = req.getParameter("pageSize");
            if (ps != null) {
                pageSize = Integer.parseInt(ps);
                if (pageSize <= 0) pageSize = DEFAULT_PAGE_SIZE;
                if (pageSize > MAX_PAGE_SIZE) pageSize = MAX_PAGE_SIZE;
            }
        } catch (NumberFormatException ignored) {}

        boolean doCsv = "csv".equalsIgnoreCase(export);

        // Build WHERE clause dynamically
        StringBuilder where = new StringBuilder();
        List<Object> params = new ArrayList<>();

        if (fromStr != null && !fromStr.isEmpty()) {
            where.append(where.length() == 0 ? " WHERE " : " AND ");
            where.append(" s.travel_date >= ? ");
            params.add(java.sql.Date.valueOf(fromStr));
        }
        if (toStr != null && !toStr.isEmpty()) {
            where.append(where.length() == 0 ? " WHERE " : " AND ");
            where.append(" s.travel_date <= ? ");
            params.add(java.sql.Date.valueOf(toStr));
        }
        if (trainIdStr != null && !trainIdStr.isEmpty()) {
            try {
                long trainId = Long.parseLong(trainIdStr);
                where.append(where.length() == 0 ? " WHERE " : " AND ");
                where.append(" t.train_id = ? ");
                params.add(trainId);
            } catch (NumberFormatException ignored) {
                // ignore invalid trainId
            }
        }
        if (status != null && !status.isEmpty()) {
            where.append(where.length() == 0 ? " WHERE " : " AND ");
            where.append(" b.status = ? ");
            params.add(status);
        }
        if (email != null && !email.isEmpty()) {
            where.append(where.length() == 0 ? " WHERE " : " AND ");
            where.append(" u.email LIKE ? ");
            params.add("%" + email + "%");
        }

        // Build order & paging
        String orderClause = " ORDER BY b.booked_at DESC ";
        int offset = (page - 1) * pageSize;

        try (Connection conn = dataSource.getConnection()) {
            // load trains for filter dropdown (non-critical)
            List<TrainDTO> trains = new ArrayList<>();
            try (PreparedStatement pTr = conn.prepareStatement(SQL_SELECT_TRAINS);
                 ResultSet rs = pTr.executeQuery()) {
                while (rs.next()) {
                    TrainDTO t = new TrainDTO();
                    t.setTrainId(rs.getLong("train_id"));
                    t.setTrainNumber(rs.getString("train_number"));
                    t.setName(rs.getString("name"));
                    trains.add(t);
                }
            } catch (SQLException e) {
                logger.warn("Unable to load trains for filter", e);
            }
            req.setAttribute("trains", trains);

            // total count
            long total = 0L;
            String countSql = SQL_BASE_COUNT + where.toString();
            try (PreparedStatement psCount = conn.prepareStatement(countSql)) {
                bindParams(psCount, params);
                try (ResultSet rs = psCount.executeQuery()) {
                    if (rs.next()) total = rs.getLong(1);
                }
            }

            // total revenue (sum)
            BigDecimal totalRevenue = BigDecimal.ZERO;
            String sumSql = SQL_BASE_SUM + where.toString();
            try (PreparedStatement psSum = conn.prepareStatement(sumSql)) {
                bindParams(psSum, params);
                try (ResultSet rs = psSum.executeQuery()) {
                    if (rs.next()) totalRevenue = rs.getBigDecimal(1) != null ? rs.getBigDecimal(1) : BigDecimal.ZERO;
                }
            }

            // CSV export: stream all matched rows (no paging)
            if (doCsv) {
                String selectCsv = SQL_BASE_SELECT + where.toString() + " " + orderClause;
                try (PreparedStatement ps = conn.prepareStatement(selectCsv)) {
                    bindParams(ps, params);
                    resp.setContentType("text/csv");
                    resp.setCharacterEncoding("UTF-8");
                    String filename = "booking_reports.csv";
                    resp.setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");

                    try (ResultSet rs = ps.executeQuery();
                         PrintWriter out = resp.getWriter()) {
                        // header
                        out.println("bookingId,pnr,userName,userEmail,trainNumber,trainName,travelDate,source,destination,seats,fareTotal,bookingStatus,paymentStatus,bookedAt");
                        while (rs.next()) {
                            long bookingId = rs.getLong("booking_id");
                            String pnr = safeCsv(rs.getString("pnr"));
                            String userName = safeCsv(rs.getString("user_name"));
                            String userEmail = safeCsv(rs.getString("user_email"));
                            String trainName = safeCsv(rs.getString("train_name"));
                            String trainNumber = safeCsv(rs.getString("train_number"));
                            Date travelDate = rs.getDate("travel_date");
                            String src = safeCsv(rs.getString("source_station_code"));
                            String dst = safeCsv(rs.getString("dest_station_code"));
                            int seats = rs.getInt("seats_booked");
                            BigDecimal fareTotal = rs.getBigDecimal("fare_total");
                            String bookingStatus = safeCsv(rs.getString("booking_status"));
                            String paymentStatus = safeCsv(rs.getString("payment_status"));
                            Timestamp bookedAt = rs.getTimestamp("booked_at");

                            out.printf("%d,%s,%s,%s,%s,%s,%s,%s,%s,%d,%s,%s,%s,%s%n",
                                    bookingId,
                                    pnr,
                                    userName,
                                    userEmail,
                                    trainNumber,
                                    trainName,
                                    (travelDate != null ? travelDate.toString() : ""),
                                    src,
                                    dst,
                                    seats,
                                    (fareTotal != null ? fareTotal.toPlainString() : "0"),
                                    bookingStatus,
                                    paymentStatus,
                                    (bookedAt != null ? bookedAt.toString() : "")
                            );
                        }
                        out.flush();
                    }
                }
                return;
            }

            // paging select
            List<ReportDTO> reports = new ArrayList<>();
            String selectSql = SQL_BASE_SELECT + where.toString() + orderClause + " LIMIT ? OFFSET ?";
            try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                int idx = bindParams(ps, params);
                ps.setInt(idx++, pageSize);
                ps.setInt(idx, offset);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        ReportDTO r = new ReportDTO();
                        r.setBookingId(rs.getLong("booking_id"));
                        r.setPnr(rs.getString("pnr"));
                        r.setUserName(rs.getString("user_name"));
                        r.setUserEmail(rs.getString("user_email"));
                        r.setTrainName(rs.getString("train_name"));
                        r.setTrainNumber(rs.getString("train_number"));
                        Date tdate = rs.getDate("travel_date");
                        if (tdate != null) r.setTravelDate(tdate);
                        r.setSourceStationCode(rs.getString("source_station_code"));
                        r.setDestStationCode(rs.getString("dest_station_code"));
                        r.setSeatsBooked(rs.getInt("seats_booked"));
                        r.setFareTotal(rs.getBigDecimal("fare_total"));
                        r.setBookingStatus(rs.getString("booking_status"));
                        r.setPaymentStatus(rs.getString("payment_status"));
                        Timestamp bookedAt = rs.getTimestamp("booked_at");
                        if (bookedAt != null) r.setBookedAt(new Date(bookedAt.getTime()));
                        reports.add(r);
                    }
                }
            }

            int totalPages = (int) Math.max(1, (total + pageSize - 1) / pageSize);
            if (page > totalPages) page = totalPages;

            // set attributes for JSP
            req.setAttribute("reports", reports);
            req.setAttribute("page", page);
            req.setAttribute("pageSize", pageSize);
            req.setAttribute("totalPages", totalPages);
            req.setAttribute("totalBookings", total);
            req.setAttribute("totalRevenue", totalRevenue);
            req.setAttribute("from", fromStr);
            req.setAttribute("to", toStr);
            req.setAttribute("trainId", trainIdStr);
            req.setAttribute("status", status);
            req.setAttribute("email", email);

            req.getRequestDispatcher("/admin/booking-reports.jsp").forward(req, resp);

        } catch (SQLException ex) {
            logger.error("Database error while generating booking report", ex);
            req.setAttribute("error", "Unable to generate report. Please try again later.");
            req.getRequestDispatcher("/admin/booking-reports.jsp").forward(req, resp);
        }
    }

    /**
     * Bind params list to PreparedStatement. Returns next bind index (1-based) after last bound.
     */
    private static int bindParams(PreparedStatement ps, List<Object> params) throws SQLException {
        int idx = 1;
        for (Object p : params) {
            if (p instanceof java.sql.Date) {
                ps.setDate(idx++, (java.sql.Date) p);
            } else if (p instanceof Integer) {
                ps.setInt(idx++, (Integer) p);
            } else if (p instanceof Long) {
                ps.setLong(idx++, (Long) p);
            } else if (p instanceof BigDecimal) {
                ps.setBigDecimal(idx++, (BigDecimal) p);
            } else {
                ps.setObject(idx++, p);
            }
        }
        return idx;
    }

    // Simple DTOs for JSP use
    public static class ReportDTO {
        private long bookingId;
        private String pnr;
        private String userName;
        private String userEmail;
        private String trainName;
        private String trainNumber;
        private Date travelDate;
        private String sourceStationCode;
        private String destStationCode;
        private int seatsBooked;
        private BigDecimal fareTotal;
        private String bookingStatus;
        private String paymentStatus;
        private Date bookedAt;

        // getters/setters
        public long getBookingId() { return bookingId; }
        public void setBookingId(long bookingId) { this.bookingId = bookingId; }
        public String getPnr() { return pnr; }
        public void setPnr(String pnr) { this.pnr = pnr; }
        public String getUserName() { return userName; }
        public void setUserName(String userName) { this.userName = userName; }
        public String getUserEmail() { return userEmail; }
        public void setUserEmail(String userEmail) { this.userEmail = userEmail; }
        public String getTrainName() { return trainName; }
        public void setTrainName(String trainName) { this.trainName = trainName; }
        public String getTrainNumber() { return trainNumber; }
        public void setTrainNumber(String trainNumber) { this.trainNumber = trainNumber; }
        public Date getTravelDate() { return travelDate; }
        public void setTravelDate(Date travelDate) { this.travelDate = travelDate; }
        public String getSourceStationCode() { return sourceStationCode; }
        public void setSourceStationCode(String sourceStationCode) { this.sourceStationCode = sourceStationCode; }
        public String getDestStationCode() { return destStationCode; }
        public void setDestStationCode(String destStationCode) { this.destStationCode = destStationCode; }
        public int getSeatsBooked() { return seatsBooked; }
        public void setSeatsBooked(int seatsBooked) { this.seatsBooked = seatsBooked; }
        public BigDecimal getFareTotal() { return fareTotal; }
        public void setFareTotal(BigDecimal fareTotal) { this.fareTotal = fareTotal; }
        public String getBookingStatus() { return bookingStatus; }
        public void setBookingStatus(String bookingStatus) { this.bookingStatus = bookingStatus; }
        public String getPaymentStatus() { return paymentStatus; }
        public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
        public Date getBookedAt() { return bookedAt; }
        public void setBookedAt(Date bookedAt) { this.bookedAt = bookedAt; }
    }

    public static class TrainDTO {
        private long trainId;
        private String trainNumber;
        private String name;
        public long getTrainId() { return trainId; }
        public void setTrainId(long trainId) { this.trainId = trainId; }
        public String getTrainNumber() { return trainNumber; }
        public void setTrainNumber(String trainNumber) { this.trainNumber = trainNumber; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }

    private static String safeTrim(String s) {
        return s == null ? null : s.trim();
    }

    private static String safeCsv(String s) {
        if (s == null) return "";
        String out = s.replace("\"", "\"\"");
        if (out.contains(",") || out.contains("\"") || out.contains("\n") || out.contains("\r")) {
            out = "\"" + out + "\"";
        }
        return out.replace("\r", " ").replace("\n", " ");
    }
}
