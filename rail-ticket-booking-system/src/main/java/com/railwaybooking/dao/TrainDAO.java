package com.railwaybooking.dao;

import com.railwaybooking.model.Train;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * TrainDAO - Data Access Object for the `trains` table.
 *
 * Usage:
 *   DataSource ds = DBConnection.getDataSource();
 *   TrainDAO trainDao = new TrainDAO(ds);
 *
 * Provides basic CRUD and simple lookup methods. Methods throw SQLException
 * and callers (services/servlets) should handle/log as appropriate.
 */
public class TrainDAO {
    private static final Logger logger = LoggerFactory.getLogger(TrainDAO.class);

    private final DataSource dataSource;

    private static final String SQL_FIND_BY_ID =
            "SELECT train_id, train_number, name, total_seats, seat_fare, created_at, updated_at " +
            "FROM trains WHERE train_id = ? LIMIT 1";

    private static final String SQL_FIND_BY_NUMBER =
            "SELECT train_id, train_number, name, total_seats, seat_fare, created_at, updated_at " +
            "FROM trains WHERE train_number = ? LIMIT 1";

    private static final String SQL_LIST_ALL =
            "SELECT train_id, train_number, name, total_seats, seat_fare, created_at, updated_at " +
            "FROM trains ORDER BY train_number";

    private static final String SQL_INSERT =
            "INSERT INTO trains (train_number, name, total_seats, seat_fare) VALUES (?, ?, ?, ?)";

    private static final String SQL_UPDATE =
            "UPDATE trains SET train_number = ?, name = ?, total_seats = ?, seat_fare = ?, updated_at = NOW() WHERE train_id = ?";

    private static final String SQL_DELETE =
            "DELETE FROM trains WHERE train_id = ?";

    public TrainDAO(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Find a train by its primary id.
     *
     * @param trainId train id
     * @return Optional<Train>
     * @throws SQLException on DB errors
     */
    public Optional<Train> findById(int trainId) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_ID)) {
            ps.setInt(1, trainId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                } else {
                    return Optional.empty();
                }
            }
        }
    }

    /**
     * Find a train by its train number (e.g. "12345").
     *
     * @param trainNumber train number
     * @return Optional<Train>
     * @throws SQLException on DB errors
     */
    public Optional<Train> findByNumber(String trainNumber) throws SQLException {
        if (trainNumber == null) return Optional.empty();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_NUMBER)) {
            ps.setString(1, trainNumber.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                } else {
                    return Optional.empty();
                }
            }
        }
    }

    /**
     * List all trains ordered by train_number.
     *
     * @return list of trains (may be empty)
     * @throws SQLException on DB errors
     */
    public List<Train> listAll() throws SQLException {
        List<Train> list = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_LIST_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        }
        return list;
    }

    /**
     * Create a new train record.
     *
     * @param train Train object (trainId ignored)
     * @return generated train_id
     * @throws SQLException on DB errors
     */
    public int create(Train train) throws SQLException {
        if (train == null) throw new IllegalArgumentException("train is null");
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, train.getTrainNumber());
            ps.setString(2, train.getName());
            ps.setInt(3, train.getTotalSeats());
            ps.setBigDecimal(4, train.getSeatFare() != null ? train.getSeatFare() : BigDecimal.ZERO);

            int affected = ps.executeUpdate();
            if (affected == 0) {
                throw new SQLException("Creating train failed, no rows affected.");
            }
            try (ResultSet gk = ps.getGeneratedKeys()) {
                if (gk.next()) {
                    int id = gk.getInt(1);
                    train.setTrainId(id);
                    return id;
                } else {
                    throw new SQLException("Creating train failed, no ID obtained.");
                }
            }
        }
    }

    /**
     * Update an existing train.
     *
     * @param train Train object with trainId set
     * @return true if updated
     * @throws SQLException on DB errors
     */
    public boolean update(Train train) throws SQLException {
        if (train == null) throw new IllegalArgumentException("train is null");
        if (train.getTrainId() == 0) throw new IllegalArgumentException("trainId is required for update");

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_UPDATE)) {
            ps.setString(1, train.getTrainNumber());
            ps.setString(2, train.getName());
            ps.setInt(3, train.getTotalSeats());
            ps.setBigDecimal(4, train.getSeatFare() != null ? train.getSeatFare() : BigDecimal.ZERO);
            ps.setInt(5, train.getTrainId());

            int updated = ps.executeUpdate();
            return updated > 0;
        }
    }

    /**
     * Delete a train by id.
     *
     * CAUTION: depending on your schema, this may cascade-delete routes/schedules/bookings.
     *
     * @param trainId id to delete
     * @return true if deleted
     * @throws SQLException on DB errors
     */
    public boolean delete(int trainId) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_DELETE)) {
            ps.setInt(1, trainId);
            int deleted = ps.executeUpdate();
            return deleted > 0;
        }
    }

    // -------------------------
    // Internal helpers
    // -------------------------
    private Train mapRow(ResultSet rs) throws SQLException {
        Train t = new Train();
        t.setTrainId(rs.getInt("train_id"));
        t.setTrainNumber(rs.getString("train_number"));
        t.setName(rs.getString("name"));
        t.setTotalSeats(rs.getInt("total_seats"));
        t.setSeatFare(rs.getBigDecimal("seat_fare"));
        t.setCreatedAt(rs.getTimestamp("created_at"));
        t.setUpdatedAt(rs.getTimestamp("updated_at"));
        return t;
    }
}
