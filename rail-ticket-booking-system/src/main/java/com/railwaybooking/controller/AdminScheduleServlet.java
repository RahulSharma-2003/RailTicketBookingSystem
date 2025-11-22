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
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * AdminScheduleServlet
 *
 * GET  /admin/schedules/new  -> show add-schedule.jsp (expects "trains" attribute: List of train DTOs)
 * POST /admin/schedules      -> create new schedule (requires ADMIN)
 */
@WebServlet(name = "AdminScheduleServlet", urlPatterns = {"/admin/schedules", "/admin/schedules/new"})
public class AdminScheduleServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(AdminScheduleServlet.class);

    private DataSource dataSource;

    // Query trains (for the select list)
    private static final String SQL_SELECT_TRAINS =
            "SELECT train_id, train_number, name, total_seats, seat_fare FROM trains ORDER BY created_at DESC";

    // Query train total seats (fallback)
    private static final String SQL_SELECT_TRAIN_SEATS =
            "SELECT total_seats FROM trains WHERE train_id = ? LIMIT 1";

    // Insert schedule
    private static final String SQL_INSERT_SCHEDULE =
            "INSERT INTO schedules (train_id, travel_date, departure_datetime, arrival_datetime, available_seats, seat_fare, status, created_at) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, NOW())";

    @Override
    public void init() throws ServletException {
        super.init();
        try {
            this.dataSource = DBConnection.getDataSource();
        } catch (Exception e) {
            logger.error("Failed to obtain DataSource in AdminScheduleServlet.init()", e);
            throw new ServletException("Database initialization error", e);
        }
    }

    /**
     * GET loads train list and shows form.
     */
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

        // load trains
        List<TrainDTO> trains = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_TRAINS);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                TrainDTO t = new TrainDTO();
                t.setTrainId(rs.getLong("train_id"));
                t.setTrainNumber(rs.getString("train_number"));
                t.setName(rs.getString("name"));
                t.setTotalSeats(rs.getInt("total_seats"));
                BigDecimal fare = rs.getBigDecimal("seat_fare");
                t.setSeatFare(fare);
                trains.add(t);
            }
        } catch (SQLException e) {
            logger.error("Failed to load trains for schedule form", e);
            req.setAttribute("error", "Unable to load trains. Please try again later.");
        }

        req.setAttribute("trains", trains);
        req.getRequestDispatcher("/admin/add-schedule.jsp").forward(req, resp);
    }

    /**
     * POST handles schedule creation.
     */
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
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

        // Read params
        String trainIdStr = safeTrim(req.getParameter("trainId"));
        String travelDateStr = safeTrim(req.getParameter("travelDate"));
        String departureDatetimeStr = safeTrim(req.getParameter("departureDatetime")); // may be "YYYY-MM-DDTHH:mm"
        String arrivalDatetimeStr = safeTrim(req.getParameter("arrivalDatetime"));
        String availableSeatsStr = safeTrim(req.getParameter("availableSeats"));
        String seatFareStr = safeTrim(req.getParameter("seatFare"));
        String status = safeTrim(req.getParameter("status"));
        String remarks = safeTrim(req.getParameter("remarks"));

        // Keep echoed params if form needs to re-display
        req.setAttribute("trainId", trainIdStr);
        req.setAttribute("travelDate", travelDateStr);
        req.setAttribute("departureDatetime", departureDatetimeStr);
        req.setAttribute("arrivalDatetime", arrivalDatetimeStr);
        req.setAttribute("availableSeats", availableSeatsStr);
        req.setAttribute("seatFare", seatFareStr);
        req.setAttribute("status", status);
        req.setAttribute("remarks", remarks);

        // Basic validation
        if (trainIdStr == null || trainIdStr.isEmpty() ||
            travelDateStr == null || travelDateStr.isEmpty()) {
            req.setAttribute("error", "Please select a train and travel date.");
            // reload trains for the form
            doGet(req, resp);
            return;
        }

        long trainId;
        try {
            trainId = Long.parseLong(trainIdStr);
        } catch (NumberFormatException nfe) {
            req.setAttribute("error", "Invalid train selection.");
            doGet(req, resp);
            return;
        }

        LocalDate travelDate;
        try {
            travelDate = LocalDate.parse(travelDateStr);
        } catch (DateTimeParseException dtpe) {
            req.setAttribute("error", "Invalid travel date format. Use YYYY-MM-DD.");
            doGet(req, resp);
            return;
        }

        // Parse datetimes if provided
        Timestamp departureTs = null;
        if (departureDatetimeStr != null && !departureDatetimeStr.isEmpty()) {
            // HTML5 datetime-local uses 'T' between date and time, may not include seconds.
            try {
                LocalDateTime ldt = LocalDateTime.parse(departureDatetimeStr);
                departureTs = Timestamp.valueOf(ldt);
            } catch (DateTimeParseException ex1) {
                // Try a tolerant replace approach: replace 'T' with space then parse basic pattern
                try {
                    String val = departureDatetimeStr.replace('T', ' ');
                    // append :00 seconds if not present
                    if (val.length() == 16) val = val + ":00";
                    departureTs = Timestamp.valueOf(val);
                } catch (Exception ex2) {
                    req.setAttribute("error", "Invalid departure datetime format.");
                    doGet(req, resp);
                    return;
                }
            }
        }

        Timestamp arrivalTs = null;
        if (arrivalDatetimeStr != null && !arrivalDatetimeStr.isEmpty()) {
            try {
                LocalDateTime ldt = LocalDateTime.parse(arrivalDatetimeStr);
                arrivalTs = Timestamp.valueOf(ldt);
            } catch (DateTimeParseException ex1) {
                try {
                    String val = arrivalDatetimeStr.replace('T', ' ');
                    if (val.length() == 16) val = val + ":00";
                    arrivalTs = Timestamp.valueOf(val);
                } catch (Exception ex2) {
                    req.setAttribute("error", "Invalid arrival datetime format.");
                    doGet(req, resp);
                    return;
                }
            }
        }

        // availableSeats: if missing, fallback to train.total_seats
        Integer availableSeats = null;
        if (availableSeatsStr != null && !availableSeatsStr.isEmpty()) {
            try {
                int as = Integer.parseInt(availableSeatsStr);
                if (as < 0) throw new NumberFormatException("negative");
                availableSeats = as;
            } catch (NumberFormatException nfe) {
                req.setAttribute("error", "Invalid available seats. Enter a non-negative integer.");
                doGet(req, resp);
                return;
            }
        } else {
            // lookup train total_seats
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement(SQL_SELECT_TRAIN_SEATS)) {
                ps.setLong(1, trainId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        availableSeats = rs.getInt("total_seats");
                    } else {
                        req.setAttribute("error", "Selected train not found.");
                        doGet(req, resp);
                        return;
                    }
                }
            } catch (SQLException e) {
                logger.error("DB error while reading train seats for trainId=" + trainId, e);
                req.setAttribute("error", "Internal error. Please try again later.");
                doGet(req, resp);
                return;
            }
        }

        // seatFare optional override
        BigDecimal seatFare = null;
        if (seatFareStr != null && !seatFareStr.isEmpty()) {
            try {
                seatFare = new BigDecimal(seatFareStr);
                if (seatFare.compareTo(BigDecimal.ZERO) < 0) throw new NumberFormatException("negative");
            } catch (NumberFormatException nfe) {
                req.setAttribute("error", "Invalid seat fare. Enter a non-negative number.");
                doGet(req, resp);
                return;
            }
        }

        // status default
        if (status == null || status.isEmpty()) status = "SCHEDULED";

        // Insert schedule row
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT_SCHEDULE, Statement.RETURN_GENERATED_KEYS)) {

            ps.setLong(1, trainId);
            ps.setDate(2, Date.valueOf(travelDate));
            if (departureTs != null) ps.setTimestamp(3, departureTs); else ps.setNull(3, Types.TIMESTAMP);
            if (arrivalTs != null) ps.setTimestamp(4, arrivalTs); else ps.setNull(4, Types.TIMESTAMP);
            ps.setInt(5, availableSeats);
            if (seatFare != null) ps.setBigDecimal(6, seatFare); else ps.setNull(6, Types.DECIMAL);
            ps.setString(7, status);

            int affected = ps.executeUpdate();
            if (affected == 0) {
                req.setAttribute("error", "Failed to create schedule. Please try again.");
                doGet(req, resp);
                return;
            }

            long scheduleId = -1L;
            try (ResultSet gen = ps.getGeneratedKeys()) {
                if (gen.next()) scheduleId = gen.getLong(1);
            }

            logger.info("Created schedule id={} trainId={} date={} seats={}", scheduleId, trainId, travelDate, availableSeats);

            // Redirect to schedules list with success flag
            resp.sendRedirect(req.getContextPath() + "/admin/schedules?created=1&scheduleId=" + scheduleId);
            return;

        } catch (SQLException ex) {
            logger.error("Database error while inserting schedule for trainId=" + trainId + " date=" + travelDateStr, ex);

            // detect duplicate schedule (unique train_id + travel_date)
            boolean isDuplicate = false;
            if (ex instanceof SQLIntegrityConstraintViolationException ||
                    (ex.getMessage() != null && ex.getMessage().toLowerCase().contains("duplicate"))) {
                isDuplicate = true;
            }

            if (isDuplicate) {
                req.setAttribute("error", "A schedule for this train on the selected date already exists.");
                doGet(req, resp);
                return;
            }

            req.setAttribute("error", "Internal server error while creating schedule. Please try again later.");
            doGet(req, resp);
            return;
        }
    }

    private static String safeTrim(String s) {
        return s == null ? null : s.trim();
    }

    // Simple train DTO for populating select list
    public static class TrainDTO {
        private long trainId;
        private String trainNumber;
        private String name;
        private Integer totalSeats;
        private BigDecimal seatFare;

        public long getTrainId() { return trainId; }
        public void setTrainId(long trainId) { this.trainId = trainId; }
        public String getTrainNumber() { return trainNumber; }
        public void setTrainNumber(String trainNumber) { this.trainNumber = trainNumber; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public Integer getTotalSeats() { return totalSeats; }
        public void setTotalSeats(Integer totalSeats) { this.totalSeats = totalSeats; }
        public BigDecimal getSeatFare() { return seatFare; }
        public void setSeatFare(BigDecimal seatFare) { this.seatFare = seatFare; }
    }
}
