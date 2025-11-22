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
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * SearchTrainServlet - handles searching trains by source, destination and travel date.
 *
 * Supports query parameters:
 *   - source (preferred) or src
 *   - destination (preferred) or dst
 *   - date (yyyy-MM-dd)
 *   - seats (optional, default 1)
 *
 * Forwards to /WEB-INF/views/search.jsp (or /search.jsp) with attributes:
 *   - schedules : List<TrainSearchResult>
 *   - source, destination, date, seats
 *   - error (optional)
 */
@WebServlet(name = "SearchTrainServlet", urlPatterns = {"/search"})
public class SearchTrainServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(SearchTrainServlet.class);

    /*
     * SQL explanation:
     *  - We join trains -> routes (source & dest) -> schedules
     *  - Use COALESCE(schedule.seat_fare, train.seat_fare) as seat fare
     *  - Use schedule departure_datetime / arrival_datetime for formatting in the view
     */
    private static final String SQL_SEARCH_TRAINS =
            "SELECT t.train_id, t.train_number, t.name AS train_name, " +
            "       COALESCE(s.seat_fare, t.seat_fare) AS seat_fare, " +
            "       s.schedule_id, s.travel_date, s.available_seats, " +
            "       s.departure_datetime, s.arrival_datetime, " +
            "       r1.station_code AS src_code, r2.station_code AS dst_code, " +
            "       r1.station_order AS src_order, r2.station_order AS dst_order " +
            "FROM trains t " +
            "JOIN routes r1 ON t.train_id = r1.train_id AND r1.station_code = ? " +
            "JOIN routes r2 ON t.train_id = r2.train_id AND r2.station_code = ? " +
            "JOIN schedules s ON t.train_id = s.train_id AND s.travel_date = ? " +
            "WHERE r1.station_order < r2.station_order AND s.available_seats >= ? " +
            "ORDER BY s.travel_date, t.train_number";

    private DataSource dataSource;

    @Override
    public void init() throws ServletException {
        super.init();
        try {
            this.dataSource = DBConnection.getDataSource();
        } catch (Exception e) {
            logger.error("Unable to obtain DataSource in SearchTrainServlet.init()", e);
            throw new ServletException("Database initialization error", e);
        }
    }

    /**
     * GET: show search page or perform search (if query parameters provided).
     * The search form in index.jsp uses GET, so we support GET search as well.
     */
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // If query parameters are present, perform search; otherwise just forward to view.
        String maybeSource = safeTrim(firstNonNull(req.getParameter("source"), req.getParameter("src")));
        String maybeDestination = safeTrim(firstNonNull(req.getParameter("destination"), req.getParameter("dst")));
        String maybeDate = safeTrim(req.getParameter("date"));
        String maybeSeats = safeTrim(req.getParameter("seats"));

        // If no search params provided, just forward to JSP to show empty form
        if ((maybeSource == null || maybeSource.isEmpty()) &&
            (maybeDestination == null || maybeDestination.isEmpty()) &&
            (maybeDate == null || maybeDate.isEmpty())) {
            req.getRequestDispatcher("/WEB-INF/views/search.jsp").forward(req, resp);
            return;
        }

        // Otherwise perform search (reuse doPost logic)
        doSearch(req, resp, maybeSource, maybeDestination, maybeDate, maybeSeats);
    }

    /**
     * POST: perform search
     */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String source = safeTrim(firstNonNull(req.getParameter("source"), req.getParameter("src")));
        String destination = safeTrim(firstNonNull(req.getParameter("destination"), req.getParameter("dst")));
        String dateStr = safeTrim(req.getParameter("date"));
        String seatsStr = safeTrim(req.getParameter("seats"));

        doSearch(req, resp, source, destination, dateStr, seatsStr);
    }

    /**
     * Core search logic extracted so both GET and POST can use it.
     */
    private void doSearch(HttpServletRequest req, HttpServletResponse resp,
                          String source, String destination, String dateStr, String seatsStr)
            throws ServletException, IOException {

        // Echo back to view (use attribute names expected by JSP)
        req.setAttribute("source", source);
        req.setAttribute("destination", destination);
        req.setAttribute("date", dateStr);
        req.setAttribute("seats", seatsStr != null ? seatsStr : "1");

        // Basic validation
        if (source == null || source.isEmpty() ||
            destination == null || destination.isEmpty() ||
            dateStr == null || dateStr.isEmpty()) {

            req.setAttribute("error", "Please provide source, destination and travel date.");
            req.getRequestDispatcher("/WEB-INF/views/search.jsp").forward(req, resp);
            return;
        }

        if (source.equalsIgnoreCase(destination)) {
            req.setAttribute("error", "Source and destination cannot be the same.");
            req.getRequestDispatcher("/WEB-INF/views/search.jsp").forward(req, resp);
            return;
        }

        LocalDate travelDate;
        try {
            travelDate = LocalDate.parse(dateStr);
        } catch (DateTimeParseException ex) {
            req.setAttribute("error", "Invalid date format. Use YYYY-MM-DD.");
            req.getRequestDispatcher("/WEB-INF/views/search.jsp").forward(req, resp);
            return;
        }

        int seatsRequested = 1;
        if (seatsStr != null && !seatsStr.isEmpty()) {
            try {
                seatsRequested = Integer.parseInt(seatsStr);
                if (seatsRequested <= 0) seatsRequested = 1;
            } catch (NumberFormatException ex) {
                seatsRequested = 1;
            }
        }

        List<TrainSearchResult> schedules = new ArrayList<>();

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SEARCH_TRAINS)) {

            ps.setString(1, source.toUpperCase());
            ps.setString(2, destination.toUpperCase());
            ps.setDate(3, Date.valueOf(travelDate));
            ps.setInt(4, seatsRequested);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    TrainSearchResult r = new TrainSearchResult();
                    r.setTrainId(rs.getInt("train_id"));
                    r.setTrainNumber(rs.getString("train_number"));
                    r.setTrainName(rs.getString("train_name"));
                    r.setSeatFare(rs.getBigDecimal("seat_fare"));
                    r.setScheduleId(rs.getLong("schedule_id"));

                    // travel_date may be DATE; keep both travelDate and timestamps for view
                    Date tDate = rs.getDate("travel_date");
                    if (tDate != null) r.setTravelDate(tDate.toLocalDate());

                    Timestamp depTs = rs.getTimestamp("departure_datetime");
                    Timestamp arrTs = rs.getTimestamp("arrival_datetime");
                    r.setDepartureDatetime(depTs);
                    r.setArrivalDatetime(arrTs);

                    r.setAvailableSeats(rs.getInt("available_seats"));
                    r.setSrcCode(rs.getString("src_code"));
                    r.setDstCode(rs.getString("dst_code"));
                    r.setSrcOrder(rs.getInt("src_order"));
                    r.setDstOrder(rs.getInt("dst_order"));

                    schedules.add(r);
                }
            }

            // Set attribute name expected by JSP
            req.setAttribute("schedules", schedules);
            req.getRequestDispatcher("/WEB-INF/views/search.jsp").forward(req, resp);

        } catch (SQLException e) {
            logger.error("Database error during train search (src={}, dst={}, date={})", source, destination, dateStr, e);
            req.setAttribute("error", "Internal server error while searching trains. Please try again later.");
            req.getRequestDispatcher("/WEB-INF/views/search.jsp").forward(req, resp);
        }
    }

    private static String safeTrim(String s) {
        return s == null ? null : s.trim();
    }

    private static String firstNonNull(String a, String b) {
        return (a != null && !a.isEmpty()) ? a : b;
    }

    /**
     * DTO used by the view. Mapped fields match what's expected in search.jsp.
     * Consider moving to com.railwaybooking.model if you want reuse elsewhere.
     */
    public static class TrainSearchResult {
        private long scheduleId;
        private int trainId;
        private String trainNumber;
        private String trainName;
        private BigDecimal seatFare;
        private java.time.LocalDate travelDate;
        private Timestamp departureDatetime; // used by fmt:formatDate in JSP
        private Timestamp arrivalDatetime;
        private int availableSeats;
        private String srcCode;
        private String dstCode;
        private int srcOrder;
        private int dstOrder;

        // Getters / setters
        public long getScheduleId() { return scheduleId; }
        public void setScheduleId(long scheduleId) { this.scheduleId = scheduleId; }

        public int getTrainId() { return trainId; }
        public void setTrainId(int trainId) { this.trainId = trainId; }

        public String getTrainNumber() { return trainNumber; }
        public void setTrainNumber(String trainNumber) { this.trainNumber = trainNumber; }

        public String getTrainName() { return trainName; }
        public void setTrainName(String trainName) { this.trainName = trainName; }

        public BigDecimal getSeatFare() { return seatFare; }
        public void setSeatFare(BigDecimal seatFare) { this.seatFare = seatFare; }

        public java.time.LocalDate getTravelDate() { return travelDate; }
        public void setTravelDate(java.time.LocalDate travelDate) { this.travelDate = travelDate; }

        public Timestamp getDepartureDatetime() { return departureDatetime; }
        public void setDepartureDatetime(Timestamp departureDatetime) { this.departureDatetime = departureDatetime; }

        public Timestamp getArrivalDatetime() { return arrivalDatetime; }
        public void setArrivalDatetime(Timestamp arrivalDatetime) { this.arrivalDatetime = arrivalDatetime; }

        public int getAvailableSeats() { return availableSeats; }
        public void setAvailableSeats(int availableSeats) { this.availableSeats = availableSeats; }

        public String getSrcCode() { return srcCode; }
        public void setSrcCode(String srcCode) { this.srcCode = srcCode; }

        public String getDstCode() { return dstCode; }
        public void setDstCode(String dstCode) { this.dstCode = dstCode; }

        public int getSrcOrder() { return srcOrder; }
        public void setSrcOrder(int srcOrder) { this.srcOrder = srcOrder; }

        public int getDstOrder() { return dstOrder; }
        public void setDstOrder(int dstOrder) { this.dstOrder = dstOrder; }
    }
}
