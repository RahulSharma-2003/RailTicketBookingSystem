package com.railwaybooking.controller;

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

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import javax.sql.DataSource;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Optional;

/**
 * BookingSuccessServlet - shows the booking confirmation page (ticket).
 *
 * GET /booking-success?bookingId={id}
 */
@WebServlet(name = "BookingSuccessServlet", urlPatterns = {"/booking-success"})
public class BookingSuccessServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(BookingSuccessServlet.class);

    private DataSource dataSource;
    private BookingDAO bookingDAO;
    private TrainDAO trainDAO;
    private ScheduleDAO scheduleDAO;
    private PaymentDAO paymentDAO;

    @Override
    public void init() throws ServletException {
        super.init();
        try {
            this.dataSource = DBConnection.getDataSource();
            this.bookingDAO = new BookingDAO(dataSource);
            this.trainDAO = new TrainDAO(dataSource);
            this.scheduleDAO = new ScheduleDAO(dataSource);
            this.paymentDAO = new PaymentDAO(dataSource);
        } catch (Exception e) {
            logger.error("Failed to initialize DAOs for BookingSuccessServlet", e);
            throw new ServletException(e);
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String bookingIdStr = req.getParameter("bookingId");
        if (bookingIdStr == null || bookingIdStr.isBlank()) {
            req.setAttribute("error", "Missing booking id.");
            req.getRequestDispatcher("/WEB-INF/views/booking-success.jsp").forward(req, resp);
            return;
        }

        long bookingId;
        try {
            bookingId = Long.parseLong(bookingIdStr);
        } catch (NumberFormatException ex) {
            req.setAttribute("error", "Invalid booking id.");
            req.getRequestDispatcher("/WEB-INF/views/booking-success.jsp").forward(req, resp);
            return;
        }

        try {
            Optional<Booking> maybeBooking = bookingDAO.findById(bookingId);
            if (maybeBooking.isEmpty()) {
                req.setAttribute("error", "Booking not found.");
                req.getRequestDispatcher("/WEB-INF/views/booking-success.jsp").forward(req, resp);
                return;
            }
            Booking booking = maybeBooking.get();

            // Authorization: if user is logged in and is not admin, ensure they own the booking
            HttpSession session = req.getSession(false);
            if (session != null && session.getAttribute("user") != null) {
                com.railwaybooking.model.User user = (com.railwaybooking.model.User) session.getAttribute("user");
                // If not admin and not owner => don't show
                if (!"ADMIN".equalsIgnoreCase(user.getRole()) && user.getUserId() != booking.getUserId()) {
                    req.setAttribute("error", "You are not authorized to view this booking.");
                    req.getRequestDispatcher("/WEB-INF/views/booking-success.jsp").forward(req, resp);
                    return;
                }
            }

            // Load train
            Optional<Train> maybeTrain = trainDAO.findById(booking.getTrainId());
            maybeTrain.ifPresent(t -> req.setAttribute("train", t));

            // Load schedule
            Optional<Schedule> maybeSched = scheduleDAO.findById(booking.getScheduleId());
            maybeSched.ifPresent(s -> req.setAttribute("schedule", s));

            // Load latest payment for booking (useful to show provider reference)
            Optional<Payment> maybePayment = paymentDAO.findLatestByBookingId(bookingId);
            maybePayment.ifPresent(p -> req.setAttribute("payment", p));

            req.setAttribute("booking", booking);
            req.getRequestDispatcher("/WEB-INF/views/booking-success.jsp").forward(req, resp);
            return;

        } catch (SQLException ex) {
            logger.error("DB error while loading booking details for id=" + bookingId, ex);
            req.setAttribute("error", "Unable to load booking details. Please try later.");
            req.getRequestDispatcher("/WEB-INF/views/booking-success.jsp").forward(req, resp);
        }
    }
}
