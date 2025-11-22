package com.railwaybooking.service;

import com.railwaybooking.dao.TrainDAO;
import com.railwaybooking.model.Train;
import com.railwaybooking.util.DBConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * TrainService - business logic around Train entities.
 *
 * Responsibilities:
 *  - validate train payloads
 *  - enforce unique train number on create/update
 *  - delegate persistence to TrainDAO
 *
 * Usage:
 *   TrainService svc = new TrainService(); // uses DBConnection.getDataSource()
 *   // or
 *   TrainService svc = new TrainService(new TrainDAO(myDataSource));
 */
public class TrainService {
    private static final Logger logger = LoggerFactory.getLogger(TrainService.class);

    private final TrainDAO trainDAO;

    /**
     * Default constructor - uses DBConnection.getDataSource()
     */
    public TrainService() {
        DataSource ds = DBConnection.getDataSource();
        this.trainDAO = new TrainDAO(ds);
    }

    /**
     * Constructor for dependency injection / testing.
     */
    public TrainService(TrainDAO trainDAO) {
        this.trainDAO = Objects.requireNonNull(trainDAO, "trainDAO is required");
    }

    /**
     * Create a new train after validation.
     *
     * @param train train (trainId ignored)
     * @return generated trainId
     * @throws SQLException on DB errors
     * @throws IllegalArgumentException on validation errors or duplicate train number
     */
    public int createTrain(Train train) throws SQLException {
        validateForCreate(train);

        // ensure unique train number
        String tn = train.getTrainNumber() == null ? null : train.getTrainNumber().trim();
        if (tn != null && !tn.isEmpty()) {
            Optional<Train> existing = trainDAO.findByNumber(tn);
            if (existing.isPresent()) {
                throw new IllegalArgumentException("Train number already exists: " + tn);
            }
        }

        int id = trainDAO.create(train);
        logger.info("Created train id={} number={} name={}", id, train.getTrainNumber(), train.getName());
        return id;
    }

    /**
     * Update an existing train after validation.
     *
     * @param train train with trainId set
     * @return true if updated
     * @throws SQLException on DB errors
     * @throws IllegalArgumentException on validation errors or train number collision
     */
    public boolean updateTrain(Train train) throws SQLException {
        if (train == null) throw new IllegalArgumentException("train is required");
        if (train.getTrainId() == 0) throw new IllegalArgumentException("trainId is required for update");
        validateForUpdate(train);

        // If train number changed, ensure uniqueness
        String tn = train.getTrainNumber() == null ? null : train.getTrainNumber().trim();
        if (tn != null && !tn.isEmpty()) {
            Optional<Train> maybe = trainDAO.findByNumber(tn);
            if (maybe.isPresent() && maybe.get().getTrainId() != train.getTrainId()) {
                throw new IllegalArgumentException("Another train already uses number: " + tn);
            }
        }

        boolean updated = trainDAO.update(train);
        if (updated) logger.info("Updated train id={} number={} name={}", train.getTrainId(), train.getTrainNumber(), train.getName());
        return updated;
    }

    /**
     * Delete a train by id.
     *
     * CAUTION: this may cascade-delete related data depending on schema.
     *
     * @param trainId id
     * @return true if deleted
     * @throws SQLException on DB errors
     */
    public boolean deleteTrain(int trainId) throws SQLException {
        if (trainId <= 0) throw new IllegalArgumentException("invalid trainId");
        boolean deleted = trainDAO.delete(trainId);
        if (deleted) logger.info("Deleted train id={}", trainId);
        return deleted;
    }

    /**
     * Find train by id.
     *
     * @param trainId id
     * @return Optional<Train>
     * @throws SQLException on DB errors
     */
    public Optional<Train> findById(int trainId) throws SQLException {
        if (trainId <= 0) return Optional.empty();
        return trainDAO.findById(trainId);
    }

    /**
     * Find train by train number.
     *
     * @param trainNumber train number
     * @return Optional<Train>
     * @throws SQLException on DB errors
     */
    public Optional<Train> findByNumber(String trainNumber) throws SQLException {
        if (trainNumber == null || trainNumber.trim().isEmpty()) return Optional.empty();
        return trainDAO.findByNumber(trainNumber.trim());
    }

    /**
     * List all trains.
     *
     * @return list (may be empty)
     * @throws SQLException on DB errors
     */
    public List<Train> listAll() throws SQLException {
        return trainDAO.listAll();
    }

    // ---- Validation helpers ----

    private void validateForCreate(Train train) {
        if (train == null) throw new IllegalArgumentException("train is required");
        String tn = train.getTrainNumber() == null ? null : train.getTrainNumber().trim();
        if (tn == null || tn.isEmpty()) throw new IllegalArgumentException("trainNumber is required");
        String name = train.getName() == null ? null : train.getName().trim();
        if (name == null || name.isEmpty()) throw new IllegalArgumentException("name is required");
        if (train.getTotalSeats() < 0) throw new IllegalArgumentException("totalSeats cannot be negative");
        if (train.getSeatFare() == null) train.setSeatFare(java.math.BigDecimal.ZERO);
        if (train.getSeatFare().compareTo(java.math.BigDecimal.ZERO) < 0) throw new IllegalArgumentException("seatFare cannot be negative");
    }

    private void validateForUpdate(Train train) {
        // similar rules as create, but allow fields to be present
        String tn = train.getTrainNumber() == null ? null : train.getTrainNumber().trim();
        if (tn == null || tn.isEmpty()) throw new IllegalArgumentException("trainNumber is required");
        String name = train.getName() == null ? null : train.getName().trim();
        if (name == null || name.isEmpty()) throw new IllegalArgumentException("name is required");
        if (train.getTotalSeats() < 0) throw new IllegalArgumentException("totalSeats cannot be negative");
        if (train.getSeatFare() == null) train.setSeatFare(java.math.BigDecimal.ZERO);
        if (train.getSeatFare().compareTo(java.math.BigDecimal.ZERO) < 0) throw new IllegalArgumentException("seatFare cannot be negative");
    }
}
