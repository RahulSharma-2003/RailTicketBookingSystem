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
 * AdminTrainsListServlet - lists trains for admin with search, paging and optional CSV export.
 *
 * URL: /admin/trains
 */
@WebServlet(name = "AdminTrainsListServlet", urlPatterns = {"/admin/trains"})
public class AdminTrainsListServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(AdminTrainsListServlet.class);

    private static final int DEFAULT_PAGE = 1;
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 200;

    private DataSource dataSource;

    // Count query (with optional WHERE clause appended)
    private static final String SQL_COUNT_BASE =
            "SELECT COUNT(*) FROM trains t";

    // Select query (with optional WHERE) — you'll append LIMIT/OFFSET parameters
    private static final String SQL_SELECT_BASE =
            "SELECT t.train_id, t.train_number, t.name, t.type, t.total_seats, t.seat_fare, t.description, t.created_at " +
            "FROM trains t";

    @Override
    public void init() throws ServletException {
        super.init();
        try {
            this.dataSource = DBConnection.getDataSource();
        } catch (Exception e) {
            logger.error("Failed to obtain DataSource in AdminTrainsListServlet.init()", e);
            throw new ServletException("Database initialization error", e);
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // Admin auth check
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

        // If CSV export requested, we'll stream all matched rows (no paging)
        boolean doCsv = "csv".equalsIgnoreCase(export);

        // Build WHERE clause if q provided
        String whereClause = "";
        boolean useSearch = (q != null && !q.isEmpty());
        if (useSearch) {
            whereClause = " WHERE (t.name LIKE ? OR t.train_number LIKE ?)";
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
                }
                try (ResultSet rs = psCount.executeQuery()) {
                    if (rs.next()) total = rs.getLong(1);
                }
            }

            // If export CSV -> ignore paging (export all matched records)
            if (doCsv) {
                String selectSql = SQL_SELECT_BASE + whereClause + " ORDER BY t.created_at DESC";
                try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                    if (useSearch) {
                        String like = "%" + q + "%";
                        ps.setString(1, like);
                        ps.setString(2, like);
                    }
                    resp.setContentType("text/csv");
                    resp.setCharacterEncoding("UTF-8");
                    String filename = "trains_export.csv";
                    resp.setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
                    try (ResultSet rs = ps.executeQuery();
                         PrintWriter out = resp.getWriter()) {
                        // CSV header
                        out.println("trainId,trainNumber,name,type,totalSeats,seatFare,createdAt,description");
                        while (rs.next()) {
                            long id = rs.getLong("train_id");
                            String trainNumber = safeCsv(rs.getString("train_number"));
                            String name = safeCsv(rs.getString("name"));
                            String type = safeCsv(rs.getString("type"));
                            int seats = rs.getInt("total_seats");
                            BigDecimal fare = rs.getBigDecimal("seat_fare");
                            Timestamp created = rs.getTimestamp("created_at");
                            String createdStr = created == null ? "" : created.toString();
                            String desc = safeCsv(rs.getString("description"));
                            out.printf("%d,%s,%s,%s,%d,%s,%s,%s%n",
                                    id, trainNumber, name, type, seats,
                                    (fare != null ? fare.toPlainString() : ""),
                                    createdStr, desc);
                        }
                        out.flush();
                    }
                }
                return;
            }

            // Calculate paging
            int totalPages = (int) Math.max(1, (total + pageSize - 1) / pageSize);
            if (page > totalPages) page = totalPages;

            int offset = (page - 1) * pageSize;

            // Select with paging
            String selectSql = SQL_SELECT_BASE + whereClause + " ORDER BY t.created_at DESC LIMIT ? OFFSET ?";
            List<TrainDTO> trains = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                int idx = 1;
                if (useSearch) {
                    String like = "%" + q + "%";
                    ps.setString(idx++, like);
                    ps.setString(idx++, like);
                }
                ps.setInt(idx++, pageSize);
                ps.setInt(idx, offset);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        TrainDTO t = new TrainDTO();
                        t.setTrainId(rs.getLong("train_id"));
                        t.setTrainNumber(rs.getString("train_number"));
                        t.setName(rs.getString("name"));
                        t.setType(rs.getString("type"));
                        t.setTotalSeats(rs.getInt("total_seats"));
                        t.setSeatFare(rs.getBigDecimal("seat_fare"));
                        Timestamp createdTs = rs.getTimestamp("created_at");
                        if (createdTs != null) t.setCreatedAt(new Date(createdTs.getTime()));
                        t.setDescription(rs.getString("description"));
                        trains.add(t);
                    }
                }
            }

            // Set attributes and forward to JSP
            req.setAttribute("trains", trains);
            req.setAttribute("page", page);
            req.setAttribute("totalPages", totalPages);
            req.setAttribute("pageSize", pageSize);
            req.setAttribute("q", q);
            req.setAttribute("total", total);

            req.getRequestDispatcher("/admin/manage-trains.jsp").forward(req, resp);
            return;
        } catch (SQLException e) {
            logger.error("Database error while listing trains", e);
            req.setAttribute("error", "Unable to load trains. Please try again later.");
            req.getRequestDispatcher("/admin/manage-trains.jsp").forward(req, resp);
        }
    }

    // DTO for trains
    public static class TrainDTO {
        private long trainId;
        private String trainNumber;
        private String name;
        private String type;
        private int totalSeats;
        private BigDecimal seatFare;
        private Date createdAt;
        private String description;

        public long getTrainId() { return trainId; }
        public void setTrainId(long trainId) { this.trainId = trainId; }
        public String getTrainNumber() { return trainNumber; }
        public void setTrainNumber(String trainNumber) { this.trainNumber = trainNumber; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        public int getTotalSeats() { return totalSeats; }
        public void setTotalSeats(int totalSeats) { this.totalSeats = totalSeats; }
        public BigDecimal getSeatFare() { return seatFare; }
        public void setSeatFare(BigDecimal seatFare) { this.seatFare = seatFare; }
        public Date getCreatedAt() { return createdAt; }
        public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
    }

    private static String safeTrim(String s) {
        return s == null ? null : s.trim();
    }

    private static String safeCsv(String s) {
        if (s == null) return "";
        String out = s.replace("\"", "\"\""); // escape double quotes
        if (out.contains(",") || out.contains("\"") || out.contains("\n") || out.contains("\r")) {
            out = "\"" + out + "\"";
        }
        // also remove newlines for cleanliness
        return out.replace("\r", " ").replace("\n", " ");
    }
}
