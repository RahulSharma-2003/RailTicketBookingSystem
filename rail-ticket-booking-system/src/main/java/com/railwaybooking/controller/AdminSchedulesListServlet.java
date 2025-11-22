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
 * AdminSchedulesListServlet - lists schedules for admin with search, paging and optional CSV export.
 *
 * URL: /admin/schedules
 */
@WebServlet(name = "AdminSchedulesListServlet", urlPatterns = {"/admin/schedules"})
public class AdminSchedulesListServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(AdminSchedulesListServlet.class);

    private static final int DEFAULT_PAGE = 1;
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 200;

    private DataSource dataSource;

    // Base count/select queries; WHERE clause appended if search used
    private static final String SQL_COUNT_BASE =
            "SELECT COUNT(*) FROM schedules s JOIN trains t ON s.train_id = t.train_id";

    private static final String SQL_SELECT_BASE =
            "SELECT s.schedule_id, s.train_id, t.train_number, t.name AS train_name, " +
            "       s.travel_date, s.departure_datetime, s.arrival_datetime, s.available_seats, COALESCE(s.seat_fare, t.seat_fare) AS effective_fare, s.status, s.created_at " +
            "FROM schedules s JOIN trains t ON s.train_id = t.train_id";

    @Override
    public void init() throws ServletException {
        super.init();
        try {
            this.dataSource = DBConnection.getDataSource();
        } catch (Exception e) {
            logger.error("Failed to obtain DataSource in AdminSchedulesListServlet.init()", e);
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

        String q = safeTrim(req.getParameter("q"));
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

        // Build WHERE clause if q provided - search by train name, train number, or travel_date (YYYY-MM-DD)
        String whereClause = "";
        boolean useSearch = (q != null && !q.isEmpty());
        if (useSearch) {
            whereClause = " WHERE (t.name LIKE ? OR t.train_number LIKE ? OR CAST(s.travel_date AS CHAR) LIKE ?)";
        }

        try (Connection conn = dataSource.getConnection()) {
            // Count total
            long total = 0L;
            String countSql = SQL_COUNT_BASE + whereClause;
            try (PreparedStatement psCount = conn.prepareStatement(countSql)) {
                if (useSearch) {
                    String like = "%" + q + "%";
                    psCount.setString(1, like);
                    psCount.setString(2, like);
                    psCount.setString(3, like);
                }
                try (ResultSet rs = psCount.executeQuery()) {
                    if (rs.next()) total = rs.getLong(1);
                }
            }

            // CSV export (no paging)
            if (doCsv) {
                String selectSql = SQL_SELECT_BASE + whereClause + " ORDER BY s.travel_date DESC, t.train_number ASC";
                try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                    if (useSearch) {
                        String like = "%" + q + "%";
                        ps.setString(1, like);
                        ps.setString(2, like);
                        ps.setString(3, like);
                    }
                    resp.setContentType("text/csv");
                    resp.setCharacterEncoding("UTF-8");
                    String filename = "schedules_export.csv";
                    resp.setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
                    try (ResultSet rs = ps.executeQuery();
                         PrintWriter out = resp.getWriter()) {
                        out.println("scheduleId,trainId,trainNumber,trainName,travelDate,departureDatetime,arrivalDatetime,availableSeats,effectiveFare,status,createdAt");
                        while (rs.next()) {
                            long scheduleId = rs.getLong("schedule_id");
                            long trainId = rs.getLong("train_id");
                            String trainNumber = safeCsv(rs.getString("train_number"));
                            String trainName = safeCsv(rs.getString("train_name"));
                            Date travelDate = rs.getDate("travel_date");
                            Timestamp dep = rs.getTimestamp("departure_datetime");
                            Timestamp arr = rs.getTimestamp("arrival_datetime");
                            int avail = rs.getInt("available_seats");
                            BigDecimal fare = rs.getBigDecimal("effective_fare");
                            String statusVal = safeCsv(rs.getString("status"));
                            Timestamp created = rs.getTimestamp("created_at");

                            out.printf("%d,%d,%s,%s,%s,%s,%s,%d,%s,%s,%s%n",
                                    scheduleId,
                                    trainId,
                                    trainNumber,
                                    trainName,
                                    (travelDate != null ? travelDate.toString() : ""),
                                    (dep != null ? dep.toString() : ""),
                                    (arr != null ? arr.toString() : ""),
                                    avail,
                                    (fare != null ? fare.toPlainString() : ""),
                                    statusVal,
                                    (created != null ? created.toString() : "")
                            );
                        }
                        out.flush();
                    }
                }
                return;
            }

            // Pagination math
            int totalPages = (int) Math.max(1, (total + pageSize - 1) / pageSize);
            if (page > totalPages) page = totalPages;
            int offset = (page - 1) * pageSize;

            // Select with paging
            String selectSql = SQL_SELECT_BASE + whereClause + " ORDER BY s.travel_date DESC, t.train_number ASC LIMIT ? OFFSET ?";
            List<ScheduleDTO> schedules = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                int idx = 1;
                if (useSearch) {
                    String like = "%" + q + "%";
                    ps.setString(idx++, like);
                    ps.setString(idx++, like);
                    ps.setString(idx++, like);
                }
                ps.setInt(idx++, pageSize);
                ps.setInt(idx, offset);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        ScheduleDTO s = new ScheduleDTO();
                        s.setScheduleId(rs.getLong("schedule_id"));
                        s.setTrainId(rs.getLong("train_id"));
                        s.setTrainNumber(rs.getString("train_number"));
                        s.setTrainName(rs.getString("train_name"));
                        Date travelDate = rs.getDate("travel_date");
                        if (travelDate != null) s.setTravelDate(travelDate);
                        Timestamp dep = rs.getTimestamp("departure_datetime");
                        if (dep != null) s.setDepartureDatetime(new Date(dep.getTime()));
                        Timestamp arr = rs.getTimestamp("arrival_datetime");
                        if (arr != null) s.setArrivalDatetime(new Date(arr.getTime()));
                        s.setAvailableSeats(rs.getInt("available_seats"));
                        s.setSeatFare(rs.getBigDecimal("effective_fare"));
                        s.setStatus(rs.getString("status"));
                        Timestamp created = rs.getTimestamp("created_at");
                        if (created != null) s.setCreatedAt(new Date(created.getTime()));
                        schedules.add(s);
                    }
                }
            }

            // Set attributes and forward
            req.setAttribute("schedules", schedules);
            req.setAttribute("page", page);
            req.setAttribute("totalPages", totalPages);
            req.setAttribute("pageSize", pageSize);
            req.setAttribute("q", q);
            req.setAttribute("total", total);

            req.getRequestDispatcher("/admin/manage-schedules.jsp").forward(req, resp);
            return;
        } catch (SQLException e) {
            logger.error("Database error while listing schedules", e);
            req.setAttribute("error", "Unable to load schedules. Please try again later.");
            req.getRequestDispatcher("/admin/manage-schedules.jsp").forward(req, resp);
        }
    }

    // DTO for schedule row used in JSP
    public static class ScheduleDTO {
        private long scheduleId;
        private long trainId;
        private String trainNumber;
        private String trainName;
        private Date travelDate;
        private Date departureDatetime;
        private Date arrivalDatetime;
        private Integer availableSeats;
        private BigDecimal seatFare;
        private String status;
        private Date createdAt;

        public long getScheduleId() { return scheduleId; }
        public void setScheduleId(long scheduleId) { this.scheduleId = scheduleId; }
        public long getTrainId() { return trainId; }
        public void setTrainId(long trainId) { this.trainId = trainId; }
        public String getTrainNumber() { return trainNumber; }
        public void setTrainNumber(String trainNumber) { this.trainNumber = trainNumber; }
        public String getTrainName() { return trainName; }
        public void setTrainName(String trainName) { this.trainName = trainName; }
        public Date getTravelDate() { return travelDate; }
        public void setTravelDate(Date travelDate) { this.travelDate = travelDate; }
        public Date getDepartureDatetime() { return departureDatetime; }
        public void setDepartureDatetime(Date departureDatetime) { this.departureDatetime = departureDatetime; }
        public Date getArrivalDatetime() { return arrivalDatetime; }
        public void setArrivalDatetime(Date arrivalDatetime) { this.arrivalDatetime = arrivalDatetime; }
        public Integer getAvailableSeats() { return availableSeats; }
        public void setAvailableSeats(Integer availableSeats) { this.availableSeats = availableSeats; }
        public BigDecimal getSeatFare() { return seatFare; }
        public void setSeatFare(BigDecimal seatFare) { this.seatFare = seatFare; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public Date getCreatedAt() { return createdAt; }
        public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }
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
