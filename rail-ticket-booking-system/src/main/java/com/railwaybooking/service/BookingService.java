package com.railwaybooking.service;

import com.railwaybooking.dao.BookingDAO;
import com.railwaybooking.dao.PaymentDAO;
import com.railwaybooking.dao.ScheduleDAO;
import com.railwaybooking.dao.TrainDAO;
import com.railwaybooking.model.Booking;
import com.railwaybooking.model.Payment;
import com.railwaybooking.model.Schedule;
import com.railwaybooking.model.Train;
import com.railwaybooking.util.DBConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Optional;

/**
 * BookingService - coordinates booking and cancellation flows across DAOs.
 *
 * Responsibilities:
 *  - Atomic booking (reserve seats, create booking, create payment) within a DB transaction
 *  - Atomic cancellation (mark booking cancelled, restore seats, create refund payment)
 *  - Delegates low-level DB ops to DAOs; manages transactions
 *
 * NOTE:
 *  - This service currently simulates payment success for supported methods (CARD/UPI/WALLET).
 *    Replace simulatePaymentGateway(...) with a real gateway integration for production.
 */
public class BookingService {
    private static final Logger logger = LoggerFactory.getLogger(BookingService.class);

    private final DataSource dataSource;
    private final ScheduleDAO scheduleDAO;
    private final BookingDAO bookingDAO;
    private final PaymentDAO paymentDAO;
    private final TrainDAO trainDAO;

    public BookingService() {
        this.dataSource = DBConnection.getDataSource();
        this.scheduleDAO = new ScheduleDAO(this.dataSource);
        this.bookingDAO = new BookingDAO(this.dataSource);
        this.paymentDAO = new PaymentDAO(this.dataSource);
        this.trainDAO = new TrainDAO(this.dataSource);
    }

    /**
     * Constructor for injecting DAOs (useful for tests).
     */
    public BookingService(DataSource ds, ScheduleDAO scheduleDAO, BookingDAO bookingDAO, PaymentDAO paymentDAO, TrainDAO trainDAO) {
        this.dataSource = ds;
        this.scheduleDAO = scheduleDAO;
        this.bookingDAO = bookingDAO;
        this.paymentDAO = paymentDAO;
        this.trainDAO = trainDAO;
    }

    /**
     * Book tickets atomically:
     *  - reserve seats (select for update)
     *  - create booking
     *  - create payment (simulate)
     *  - commit transaction
     *
     * On success returns the created Booking (with bookingId populated). If the DB generates PNR,
     * call bookingDAO.findById(...) after commit to get full booking (including PNR).
     *
     * @param userId       id of the user making the booking
     * @param scheduleId   schedule id to book
     * @param source       source station code
     * @param destination  destination station code
     * @param seats        number of seats to book (must be > 0)
     * @param paymentMethod payment method string (e.g., CARD, UPI)
     * @return created Booking (populated)
     * @throws SQLException on DB errors (transaction will be rolled back)
     * @throws IllegalArgumentException on validation / business rule failures
     */
    public Booking bookTickets(int userId, long scheduleId, String source, String destination, int seats, String paymentMethod)
            throws SQLException {

        if (userId <= 0) throw new IllegalArgumentException("invalid userId");
        if (scheduleId <= 0) throw new IllegalArgumentException("invalid scheduleId");
        if (source == null || source.isBlank()) throw new IllegalArgumentException("source is required");
        if (destination == null || destination.isBlank()) throw new IllegalArgumentException("destination is required");
        if (source.equalsIgnoreCase(destination)) throw new IllegalArgumentException("source and destination cannot be same");
        if (seats <= 0) throw new IllegalArgumentException("seats must be > 0");
        if (paymentMethod == null || paymentMethod.isBlank()) paymentMethod = "CARD";

        Connection conn = null;
        try {
            conn = dataSource.getConnection();
            conn.setAutoCommit(false);

            // 1) select schedule FOR UPDATE
            Optional<Schedule> maybeSched = scheduleDAO.selectForUpdate(conn, scheduleId);
            if (maybeSched.isEmpty()) {
                throw new IllegalArgumentException("schedule not found: " + scheduleId);
            }
            Schedule sched = maybeSched.get();

            if (sched.getAvailableSeats() < seats) {
                throw new IllegalArgumentException("not enough seats available. available=" + sched.getAvailableSeats());
            }

            // Determine fare per seat: schedule override else train default
            BigDecimal farePerSeat = sched.getSeatFare();
            if (farePerSeat == null) {
                // fallback to train default
                Optional<Train> maybeTrain = trainDAO.findById(sched.getTrainId());
                farePerSeat = maybeTrain.flatMap(t -> Optional.ofNullable(t.getSeatFare())).orElse(BigDecimal.ZERO);
            }

            BigDecimal fareTotal = farePerSeat.multiply(BigDecimal.valueOf(seats));

            // 2) decrement available seats (atomic)
            boolean decOk = scheduleDAO.decrementAvailableSeats(conn, scheduleId, seats);
            if (!decOk) {
                // Another concurrent transaction may have consumed seats
                throw new IllegalStateException("failed to reserve seats (concurrency). Try again.");
            }

            // 3) create booking (we allow DB to generate pnr via trigger; set status PENDING initially)
            Booking booking = new Booking();
            booking.setPnr(null); // let DB trigger set PNR if configured
            booking.setUserId(userId);
            booking.setTrainId(sched.getTrainId());
            booking.setScheduleId(scheduleId);
            booking.setSourceStationCode(source.toUpperCase());
            booking.setDestStationCode(destination.toUpperCase());
            booking.setSeatsBooked(seats);
            booking.setFarePerSeat(farePerSeat);
            booking.setFareTotal(fareTotal);
            // mark as PENDING until payment completes; depending on app you may mark CONFIRMED immediately
            booking.setStatus("PENDING");
            booking.setRemarks("Created by BookingService");

            long bookingId = bookingDAO.create(conn, booking);
            booking.setBookingId(bookingId);

            // 4) create payment record (PENDING) and simulate gateway
            Payment payment = new Payment();
            payment.setBookingId(bookingId);
            payment.setAmount(fareTotal);
            payment.setPaymentMethod(paymentMethod.toUpperCase());
            payment.setProviderReference("INIT-" + System.currentTimeMillis());
            payment.setStatus("PENDING");
            payment.setPaidAt(null);

            long paymentId = paymentDAO.create(conn, payment);
            payment.setPaymentId(paymentId);

            // 5) simulate payment gateway synchronously (for demo). Replace with real gateway integration.
            boolean paymentSuccess = simulatePaymentGateway(fareTotal, paymentMethod);

            if (paymentSuccess) {
                // mark payment SUCCESS
                Timestamp now = new Timestamp(System.currentTimeMillis());
                paymentDAO.updateStatus(conn, paymentId, "SUCCESS", "GW-" + System.currentTimeMillis(), now);

                // mark booking as CONFIRMED
                bookingDAO.updateStatus(conn, bookingId, "CONFIRMED", "Payment successful");

                // commit transaction
                conn.commit();

                // reload booking to include generated PNR etc.
                Optional<Booking> confirmed = bookingDAO.findById(bookingId);
                if (confirmed.isPresent()) {
                    logger.info("Booking CONFIRMED bookingId={} userId={} scheduleId={} seats={}", bookingId, userId, scheduleId, seats);
                    return confirmed.get();
                } else {
                    // unlikely but return the local booking object
                    logger.warn("Booking created but cannot reload bookingId={}", bookingId);
                    return booking;
                }
            } else {
                // mark payment FAILED, roll back booking reservation
                paymentDAO.updateStatus(conn, paymentId, "FAILED", "GW-FAIL-" + System.currentTimeMillis(), new Timestamp(System.currentTimeMillis()));
                // increment seats back (undo)
                scheduleDAO.incrementAvailableSeats(conn, scheduleId, seats);
                // mark booking as FAILED
                bookingDAO.updateStatus(conn, bookingId, "FAILED", "Payment failed");
                conn.commit(); // commit the failed state so DB records are consistent
                throw new IllegalStateException("payment failed for booking");
            }
        } catch (SQLException | RuntimeException ex) {
            // rollback if possible
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException rollEx) {
                    logger.error("Rollback failed after error", rollEx);
                }
            }
            logger.error("Error while booking tickets", ex);
            throw ex;
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (SQLException closeEx) {
                    logger.warn("Failed to close DB connection", closeEx);
                }
            }
        }
    }

    /**
     * Cancel an existing confirmed booking. Performs the following atomically:
     *  - verify ownership or admin responsibility (caller should ensure authorization)
     *  - ensure booking exists and is cancellable (CONFIRMED)
     *  - increment schedule.available_seats
     *  - mark booking CANCELLED (cancelled_at set in DAO)
     *  - create a refund payment record (REFUNDED)
     *
     * @param bookingId booking id to cancel
     * @param initiatedByUserId user performing cancellation (used in remarks)
     * @param initiatedByAdmin whether caller is admin (if true, ownership check is skipped)
     * @return true if cancellation succeeded
     * @throws SQLException on DB errors
     * @throws IllegalArgumentException on business rule failures
     */
    public boolean cancelBooking(long bookingId, int initiatedByUserId, boolean initiatedByAdmin) throws SQLException {
        if (bookingId <= 0) throw new IllegalArgumentException("invalid bookingId");

        Connection conn = null;
        try {
            conn = dataSource.getConnection();
            conn.setAutoCommit(false);

            // load booking (for update not strictly necessary, but we should ensure we have latest data)
            Optional<Booking> maybeBooking = bookingDAO.findById(bookingId);
            if (maybeBooking.isEmpty()) {
                throw new IllegalArgumentException("booking not found: " + bookingId);
            }
            Booking b = maybeBooking.get();

            // Authorization: caller must be owner or admin (service doesn't perform role checks itself)
            if (!initiatedByAdmin && b.getUserId() != initiatedByUserId) {
                throw new IllegalArgumentException("not authorized to cancel this booking");
            }

            if (!"CONFIRMED".equalsIgnoreCase(b.getStatus())) {
                throw new IllegalArgumentException("booking is not cancellable (status=" + b.getStatus() + ")");
            }

            // 1) increment available seats
            boolean incOk = scheduleDAO.incrementAvailableSeats(conn, b.getScheduleId(), b.getSeatsBooked());
            if (!incOk) {
                // Cannot increment? treat as error
                throw new IllegalStateException("failed to update schedule availability while cancelling");
            }

            // 2) mark booking cancelled (with remark)
            String remark = "Cancelled by userId=" + initiatedByUserId + (initiatedByAdmin ? " (ADMIN)" : "");
            boolean cancelled = bookingDAO.cancelBookingWithConnection(conn, bookingId, remark);
            if (!cancelled) {
                throw new IllegalStateException("failed to update booking status to CANCELLED");
            }

            // 3) create refund payment record (simulate immediate refund)
            Payment refund = new Payment();
            refund.setBookingId(bookingId);
            refund.setAmount(b.getFareTotal() != null ? b.getFareTotal() : BigDecimal.ZERO);
            refund.setPaymentMethod("REFUND");
            refund.setProviderReference("REF-" + System.currentTimeMillis());
            refund.setStatus("REFUNDED");
            refund.setPaidAt(new Timestamp(System.currentTimeMillis()));
            paymentDAO.create(conn, refund);

            conn.commit();
            logger.info("Booking cancelled bookingId={} by userId={} admin={}", bookingId, initiatedByUserId, initiatedByAdmin);
            return true;
        } catch (SQLException | RuntimeException ex) {
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException rbe) {
                    logger.error("Rollback failed after cancel error", rbe);
                }
            }
            logger.error("Error while cancelling bookingId=" + bookingId, ex);
            throw ex;
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (SQLException closeEx) {
                    logger.warn("Failed to close DB connection", closeEx);
                }
            }
        }
    }

    /**
     * Retrieve a booking by id (non-transactional).
     */
    public Optional<Booking> getBookingById(long bookingId) throws SQLException {
        return bookingDAO.findById(bookingId);
    }

    // -----------------------
    // Helpers
    // -----------------------

    /**
     * Simulated payment gateway. Returns true for supported methods (CARD, UPI, WALLET).
     * Replace with real integration in production.
     */
    private boolean simulatePaymentGateway(BigDecimal amount, String method) {
        if (method == null) return false;
        String m = method.trim().toUpperCase();
        switch (m) {
            case "CARD":
            case "UPI":
            case "WALLET":
                return true;
            default:
                return false;
        }
    }
}
