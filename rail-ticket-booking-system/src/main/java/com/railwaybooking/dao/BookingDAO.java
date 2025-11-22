package com.railwaybooking.dao;

import com.railwaybooking.model.Booking;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * BookingDAO - Data Access Object for the `bookings` table.
 *
 * Methods throw SQLException; callers (servlets/services) should handle/log them.
 *
 * Expected table columns:
 * booking_id, pnr, user_id, train_id, schedule_id, source_station_code, dest_station_code,
 * seats_booked, fare_per_seat, fare_total, status, booked_at, cancelled_at, remarks
 */
public class BookingDAO {
    private static final Logger logger = LoggerFactory.getLogger(BookingDAO.class);

    private final DataSource dataSource;

    private static final String SQL_FIND_BY_ID =
            "SELECT booking_id, pnr, user_id, train_id, schedule_id, source_station_code, dest_station_code, " +
            "       seats_booked, fare_per_seat, fare_total, status, booked_at, cancelled_at, remarks " +
            "FROM bookings WHERE booking_id = ? LIMIT 1";

    private static final String SQL_FIND_BY_PNR =
            "SELECT booking_id, pnr, user_id, train_id, schedule_id, source_station_code, dest_station_code, " +
            "       seats_booked, fare_per_seat, fare_total, status, booked_at, cancelled_at, remarks " +
            "FROM bookings WHERE pnr = ? LIMIT 1";

    private static final String SQL_LIST_BY_USER =
            "SELECT booking_id, pnr, user_id, train_id, schedule_id, source_station_code, dest_station_code, " +
            "       seats_booked, fare_per_seat, fare_total, status, booked_at, cancelled_at, remarks " +
            "FROM bookings WHERE user_id = ? ORDER BY booked_at DESC";

    private static final String SQL_LIST_BY_SCHEDULE =
            "SELECT booking_id, pnr, user_id, train_id, schedule_id, source_station_code, dest_station_code, " +
            "       seats_booked, fare_per_seat, fare_total, status, booked_at, cancelled_at, remarks " +
            "FROM bookings WHERE schedule_id = ? ORDER BY booked_at DESC";

    private static final String SQL_LIST_ALL =
            "SELECT booking_id, pnr, user_id, train_id, schedule_id, source_station_code, dest_station_code, " +
            "       seats_booked, fare_per_seat, fare_total, status, booked_at, cancelled_at, remarks " +
            "FROM bookings ORDER BY booked_at DESC";

    private static final String SQL_INSERT =
            "INSERT INTO bookings (pnr, user_id, train_id, schedule_id, source_station_code, dest_station_code, " +
            "                      seats_booked, fare_per_seat, fare_total, status, remarks) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String SQL_UPDATE_STATUS =
            "UPDATE bookings SET status = ?, remarks = ?, updated_at = NOW() WHERE booking_id = ?";

    private static final String SQL_UPDATE_STATUS_ONLY =
            "UPDATE bookings SET status = ?, updated_at = NOW() WHERE booking_id = ?";

    private static final String SQL_CANCEL_BOOKING =
            "UPDATE bookings SET status = 'CANCELLED', cancelled_at = NOW(), remarks = ? WHERE booking_id = ?";

    public BookingDAO(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Find booking by booking_id.
     */
    public Optional<Booking> findById(long bookingId) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_ID)) {
            ps.setLong(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return Optional.of(mapRow(rs));
                return Optional.empty();
            }
        }
    }

    /**
     * Find booking by PNR.
     */
    public Optional<Booking> findByPnr(String pnr) throws SQLException {
        if (pnr == null) return Optional.empty();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_PNR)) {
            ps.setString(1, pnr.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return Optional.of(mapRow(rs));
                return Optional.empty();
            }
        }
    }

    /**
     * List bookings for a specific user.
     */
    public List<Booking> listByUserId(int userId) throws SQLException {
        List<Booking> list = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_LIST_BY_USER)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapRow(rs));
            }
        }
        return list;
    }

    /**
     * List bookings for a specific schedule.
     */
    public List<Booking> listByScheduleId(long scheduleId) throws SQLException {
        List<Booking> list = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_LIST_BY_SCHEDULE)) {
            ps.setLong(1, scheduleId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapRow(rs));
            }
        }
        return list;
    }

    /**
     * List all bookings (admin use).
     */
    public List<Booking> listAll() throws SQLException {
        List<Booking> list = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_LIST_ALL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(mapRow(rs));
        }
        return list;
    }

    /**
     * Create booking and return generated booking_id.
     *
     * NOTE: pnr may be generated by a DB trigger. If your DB generates pnr, pass NULL for pnr in Booking,
     * then read it afterward if needed via findById.
     */
    public long create(Booking booking) throws SQLException {
        try (Connection conn = dataSource.getConnection()) {
            return create(conn, booking);
        }
    }

    /**
     * Create booking using provided Connection (transactional flows).
     * Returns generated booking_id.
     *
     * Caller is responsible for commit/rollback and closing the connection.
     */
    public long create(Connection conn, Booking booking) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {
            // allow pnr to be null (DB can create it)
            if (booking.getPnr() != null) ps.setString(1, booking.getPnr());
            else ps.setNull(1, Types.VARCHAR);

            ps.setInt(2, booking.getUserId());
            ps.setInt(3, booking.getTrainId());
            ps.setLong(4, booking.getScheduleId());
            ps.setString(5, booking.getSourceStationCode());
            ps.setString(6, booking.getDestStationCode());
            ps.setInt(7, booking.getSeatsBooked());

            if (booking.getFarePerSeat() != null) ps.setBigDecimal(8, booking.getFarePerSeat());
            else ps.setBigDecimal(8, BigDecimal.ZERO);

            if (booking.getFareTotal() != null) ps.setBigDecimal(9, booking.getFareTotal());
            else ps.setBigDecimal(9, BigDecimal.ZERO);

            ps.setString(10, booking.getStatus() != null ? booking.getStatus() : "CONFIRMED");
            ps.setString(11, booking.getRemarks());

            int affected = ps.executeUpdate();
            if (affected == 0) {
                throw new SQLException("Creating booking failed, no rows affected.");
            }

            try (ResultSet gk = ps.getGeneratedKeys()) {
                if (gk.next()) {
                    long id = gk.getLong(1);
                    booking.setBookingId(id);
                    return id;
                } else {
                    throw new SQLException("Creating booking failed, no ID obtained.");
                }
            }
        }
    }

    /**
     * Update status and remarks of a booking (non-transactional).
     */
    public boolean updateStatus(long bookingId, String status, String remarks) throws SQLException {
        try (Connection conn = dataSource.getConnection()) {
            return updateStatus(conn, bookingId, status, remarks);
        }
    }

    /**
     * Update status and remarks using provided connection (transactional).
     */
    public boolean updateStatus(Connection conn, long bookingId, String status, String remarks) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(SQL_UPDATE_STATUS)) {
            ps.setString(1, status);
            ps.setString(2, remarks);
            ps.setLong(3, bookingId);
            int updated = ps.executeUpdate();
            return updated > 0;
        }
    }

    /**
     * Update status only (no remarks).
     */
    public boolean updateStatusOnly(Connection conn, long bookingId, String status) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(SQL_UPDATE_STATUS_ONLY)) {
            ps.setString(1, status);
            ps.setLong(2, bookingId);
            int updated = ps.executeUpdate();
            return updated > 0;
        }
    }

    /**
     * Cancel a booking inside a transaction (connection provided by caller).
     * Sets status=CANCELLED, cancelled_at=NOW(), and writes remarks.
     *
     * Caller should also update schedule.available_seats in the same transaction.
     */
    public boolean cancelBookingWithConnection(Connection conn, long bookingId, String remarks) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(SQL_CANCEL_BOOKING)) {
            ps.setString(1, remarks);
            ps.setLong(2, bookingId);
            int updated = ps.executeUpdate();
            return updated > 0;
        }
    }

    // -------------------------
    // Internal mapper
    // -------------------------
    private Booking mapRow(ResultSet rs) throws SQLException {
        Booking b = new Booking();
        b.setBookingId(rs.getLong("booking_id"));
        b.setPnr(rs.getString("pnr"));
        b.setUserId(rs.getInt("user_id"));
        b.setTrainId(rs.getInt("train_id"));
        b.setScheduleId(rs.getLong("schedule_id"));
        b.setSourceStationCode(rs.getString("source_station_code"));
        b.setDestStationCode(rs.getString("dest_station_code"));
        b.setSeatsBooked(rs.getInt("seats_booked"));

        BigDecimal fps = rs.getBigDecimal("fare_per_seat");
        if (fps != null) b.setFarePerSeat(fps);

        BigDecimal ft = rs.getBigDecimal("fare_total");
        if (ft != null) b.setFareTotal(ft);

        b.setStatus(rs.getString("status"));
        b.setBookedAt(rs.getTimestamp("booked_at"));
        b.setCancelledAt(rs.getTimestamp("cancelled_at"));
        b.setRemarks(rs.getString("remarks"));
        return b;
    }
}
