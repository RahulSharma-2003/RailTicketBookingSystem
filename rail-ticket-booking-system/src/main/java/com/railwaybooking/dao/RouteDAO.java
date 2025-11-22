package com.railwaybooking.dao;

import com.railwaybooking.model.Route;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.sql.*;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * RouteDAO - Data Access Object for the `routes` table.
 *
 * Methods throw SQLException; callers (servlets/services) should handle/log them.
 *
 * Table columns expected:
 *   route_id, train_id, station_code, station_name, station_order,
 *   arrival_time, departure_time, distance_km, created_at
 */
public class RouteDAO {
    private static final Logger logger = LoggerFactory.getLogger(RouteDAO.class);

    private final DataSource dataSource;

    private static final String SQL_FIND_BY_ID =
            "SELECT route_id, train_id, station_code, station_name, station_order, arrival_time, departure_time, distance_km, created_at " +
            "FROM routes WHERE route_id = ? LIMIT 1";

    private static final String SQL_FIND_BY_TRAIN_ID =
            "SELECT route_id, train_id, station_code, station_name, station_order, arrival_time, departure_time, distance_km, created_at " +
            "FROM routes WHERE train_id = ? ORDER BY station_order";

    private static final String SQL_FIND_BY_TRAIN_AND_ORDER =
            "SELECT route_id, train_id, station_code, station_name, station_order, arrival_time, departure_time, distance_km, created_at " +
            "FROM routes WHERE train_id = ? AND station_order = ? LIMIT 1";

    private static final String SQL_INSERT =
            "INSERT INTO routes (train_id, station_code, station_name, station_order, arrival_time, departure_time, distance_km) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?)";

    private static final String SQL_UPDATE =
            "UPDATE routes SET station_code = ?, station_name = ?, station_order = ?, arrival_time = ?, departure_time = ?, distance_km = ? " +
            "WHERE route_id = ?";

    private static final String SQL_DELETE =
            "DELETE FROM routes WHERE route_id = ?";

    private static final String SQL_DELETE_BY_TRAIN_ID =
            "DELETE FROM routes WHERE train_id = ?";

    public RouteDAO(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Find a route row by its id.
     *
     * @param routeId route id
     * @return Optional<Route>
     * @throws SQLException on DB errors
     */
    public Optional<Route> findById(int routeId) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_ID)) {
            ps.setInt(1, routeId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return Optional.of(mapRow(rs));
                return Optional.empty();
            }
        }
    }

    /**
     * List all route entries for a given train ordered by station_order.
     *
     * @param trainId train id
     * @return list (may be empty)
     * @throws SQLException on DB errors
     */
    public List<Route> listByTrainId(int trainId) throws SQLException {
        List<Route> list = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_TRAIN_ID)) {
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
     * Find a route for a train by station_order.
     *
     * @param trainId train id
     * @param stationOrder station order (1..N)
     * @return Optional<Route>
     * @throws SQLException on DB errors
     */
    public Optional<Route> findByTrainAndOrder(int trainId, int stationOrder) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_BY_TRAIN_AND_ORDER)) {
            ps.setInt(1, trainId);
            ps.setInt(2, stationOrder);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return Optional.of(mapRow(rs));
                return Optional.empty();
            }
        }
    }

    /**
     * Create a new route entry.
     *
     * @param route Route object (routeId ignored)
     * @return generated route_id
     * @throws SQLException on DB errors
     */
    public int create(Route route) throws SQLException {
        if (route == null) throw new IllegalArgumentException("route is null");
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, route.getTrainId());
            ps.setString(2, route.getStationCode());
            ps.setString(3, route.getStationName());
            ps.setInt(4, route.getStationOrder());

            // arrival_time & departure_time are LocalTime in model; map to java.sql.Time (nullable)
            if (route.getArrivalTime() != null) {
                ps.setTime(5, Time.valueOf(route.getArrivalTime()));
            } else {
                ps.setNull(5, Types.TIME);
            }
            if (route.getDepartureTime() != null) {
                ps.setTime(6, Time.valueOf(route.getDepartureTime()));
            } else {
                ps.setNull(6, Types.TIME);
            }

            if (route.getDistanceKm() != null) {
                ps.setInt(7, route.getDistanceKm());
            } else {
                ps.setNull(7, Types.INTEGER);
            }

            int affected = ps.executeUpdate();
            if (affected == 0) {
                throw new SQLException("Creating route failed, no rows affected.");
            }
            try (ResultSet gk = ps.getGeneratedKeys()) {
                if (gk.next()) {
                    int id = gk.getInt(1);
                    route.setRouteId(id);
                    return id;
                } else {
                    throw new SQLException("Creating route failed, no ID obtained.");
                }
            }
        }
    }

    /**
     * Batch insert multiple routes (useful for seed data). Uses a single connection and batch.
     *
     * @param routes list of routes to insert (routeId will be ignored)
     * @return number of rows inserted
     * @throws SQLException on DB errors
     */
    public int createBatch(List<Route> routes) throws SQLException {
        if (routes == null || routes.isEmpty()) return 0;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_INSERT)) {
            int count = 0;
            for (Route route : routes) {
                ps.setInt(1, route.getTrainId());
                ps.setString(2, route.getStationCode());
                ps.setString(3, route.getStationName());
                ps.setInt(4, route.getStationOrder());
                if (route.getArrivalTime() != null) ps.setTime(5, Time.valueOf(route.getArrivalTime()));
                else ps.setNull(5, Types.TIME);
                if (route.getDepartureTime() != null) ps.setTime(6, Time.valueOf(route.getDepartureTime()));
                else ps.setNull(6, Types.TIME);
                if (route.getDistanceKm() != null) ps.setInt(7, route.getDistanceKm());
                else ps.setNull(7, Types.INTEGER);
                ps.addBatch();
            }
            int[] results = ps.executeBatch();
            for (int r : results) if (r > 0) count += r;
            return count;
        }
    }

    /**
     * Update an existing route.
     *
     * @param route Route with routeId set
     * @return true if updated
     * @throws SQLException on DB errors
     */
    public boolean update(Route route) throws SQLException {
        if (route == null) throw new IllegalArgumentException("route is null");
        if (route.getRouteId() == 0) throw new IllegalArgumentException("routeId is required for update");

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_UPDATE)) {

            ps.setString(1, route.getStationCode());
            ps.setString(2, route.getStationName());
            ps.setInt(3, route.getStationOrder());
            if (route.getArrivalTime() != null) ps.setTime(4, Time.valueOf(route.getArrivalTime()));
            else ps.setNull(4, Types.TIME);
            if (route.getDepartureTime() != null) ps.setTime(5, Time.valueOf(route.getDepartureTime()));
            else ps.setNull(5, Types.TIME);
            if (route.getDistanceKm() != null) ps.setInt(6, route.getDistanceKm());
            else ps.setNull(6, Types.INTEGER);
            ps.setInt(7, route.getRouteId());

            int updated = ps.executeUpdate();
            return updated > 0;
        }
    }

    /**
     * Delete a route by id.
     *
     * @param routeId id to delete
     * @return true if deleted
     * @throws SQLException on DB errors
     */
    public boolean delete(int routeId) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_DELETE)) {
            ps.setInt(1, routeId);
            int deleted = ps.executeUpdate();
            return deleted > 0;
        }
    }

    /**
     * Delete all routes for a given train (useful when deleting a train).
     *
     * @param trainId train id
     * @return number of rows deleted
     * @throws SQLException on DB errors
     */
    public int deleteByTrainId(int trainId) throws SQLException {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_DELETE_BY_TRAIN_ID)) {
            ps.setInt(1, trainId);
            return ps.executeUpdate();
        }
    }

    // -------------------------
    // Internal helpers
    // -------------------------
    private Route mapRow(ResultSet rs) throws SQLException {
        Route r = new Route();
        r.setRouteId(rs.getInt("route_id"));
        r.setTrainId(rs.getInt("train_id"));
        r.setStationCode(rs.getString("station_code"));
        r.setStationName(rs.getString("station_name"));
        r.setStationOrder(rs.getInt("station_order"));

        Time arrival = rs.getTime("arrival_time");
        Time departure = rs.getTime("departure_time");
        r.setArrivalTime(arrival != null ? arrival.toLocalTime() : null);
        r.setDepartureTime(departure != null ? departure.toLocalTime() : null);

        int dist = rs.getInt("distance_km");
        if (rs.wasNull()) r.setDistanceKm(null);
        else r.setDistanceKm(dist);

        r.setCreatedAt(rs.getTimestamp("created_at"));
        return r;
    }
}
