package com.railwaybooking.dao;

import com.railwaybooking.model.Schedule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * ScheduleDAO - Data Access Object for the `schedules` table.
 *
 * Provides basic CRUD plus seat availability update helpers used by booking flows.
 *
 * NOTES:
 *  - Methods throw SQLException; callers (services/servlets) should handle/log them.
 *  - For operations that must be atomic with booking (decrementing seats and inserting booking),
 *    use a DB transaction in the service/servlet and call decrementAvailableSeats(...) within that transaction.
 */
public class ScheduleDAO {
    private static final Logger logger = LoggerFactory.getLogger(ScheduleDAO.class);

    private final DataSource dataSource;

    private static final String SQL_FIND_BY_ID =
            "SELECT schedule_id, train_id, travel_date, departure_datetime, arrival_datetime, available_seats, seat_fare, status, created_at, updated_at " +
            "FROM schedules WHERE schedule_id = ? LIMIT 1";

    private static final String SQL_LIST_BY_TRAIN_ID =
            "SELECT schedule_id, train_id, travel_date, departure_datetime, arrival_datetime, available_seats, seat_fare, status, created_at, updated_at " +
            "FROM schedules WHERE train_id = ? ORDER BY travel_date DESC";

    private static final String SQL_LIST_UPCOMING_BY_TRAIN =
            "SELECT schedule_id, train_id, travel_date, departure_datetime, arrival_datetime, available_seats, seat_fare, status, created_at, updated_at " +
            "FROM schedules WHERE train_id = ? AND travel_date >= ? ORDER BY travel_date";

    private static final String SQL_LIST_BY_DATE_RANGE =
            "SELECT schedule_id, train_id, travel_date, departure_datetime, arrival_datetime, available_seats, seat_fare, status, created_at, updated_at " +
            "FROM schedules WHERE travel_date BETWEEN ? AND ? ORDER BY travel_date, train_id";

    private static final String SQL_INSERT =
            "INSERT INTO schedules (train_id, travel_date, departure_datetime, arrival_datetime, available_seats, seat_fare, status) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?)";

    private static final String SQL_UPDATE =
            "UPDATE schedules SET train_id = ?, travel_date = ?, departure_datetime = ?, arrival_datetime = ?, available_seats = ?, seat_fare = ?, status = ?, updated_at = NOW() " +
            "WHERE schedule_id = ?";

    private static final String SQL_DELETE =
            "DELETE FROM schedules WHERE schedule_id = ?";

    // For booking flows: select for update should be used by callers (see SQL_SELECT_FOR_UPDATE below)
    private static final String SQL_SELECT_FOR_UPDATE =
            "SELECT schedule_id, train_id, travel_date, available_seats, seat_fare FROM schedules WHERE schedule_id = ? FOR UPDATE";

    private static final String SQL_DECREMENT_SEATS =
            "UPDATE schedules SET available_seats = available_seats - ? WHERE schedule_id = ? AND available_seats >= ?";

    private static final String SQL_INCREMENT_SEATS =
            "UPDATE schedules SET available_seats = available_seats + ? WHERE schedule_id = ?";

    public ScheduleDAO(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Find schedule by id.
     *
     * @param scheduleId schedule id
     * @return Optional<Schedule>
     * @throws SQLException on DB errors
     */
    public Optional<Schedule> findById(long scheduleId) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_ID)) {
            ps.setLong(1, scheduleId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        }
    }

    /**
     * List schedules for a train (all dates).
     *
     * @param trainId train id
     * @return list (may be empty)
     * @throws SQLException on DB errors
     */
    public List<Schedule> listByTrainId(int trainId) throws SQLException {
        List<Schedule> list = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_LIST_BY_TRAIN_ID)) {
            ps.setInt(1, trainId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    /**
     * List upcoming schedules for a train from the given date (inclusive).
     *
     * @param trainId   train id
     * @param fromDate  starting date (inclusive)
     * @return list (may be empty)
     * @throws SQLException on DB errors
     */
    public List<Schedule> listUpcomingByTrain(int trainId, LocalDate fromDate) throws SQLException {
        List<Schedule> list = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_LIST_UPCOMING_BY_TRAIN)) {
            ps.setInt(1, trainId);
            ps.setDate(2, Date.valueOf(fromDate));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    /**
     * List schedules within a date range (inclusive).
     *
     * @param from inclusive
     * @param to   inclusive
     * @return list
     * @throws SQLException on DB errors
     */
    public List<Schedule> listByDateRange(LocalDate from, LocalDate to) throws SQLException {
        List<Schedule> list = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_LIST_BY_DATE_RANGE)) {
            ps.setDate(1, Date.valueOf(from));
            ps.setDate(2, Date.valueOf(to));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    /**
     * Create a new schedule.
     *
     * @param schedule schedule (scheduleId ignored)
     * @return generated schedule_id
     * @throws SQLException on DB errors
     */
    public long create(Schedule schedule) throws SQLException {
        if (schedule == null) throw new IllegalArgumentException("schedule is null");
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, schedule.getTrainId());
            ps.setDate(2, schedule.getTravelDate() != null ? Date.valueOf(schedule.getTravelDate()) : null);
            if (schedule.getDepartureDatetime() != null) ps.setTimestamp(3, schedule.getDepartureDatetime());
            else ps.setNull(3, Types.TIMESTAMP);
            if (schedule.getArrivalDatetime() != null) ps.setTimestamp(4, schedule.getArrivalDatetime());
            else ps.setNull(4, Types.TIMESTAMP);
            ps.setInt(5, schedule.getAvailableSeats());
            ps.setBigDecimal(6, schedule.getSeatFare() != null ? schedule.getSeatFare() : BigDecimal.ZERO);
            ps.setString(7, schedule.getStatus() != null ? schedule.getStatus() : "SCHEDULED");

            int affected = ps.executeUpdate();
            if (affected == 0) {
                throw new SQLException("Creating schedule failed, no rows affected.");
            }
            try (ResultSet gk = ps.getGeneratedKeys()) {
                if (gk.next()) {
                    long id = gk.getLong(1);
                    schedule.setScheduleId(id);
                    return id;
                } else {
                    throw new SQLException("Creating schedule failed, no ID obtained.");
                }
            }
        }
    }

    /**
     * Update an existing schedule.
     *
     * @param schedule schedule with id set
     * @return true if updated
     * @throws SQLException on DB errors
     */
    public boolean update(Schedule schedule) throws SQLException {
        if (schedule == null) throw new IllegalArgumentException("schedule is null");
        if (schedule.getScheduleId() == 0) throw new IllegalArgumentException("scheduleId is required for update");

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_UPDATE)) {

            ps.setInt(1, schedule.getTrainId());
            ps.setDate(2, schedule.getTravelDate() != null ? Date.valueOf(schedule.getTravelDate()) : null);
            if (schedule.getDepartureDatetime() != null) ps.setTimestamp(3, schedule.getDepartureDatetime());
            else ps.setNull(3, Types.TIMESTAMP);
            if (schedule.getArrivalDatetime() != null) ps.setTimestamp(4, schedule.getArrivalDatetime());
            else ps.setNull(4, Types.TIMESTAMP);
            ps.setInt(5, schedule.getAvailableSeats());
            ps.setBigDecimal(6, schedule.getSeatFare() != null ? schedule.getSeatFare() : BigDecimal.ZERO);
            ps.setString(7, schedule.getStatus() != null ? schedule.getStatus() : "SCHEDULED");
            ps.setLong(8, schedule.getScheduleId());

            int updated = ps.executeUpdate();
            return updated > 0;
        }
    }

    /**
     * Delete a schedule.
     *
     * @param scheduleId id to delete
     * @return true if deleted
     * @throws SQLException on DB errors
     */
    public boolean delete(long scheduleId) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_DELETE)) {
            ps.setLong(1, scheduleId);
            int deleted = ps.executeUpdate();
            return deleted > 0;
        }
    }

    /**
     * Select schedule row FOR UPDATE. Caller MUST run inside a transaction (conn.setAutoCommit(false)).
     * This method returns a small object (scheduleId, trainId, availableSeats, seatFare) mapped to Schedule fields.
     *
     * @param conn       Connection (transactional) - NOT closed by this method
     * @param scheduleId schedule id
     * @return Optional<Schedule> (note: departure/arrival not included here)
     * @throws SQLException on DB errors
     */
    public Optional<Schedule> selectForUpdate(Connection conn, long scheduleId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(SQL_SELECT_FOR_UPDATE)) {
            ps.setLong(1, scheduleId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Schedule s = new Schedule();
                    s.setScheduleId(rs.getLong("schedule_id"));
                    s.setTrainId(rs.getInt("train_id"));
                    Date travelDate = rs.getDate("travel_date");
                    if (travelDate != null) s.setTravelDate(travelDate.toLocalDate());
                    s.setAvailableSeats(rs.getInt("available_seats"));
                    s.setSeatFare(rs.getBigDecimal("seat_fare"));
                    return Optional.of(s);
                }
                return Optional.empty();
            }
        }
    }

    /**
     * Decrement available seats (used in booking flows). Caller should be in a transaction and
     * may call selectForUpdate(...) first to ensure atomicity.
     *
     * Returns true if seats were decremented (enough seats existed), false otherwise.
     *
     * @param conn       Connection (transactional)
     * @param scheduleId schedule id
     * @param seats      seats to decrement
     * @return true if successful
     * @throws SQLException on DB errors
     */
    public boolean decrementAvailableSeats(Connection conn, long scheduleId, int seats) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(SQL_DECREMENT_SEATS)) {
            ps.setInt(1, seats);
            ps.setLong(2, scheduleId);
            ps.setInt(3, seats);
            int updated = ps.executeUpdate();
            return updated > 0;
        }
    }

    /**
     * Increment available seats (used in cancellation/refund flows).
     *
     * @param conn       Connection (may be transactional)
     * @param scheduleId schedule id
     * @param seats      seats to add
     * @return true if updated
     * @throws SQLException on DB errors
     */
    public boolean incrementAvailableSeats(Connection conn, long scheduleId, int seats) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(SQL_INCREMENT_SEATS)) {
            ps.setInt(1, seats);
            ps.setLong(2, scheduleId);
            int updated = ps.executeUpdate();
            return updated > 0;
        }
    }

    // -------------------------
    // Internal helpers
    // -------------------------
    private Schedule mapRow(ResultSet rs) throws SQLException {
        Schedule s = new Schedule();
        s.setScheduleId(rs.getLong("schedule_id"));
        s.setTrainId(rs.getInt("train_id"));
        Date travelDate = rs.getDate("travel_date");
        if (travelDate != null) s.setTravelDate(travelDate.toLocalDate());
        s.setDepartureDatetime(rs.getTimestamp("departure_datetime"));
        s.setArrivalDatetime(rs.getTimestamp("arrival_datetime"));
        s.setAvailableSeats(rs.getInt("available_seats"));
        s.setSeatFare(rs.getBigDecimal("seat_fare"));
        s.setStatus(rs.getString("status"));
        s.setCreatedAt(rs.getTimestamp("created_at"));
        s.setUpdatedAt(rs.getTimestamp("updated_at"));
        return s;
    }
}
