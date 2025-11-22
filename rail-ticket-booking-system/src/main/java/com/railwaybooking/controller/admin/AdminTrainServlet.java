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
import java.util.List;

/**
 * AdminTrainServlet - CRUD for Train entities (accessible to ADMIN only).
 *
 * URL: /admin/trains
 *
 * GET:
 *   - /admin/trains?action=list        -> list all trains (default)
 *   - /admin/trains?action=add         -> show add form
 *   - /admin/trains?action=edit&id=..  -> show edit form
 *
 * POST:
 *   - /admin/trains?action=save        -> create or update train
 *       params: trainId (optional), trainNumber, name, totalSeats, seatFare
 *
 *   - /admin/trains?action=delete&id=.. -> delete train
 */
@WebServlet(name = "AdminTrainServlet", urlPatterns = {"/admin/trains"})
public class AdminTrainServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(AdminTrainServlet.class);

    private DataSource dataSource;

    private static final String SQL_SELECT_ALL_TRAINS =
            "SELECT train_id, train_number, name, total_seats, seat_fare, created_at FROM trains ORDER BY train_number";

    private static final String SQL_SELECT_TRAIN_BY_ID =
            "SELECT train_id, train_number, name, total_seats, seat_fare FROM trains WHERE train_id = ? LIMIT 1";

    private static final String SQL_INSERT_TRAIN =
            "INSERT INTO trains (train_number, name, total_seats, seat_fare) VALUES (?, ?, ?, ?)";

    private static final String SQL_UPDATE_TRAIN =
            "UPDATE trains SET train_number = ?, name = ?, total_seats = ?, seat_fare = ? WHERE train_id = ?";

    private static final String SQL_DELETE_TRAIN =
            "DELETE FROM trains WHERE train_id = ?";

    @Override
    public void init() throws ServletException {
        super.init();
        try {
            this.dataSource = DBConnection.getDataSource();
        } catch (Exception e) {
            logger.error("Failed to obtain DataSource in AdminTrainServlet.init()", e);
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
                    // show add form
                    req.getRequestDispatcher("/admin/add-train.jsp").forward(req, resp);
                    break;
                case "edit":
                    String idStr = safeTrim(req.getParameter("id"));
                    if (idStr == null || idStr.isEmpty()) {
                        req.setAttribute("error", "Train id is required for edit.");
                        resp.sendRedirect(req.getContextPath() + "/admin/trains?action=list");
                        return;
                    }
                    try {
                        int trainId = Integer.parseInt(idStr);
                        Train train = loadTrainById(trainId);
                        if (train == null) {
                            req.setAttribute("error", "Train not found.");
                            resp.sendRedirect(req.getContextPath() + "/admin/trains?action=list");
                            return;
                        }
                        req.setAttribute("train", train);
                        req.getRequestDispatcher("/admin/edit-train.jsp").forward(req, resp);
                    } catch (NumberFormatException nfe) {
                        req.setAttribute("error", "Invalid train id.");
                        resp.sendRedirect(req.getContextPath() + "/admin/trains?action=list");
                    }
                    break;
                case "list":
                default:
                    List<Train> trains = loadAllTrains();
                    req.setAttribute("trains", trains);
                    req.getRequestDispatcher("/admin/manage-trains.jsp").forward(req, resp);
                    break;
            }
        } catch (SQLException e) {
            logger.error("Database error in AdminTrainServlet GET action=" + action, e);
            req.setAttribute("error", "Internal server error. Please try again later.");
            req.getRequestDispatcher("/admin/manage-trains.jsp").forward(req, resp);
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
                    resp.sendRedirect(req.getContextPath() + "/admin/trains?action=list");
            }
        } catch (SQLException e) {
            logger.error("Database error in AdminTrainServlet POST action=" + action, e);
            req.setAttribute("error", "Internal server error. Please try again later.");
            req.getRequestDispatcher("/admin/manage-trains.jsp").forward(req, resp);
        }
    }

    private void handleSave(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException, SQLException {
        String trainIdStr = safeTrim(req.getParameter("trainId"));
        String trainNumber = safeTrim(req.getParameter("trainNumber"));
        String name = safeTrim(req.getParameter("name"));
        String totalSeatsStr = safeTrim(req.getParameter("totalSeats"));
        String seatFareStr = safeTrim(req.getParameter("seatFare"));

        // Basic validation
        if (trainNumber == null || trainNumber.isEmpty() || name == null || name.isEmpty()) {
            req.setAttribute("error", "Train number and name are required.");
            req.getRequestDispatcher("/admin/add-train.jsp").forward(req, resp);
            return;
        }

        int totalSeats = 0;
        try {
            totalSeats = Integer.parseInt(totalSeatsStr != null ? totalSeatsStr : "0");
            if (totalSeats < 0) totalSeats = 0;
        } catch (NumberFormatException nfe) {
            req.setAttribute("error", "Invalid total seats value.");
            req.getRequestDispatcher("/admin/add-train.jsp").forward(req, resp);
            return;
        }

        BigDecimal seatFare = BigDecimal.ZERO;
        try {
            seatFare = (seatFareStr == null || seatFareStr.isEmpty()) ? BigDecimal.ZERO : new BigDecimal(seatFareStr);
            if (seatFare.compareTo(BigDecimal.ZERO) < 0) seatFare = BigDecimal.ZERO;
        } catch (NumberFormatException nfe) {
            req.setAttribute("error", "Invalid seat fare value.");
            req.getRequestDispatcher("/admin/add-train.jsp").forward(req, resp);
            return;
        }

        if (trainIdStr == null || trainIdStr.isEmpty()) {
            // Insert new train
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement(SQL_INSERT_TRAIN, Statement.RETURN_GENERATED_KEYS)) {

                ps.setString(1, trainNumber);
                ps.setString(2, name);
                ps.setInt(3, totalSeats);
                ps.setBigDecimal(4, seatFare);
                int affected = ps.executeUpdate();
                if (affected == 0) {
                    req.setAttribute("error", "Failed to create train. Please try again.");
                    req.getRequestDispatcher("/admin/add-train.jsp").forward(req, resp);
                    return;
                }
                int createdId = -1;
                try (ResultSet gk = ps.getGeneratedKeys()) {
                    if (gk.next()) createdId = gk.getInt(1);
                }
                logger.info("Created train id={} number={} name={}", createdId, trainNumber, name);
                resp.sendRedirect(req.getContextPath() + "/admin/trains?action=list&created=true");
            }
        } else {
            // Update existing train
            int trainId;
            try {
                trainId = Integer.parseInt(trainIdStr);
            } catch (NumberFormatException nfe) {
                req.setAttribute("error", "Invalid train id.");
                req.getRequestDispatcher("/admin/manage-trains.jsp").forward(req, resp);
                return;
            }
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement(SQL_UPDATE_TRAIN)) {

                ps.setString(1, trainNumber);
                ps.setString(2, name);
                ps.setInt(3, totalSeats);
                ps.setBigDecimal(4, seatFare);
                ps.setInt(5, trainId);

                int updated = ps.executeUpdate();
                if (updated == 0) {
                    req.setAttribute("error", "Train not found or not updated.");
                    req.getRequestDispatcher("/admin/edit-train.jsp").forward(req, resp);
                    return;
                }
                logger.info("Updated train id={} number={} name={}", trainId, trainNumber, name);
                resp.sendRedirect(req.getContextPath() + "/admin/trains?action=list&updated=true");
            }
        }
    }

    private void handleDelete(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException, SQLException {
        String idStr = safeTrim(req.getParameter("id"));
        if (idStr == null || idStr.isEmpty()) {
            req.setAttribute("error", "Train id is required for delete.");
            req.getRequestDispatcher("/admin/manage-trains.jsp").forward(req, resp);
            return;
        }
        int trainId;
        try {
            trainId = Integer.parseInt(idStr);
        } catch (NumberFormatException nfe) {
            req.setAttribute("error", "Invalid train id.");
            req.getRequestDispatcher("/admin/manage-trains.jsp").forward(req, resp);
            return;
        }

        // Deleting a train will cascade-delete routes and schedules (per schema) — be cautious in prod
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_DELETE_TRAIN)) {
            ps.setInt(1, trainId);
            int deleted = ps.executeUpdate();
            if (deleted == 0) {
                req.setAttribute("error", "Train not found or already deleted.");
                req.getRequestDispatcher("/admin/manage-trains.jsp").forward(req, resp);
                return;
            }
            logger.info("Deleted train id={}", trainId);
            resp.sendRedirect(req.getContextPath() + "/admin/trains?action=list&deleted=true");
        }
    }

    // Load all trains for admin listing
    private List<Train> loadAllTrains() throws SQLException {
        List<Train> list = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_ALL_TRAINS);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Train t = new Train();
                t.setTrainId(rs.getInt("train_id"));
                t.setTrainNumber(rs.getString("train_number"));
                t.setName(rs.getString("name"));
                t.setTotalSeats(rs.getInt("total_seats"));
                t.setSeatFare(rs.getBigDecimal("seat_fare"));
                t.setCreatedAt(rs.getTimestamp("created_at"));
                list.add(t);
            }
        }
        return list;
    }

    // Load a single train by id
    private Train loadTrainById(int trainId) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_SELECT_TRAIN_BY_ID)) {
            ps.setInt(1, trainId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Train t = new Train();
                    t.setTrainId(rs.getInt("train_id"));
                    t.setTrainNumber(rs.getString("train_number"));
                    t.setName(rs.getString("name"));
                    t.setTotalSeats(rs.getInt("total_seats"));
                    t.setSeatFare(rs.getBigDecimal("seat_fare"));
                    return t;
                }
            }
        }
        return null;
    }

    // Check session is admin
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

    // Simple Train DTO (move to com.railwaybooking.model.Train if you already have it)
    public static class Train {
        private int trainId;
        private String trainNumber;
        private String name;
        private int totalSeats;
        private java.math.BigDecimal seatFare;
        private Timestamp createdAt;

        public int getTrainId() { return trainId; }
        public void setTrainId(int trainId) { this.trainId = trainId; }
        public String getTrainNumber() { return trainNumber; }
        public void setTrainNumber(String trainNumber) { this.trainNumber = trainNumber; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public int getTotalSeats() { return totalSeats; }
        public void setTotalSeats(int totalSeats) { this.totalSeats = totalSeats; }
        public java.math.BigDecimal getSeatFare() { return seatFare; }
        public void setSeatFare(java.math.BigDecimal seatFare) { this.seatFare = seatFare; }
        public Timestamp getCreatedAt() { return createdAt; }
        public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }
    }
}
