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
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * AdminScheduleServlet - CRUD operations for schedules (ADMIN only)
 *
 * URL: /admin/schedules
 *
 * GET:
 *   - /admin/schedules?action=list                -> list schedules (default)
 *   - /admin/schedules?action=add                 -> show add form (loads trains)
 *   - /admin/schedules?action=edit&id={id}        -> show edit form (loads schedule + trains)
 *
 * POST:
 *   - /admin/schedules?action=save                -> create or update schedule
 *       params: scheduleId (optional), trainId, travelDate (yyyy-MM-dd), departureTime (HH:mm or HH:mm:ss),
 *               arrivalTime (HH:mm or HH:mm:ss), availableSeats, seatFare, status
 *
 *   - /admin/schedules?action=delete&id={id}     -> delete schedule
 */
@WebServlet(name = "AdminScheduleServlet", urlPatterns = {"/admin/schedules"})
public class AdminScheduleServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(AdminScheduleServlet.class);

    private DataSource dataSource;

    // SQL queries
    private static final String SQL_SELECT_ALL_SCHEDULES =
            "SELECT s.schedule_id, s.train_id, t.train_number, t.name AS train_name, s.travel_date, " +
            "       s.departure_datetime, s.arrival_datetime, s.available_seats, s.seat_fare, s.status " +
            "FROM schedules s JOIN trains t ON s.train_id = t.train_id " +
            "ORDER BY s.travel_date DESC, t.train_number";

    private static final String SQL_SELECT_SCHEDULE_BY_ID =
            "SELECT schedule_id, train_id, travel_date, departure_datetime, arrival_datetime, available_seats, seat_fare, status " +
            "FROM schedules WHERE schedule_id = ? LIMIT 1";

    private static final String SQL_INSERT_SCHEDULE =
            "INSERT INTO schedules (train_id, travel_date, departure_datetime, arrival_datetime, available_seats, seat_fare, status) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?)";

    private static final String SQL_UPDATE_SCHEDULE =
            "UPDATE schedules SET train_id = ?, travel_date = ?, departure_datetime = ?, arrival_datetime = ?, available_seats = ?, seat_fare = ?, status = ? " +
            "WHERE schedule_id = ?";

    private static final String SQL_DELETE_SCHEDULE =
            "DELETE FROM schedules WHERE schedule_id = ?";

    private static final String SQL_SELECT_ALL_TRAINS =
            "SELECT train_id, train_number, name FROM trains ORDER BY train_number";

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

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // Only allow ADMIN
        HttpSession session = req.getSession(false);
        if (!isAdmin(session)) {
            resp.sendRedirect(req.getContextPath() + "/admin/login");
            return;
        }

        String action = safeTrim(req.getParameter("action"));
        if (action == null || action.isEmpty()) action = "list";

        try {
            switch (action) {
                case "add":
                    // load trains for dropdown
                    List<TrainInfo> trainsForAdd = loadAllTrains();
                    req.setAttribute("trains", trainsForAdd);
                    req.getRequestDispatcher("/admin/add-schedule.jsp").forward(req, resp);
                    break;

                case "edit":
                    String idStr = safeTrim(req.getParameter("id"));
                    if (idStr == null || idStr.isEmpty()) {
                        req.setAttribute("error", "Schedule id is required for edit.");
                        resp.sendRedirect(req.getContextPath() + "/admin/schedules?action=list");
                        return;
                    }
                    long scheduleId;
                    try {
                        scheduleId = Long.parseLong(idStr);
                    } catch (NumberFormatException nfe) {
                        req.setAttribute("error", "Invalid schedule id.");
                        resp.sendRedirect(req.getContextPath() + "/admin/schedules?action=list");
                        return;
                    }
                    ScheduleDTO schedule = loadScheduleById(scheduleId);
                    if (schedule == null) {
                        req.setAttribute("error", "Schedule not found.");
                        resp.sendRedirect(req.getContextPath() + "/admin/schedules?action=list");
                        return;
                    }
                    List<TrainInfo> trainsForEdit = loadAllTrains();
                    req.setAttribute("trains", trainsForEdit);
                    req.setAttribute("schedule", schedule);
                    req.getRequestDispatcher("/admin/edit-schedule.jsp").forward(req, resp);
                    break;

                case "list":
                default:
                    List<ScheduleDTO> schedules = loadAllSchedules();
                    req.setAttribute("schedules", schedules);
                    req.getRequestDispatcher("/admin/manage-schedules.jsp").forward(req, resp);
                    break;
            }
        } catch (SQLException e) {
            logger.error("Database error in AdminScheduleServlet GET action=" + action, e);
            req.setAttribute("error", "Internal server error. Please try again later.");
            req.getRequestDispatcher("/admin/manage-schedules.jsp").forward(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // Only allow ADMIN
        HttpSession session = req.getSession(false);
        if (!isAdmin(session)) {
            resp.sendRedirect(req.getContextPath() + "/admin/login");
            return;
        }

        String action = safeTrim(req.getParameter("action"));
        if (action == null || action.isEmpty()) action = "save";

        try {
            switch (action) {
                case "save":
                    handleSave(req, resp);
                    break;
                case "delete":
                    handleDelete(req, resp);
                    break;
                default:
                    resp.sendRedirect(req.getContextPath() + "/admin/schedules?action=list");
            }
        } catch (SQLException e) {
            logger.error("Database error in AdminScheduleServlet POST action=" + action, e);
            req.setAttribute("error", "Internal server error. Please try again later.");
            req.getRequestDispatcher("/admin/manage-schedules.jsp").forward(req, resp);
        }
    }

    private void handleSave(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException, SQLException {
        String scheduleIdStr = safeTrim(req.getParameter("scheduleId"));
        String trainIdStr = safeTrim(req.getParameter("trainId"));
        String travelDateStr = safeTrim(req.getParameter("travelDate")); // yyyy-MM-dd
        String departureTimeStr = safeTrim(req.getParameter("departureTime")); // HH:mm or HH:mm:ss
        String arrivalTimeStr = safeTrim(req.getParameter("arrivalTime"));
        String availableSeatsStr = safeTrim(req.getParameter("availableSeats"));
        String seatFareStr = safeTrim(req.getParameter("seatFare"));
        String status = safeTrim(req.getParameter("status"));

        // Basic validation
        if (trainIdStr == null || trainIdStr.isEmpty() || travelDateStr == null || travelDateStr.isEmpty()) {
            req.setAttribute("error", "Train and travel date are required.");
            req.getRequestDispatcher("/admin/add-schedule.jsp").forward(req, resp);
            return;
        }

        int trainId;
        try {
            trainId = Integer.parseInt(trainIdStr);
        } catch (NumberFormatException nfe) {
            req.setAttribute("error", "Invalid train id.");
            req.getRequestDispatcher("/admin/add-schedule.jsp").forward(req, resp);
            return;
        }

        LocalDate travelDate;
        try {
            travelDate = LocalDate.parse(travelDateStr, DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (DateTimeException dte) {
            req.setAttribute("error", "Invalid travel date format. Use YYYY-MM-DD.");
            req.getRequestDispatcher("/admin/add-schedule.jsp").forward(req, resp);
            return;
        }

        // Parse datetimes (we'll construct departure_datetime and arrival_datetime by combining date + time)
        LocalDateTime departureDateTime = null;
        LocalDateTime arrivalDateTime = null;
        try {
            if (departureTimeStr != null && !departureTimeStr.isEmpty()) {
                LocalTime dt = parseTimeFlexible(departureTimeStr);
                departureDateTime = LocalDateTime.of(travelDate, dt);
            }
            if (arrivalTimeStr != null && !arrivalTimeStr.isEmpty()) {
                LocalTime at = parseTimeFlexible(arrivalTimeStr);
                arrivalDateTime = LocalDateTime.of(travelDate, at);
                // if arrival time is earlier than departure, assume arrival next day
                if (departureDateTime != null && arrivalDateTime.isBefore(departureDateTime)) {
                    arrivalDateTime = arrivalDateTime.plusDays(1);
                }
            }
        } catch (DateTimeException dte) {
            req.setAttribute("error", "Invalid time format. Use HH:mm or HH:mm:ss.");
            req.getRequestDispatcher("/admin/add-schedule.jsp").forward(req, resp);
            return;
        }

        int availableSeats = 0;
        try {
            availableSeats = Integer.parseInt(availableSeatsStr != null && !availableSeatsStr.isEmpty() ? availableSeatsStr : "0");
            if (availableSeats < 0) availableSeats = 0;
        } catch (NumberFormatException nfe) {
            req.setAttribute("error", "Invalid available seats.");
            req.getRequestDispatcher("/admin/add-schedule.jsp").forward(req, resp);
            return;
        }

        BigDecimal seatFare = BigDecimal.ZERO;
        try {
            seatFare = (seatFareStr == null || seatFareStr.isEmpty()) ? BigDecimal.ZERO : new BigDecimal(seatFareStr);
            if (seatFare.compareTo(BigDecimal.ZERO) < 0) seatFare = BigDecimal.ZERO;
        } catch (NumberFormatException nfe) {
            req.setAttribute("error", "Invalid seat fare.");
            req.getRequestDispatcher("/admin/add-schedule.jsp").forward(req, resp);
            return;
        }

        if (status == null || status.isEmpty()) status = "SCHEDULED";

        // Insert or update
        if (scheduleIdStr == null || scheduleIdStr.isEmpty()) {
            // Insert new schedule
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement(SQL_INSERT_SCHEDULE, Statement.RETURN_GENERATED_KEYS)) {

                ps.setInt(1, trainId);
                ps.setDate(2, Date.valueOf(travelDate));
                ps.setTimestamp(3, departureDateTime != null ? Timestamp.valueOf(departureDateTime) : null);
                ps.setTimestamp(4, arrivalDateTime != null ? Timestamp.valueOf(arrivalDateTime) : null);
                ps.setInt(5, availableSeats);
                ps.setBigDecimal(6, seatFare);
                ps.setString(7, status);

                int affected = ps.executeUpdate();
                if (affected == 0) {
                    req.setAttribute("error", "Failed to create schedule.");
                    req.getRequestDispatcher("/admin/add-schedule.jsp").forward(req, resp);
                    return;
                }
                long createdId = -1;
                try (ResultSet gk = ps.getGeneratedKeys()) {
                    if (gk.next()) createdId = gk.getLong(1);
                }
                logger.info("Created schedule id={} trainId={} date={}", createdId, trainId, travelDate);
                resp.sendRedirect(req.getContextPath() + "/admin/schedules?action=list&created=true");
                return;
            }
        } else {
            // Update existing schedule
            long scheduleId;
            try {
                scheduleId = Long.parseLong(scheduleIdStr);
            } catch (NumberFormatException nfe) {
                req.setAttribute("error", "Invalid schedule id.");
                req.getRequestDispatcher("/admin/manage-schedules.jsp").forward(req, resp);
                return;
            }
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement(SQL_UPDATE_SCHEDULE)) {

                ps.setInt(1, trainId);
                ps.setDate(2, Date.valueOf(travelDate));
                ps.setTimestamp(3, departureDateTime != null ? Timestamp.valueOf(departureDateTime) : null);
                ps.setTimestamp(4, arrivalDateTime != null ? Timestamp.valueOf(arrivalDateTime) : null);
                ps.setInt(5, availableSeats);
                ps.setBigDecimal(6, seatFare);
                ps.setString(7, status);
                ps.setLong(8, scheduleId);

                int updated = ps.executeUpdate();
                if (updated == 0) {
                    req.setAttribute("error", "Schedule not found or not updated.");
                    req.getRequestDispatcher("/admin/edit-schedule.jsp").forward(req, resp);
                    return;
                }
                logger.info("Updated schedule id={} trainId={} date={}", scheduleId, trainId, travelDate);
                resp.sendRedirect(req.getContextPath() + "/admin/schedules?action=list&updated=true");
                return;
            }
        }
    }

    private void handleDelete(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException, SQLException {
        String idStr = safeTrim(req.getParameter("id"));
        if (idStr == null || idStr.isEmpty()) {
            req.setAttribute("error", "Schedule id is required for delete.");
            req.getRequestDispatcher("/admin/manage-schedules.jsp").forward(req, resp);
            return;
        }
        long scheduleId;
        try {
            scheduleId = Long.parseLong(idStr);
        } catch (NumberFormatException nfe) {
            req.setAttribute("error", "Invalid schedule id.");
            req.getRequestDispatcher("/admin/manage-schedules.jsp").forward(req, resp);
            return;
        }

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_DELETE_SCHEDULE)) {
            ps.setLong(1, scheduleId);
            int deleted = ps.executeUpdate();
            if (deleted == 0) {
                req.setAttribute("error", "Schedule not found or already deleted.");
                req.getRequestDispatcher("/admin/manage-schedules.jsp").forward(req, resp);
                return;
            }
            logger.info("Deleted schedule id={}", scheduleId);
            resp.sendRedirect(req.getContextPath() + "/admin/schedules?action=list&deleted=true");
        }
    }

    // Helper: load all schedules for list view
    private List<ScheduleDTO> loadAllSchedules() throws SQLException {
        List<ScheduleDTO> list = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_ALL_SCHEDULES);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ScheduleDTO s = new ScheduleDTO();
                s.setScheduleId(rs.getLong("schedule_id"));
                s.setTrainId(rs.getInt("train_id"));
                s.setTrainNumber(rs.getString("train_number"));
                s.setTrainName(rs.getString("train_name"));
                Date travelDate = rs.getDate("travel_date");
                s.setTravelDate(travelDate != null ? travelDate.toLocalDate() : null);
                Timestamp dep = rs.getTimestamp("departure_datetime");
                Timestamp arr = rs.getTimestamp("arrival_datetime");
                s.setDepartureDatetime(dep);
                s.setArrivalDatetime(arr);
                s.setAvailableSeats(rs.getInt("available_seats"));
                s.setSeatFare(rs.getBigDecimal("seat_fare"));
                s.setStatus(rs.getString("status"));
                list.add(s);
            }
        }
        return list;
    }

    // Helper: load schedule by id
    private ScheduleDTO loadScheduleById(long scheduleId) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_SCHEDULE_BY_ID)) {
            ps.setLong(1, scheduleId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    ScheduleDTO s = new ScheduleDTO();
                    s.setScheduleId(rs.getLong("schedule_id"));
                    s.setTrainId(rs.getInt("train_id"));
                    Date travelDate = rs.getDate("travel_date");
                    s.setTravelDate(travelDate != null ? travelDate.toLocalDate() : null);
                    s.setDepartureDatetime(rs.getTimestamp("departure_datetime"));
                    s.setArrivalDatetime(rs.getTimestamp("arrival_datetime"));
                    s.setAvailableSeats(rs.getInt("available_seats"));
                    s.setSeatFare(rs.getBigDecimal("seat_fare"));
                    s.setStatus(rs.getString("status"));
                    return s;
                }
            }
        }
        return null;
    }

    // Helper: load trains for dropdowns
    private List<TrainInfo> loadAllTrains() throws SQLException {
        List<TrainInfo> list = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_ALL_TRAINS);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                TrainInfo t = new TrainInfo();
                t.setTrainId(rs.getInt("train_id"));
                t.setTrainNumber(rs.getString("train_number"));
                t.setTrainName(rs.getString("name"));
                list.add(t);
            }
        }
        return list;
    }

    // Admin check helper
    private boolean isAdmin(HttpSession session) {
        if (session == null) return false;
        Object u = session.getAttribute("user");
        if (u == null) return false;
        if (!(u instanceof User)) return false;
        User user = (User) u;
        return "ADMIN".equalsIgnoreCase(user.getRole());
    }

    private static String safeTrim(String s) {
        return s == null ? null : s.trim();
    }

    // Parse time in HH:mm or HH:mm:ss (flexible)
    private LocalTime parseTimeFlexible(String t) {
        if (t == null) return null;
        t = t.trim();
        if (t.matches("^\\d{1,2}:\\d{2}$")) {
            return LocalTime.parse(t, DateTimeFormatter.ofPattern("H:mm"));
        } else {
            return LocalTime.parse(t, DateTimeFormatter.ofPattern("H:mm[:ss]").withResolverStyle(java.time.format.ResolverStyle.LENIENT));
        }
    }

    // DTOs
    public static class ScheduleDTO {
        private long scheduleId;
        private int trainId;
        private String trainNumber;
        private String trainName;
        private LocalDate travelDate;
        private Timestamp departureDatetime;
        private Timestamp arrivalDatetime;
        private int availableSeats;
        private BigDecimal seatFare;
        private String status;

        public long getScheduleId() { return scheduleId; }
        public void setScheduleId(long scheduleId) { this.scheduleId = scheduleId; }
        public int getTrainId() { return trainId; }
        public void setTrainId(int trainId) { this.trainId = trainId; }
        public String getTrainNumber() { return trainNumber; }
        public void setTrainNumber(String trainNumber) { this.trainNumber = trainNumber; }
        public String getTrainName() { return trainName; }
        public void setTrainName(String trainName) { this.trainName = trainName; }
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

    public static class TrainInfo {
        private int trainId;
        private String trainNumber;
        private String trainName;

        public int getTrainId() { return trainId; }
        public void setTrainId(int trainId) { this.trainId = trainId; }
        public String getTrainNumber() { return trainNumber; }
        public void setTrainNumber(String trainNumber) { this.trainNumber = trainNumber; }
        public String getTrainName() { return trainName; }
        public void setTrainName(String trainName) { this.trainName = trainName; }
    }
}
