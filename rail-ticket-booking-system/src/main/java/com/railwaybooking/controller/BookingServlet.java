package com.railwaybooking.controller;

import com.railwaybooking.model.Booking;
import com.railwaybooking.model.Train;
import com.railwaybooking.model.Schedule;
import com.railwaybooking.model.User;
import com.railwaybooking.service.BookingService;
import com.railwaybooking.service.TrainService;
import com.railwaybooking.service.ScheduleService; // optional if you have one
import com.railwaybooking.util.DateUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;

/**
 * BookingServlet - delegates booking flow to BookingService.
 *
 * POST /book
 * Expected params:
 *   - scheduleId (long)
 *   - trainId    (int) optional, used to load train info for view
 *   - source     (station code)
 *   - destination(station code)
 *   - seats      (int)
 *   - paymentMethod (CARD|UPI|WALLET) optional
 *
 * Forwards to /WEB-INF/views/booking.jsp with attributes:
 *   - booking  (Booking) on success
 *   - train, schedule, source, destination, seats, farePerSeat, totalFare (for summary)
 *   - error / success messages as needed
 */
@WebServlet(name = "BookingServlet", urlPatterns = {"/book"})
public class BookingServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(BookingServlet.class);

    private BookingService bookingService;
    private TrainService trainService;
    // optional: ScheduleService scheduleService;

    @Override
    public void init() throws ServletException {
        super.init();
        // Use default constructors which use DBConnection internally
        this.bookingService = new BookingService();
        this.trainService = new TrainService();
        // If you have a ScheduleService, instantiate it here.
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // Ensure logged-in
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("user") == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }
        User user = (User) session.getAttribute("user");

        // Read parameters
        String scheduleIdStr = safeTrim(req.getParameter("scheduleId"));
        String trainIdStr = safeTrim(req.getParameter("trainId"));
        String src = safeTrim(req.getParameter("source"));
        String dst = safeTrim(req.getParameter("destination"));
        String seatsStr = safeTrim(req.getParameter("seats"));
        String paymentMethod = safeTrim(req.getParameter("paymentMethod"));

        // Echo attributes for the view in case of error
        req.setAttribute("source", src);
        req.setAttribute("destination", dst);
        req.setAttribute("seats", seatsStr);
        req.setAttribute("paymentMethod", paymentMethod);

        // Basic validation
        if (scheduleIdStr == null || scheduleIdStr.isEmpty() ||
            src == null || src.isEmpty() ||
            dst == null || dst.isEmpty() ||
            seatsStr == null || seatsStr.isEmpty()) {

            req.setAttribute("error", "All booking fields are required (schedule, source, destination, seats).");
            forwardToBookingView(req, resp, trainIdStr, scheduleIdStr);
            return;
        }

        if (src.equalsIgnoreCase(dst)) {
            req.setAttribute("error", "Source and destination cannot be the same.");
            forwardToBookingView(req, resp, trainIdStr, scheduleIdStr);
            return;
        }

        long scheduleId;
        int seats;
        try {
            scheduleId = Long.parseLong(scheduleIdStr);
            seats = Integer.parseInt(seatsStr);
            if (seats <= 0) seats = 1;
        } catch (NumberFormatException ex) {
            req.setAttribute("error", "Invalid numeric input for schedule or seats.");
            forwardToBookingView(req, resp, trainIdStr, scheduleIdStr);
            return;
        }

        if (paymentMethod == null || paymentMethod.isBlank()) {
            paymentMethod = "CARD"; // default
        }

        try {
            // Delegate to service which performs transaction (reserve seats, create booking, create payment)
            Booking created = bookingService.bookTickets(user.getUserId(), scheduleId, src, dst, seats, paymentMethod);

            // Put booking and related info for the JSP
            req.setAttribute("booking", created);

            // Optionally load train & schedule to display in view
            try {
                if (trainIdStr != null && !trainIdStr.isEmpty()) {
                    int trainId = Integer.parseInt(trainIdStr);
                    java.util.Optional<Train> maybeTrain = trainService.findById(trainId);
                    maybeTrain.ifPresent(t -> req.setAttribute("train", t));
                }
            } catch (Exception e) {
                logger.debug("Unable to load train info for view", e);
            }

            // If Booking contains scheduleId/departure times you may not need to load Schedule separately.
            // Forward to booking view (shows PNR + payment instructions etc)
            req.getRequestDispatcher("/WEB-INF/views/booking.jsp").forward(req, resp);
            return;

        } catch (IllegalArgumentException ie) {
            // Business rule failure (e.g., not enough seats)
            logger.info("Booking failed business validation: {}", ie.getMessage());
            req.setAttribute("error", ie.getMessage());
            forwardToBookingView(req, resp, trainIdStr, scheduleIdStr);
            return;
        } catch (SQLException sqle) {
            // DB errors
            logger.error("Database error during booking for userId=" + user.getUserId(), sqle);
            req.setAttribute("error", "Internal server error while placing booking. Please try again later.");
            forwardToBookingView(req, resp, trainIdStr, scheduleIdStr);
            return;
        } catch (Exception ex) {
            logger.error("Unexpected error during booking for userId=" + user.getUserId(), ex);
            req.setAttribute("error", "Unexpected error while placing booking. Please try again.");
            forwardToBookingView(req, resp, trainIdStr, scheduleIdStr);
            return;
        }
    }

    /**
     * Helper to forward to booking.jsp while attempting to provide schedule/train context for the page.
     */
    private void forwardToBookingView(HttpServletRequest req, HttpServletResponse resp, String trainIdStr, String scheduleIdStr)
            throws ServletException, IOException {
        // Try to load train if trainIdStr present (best-effort, ignore errors)
        if (trainIdStr != null && !trainIdStr.isEmpty()) {
            try {
                int tid = Integer.parseInt(trainIdStr);
                java.util.Optional<Train> maybeTrain = trainService.findById(tid);
                maybeTrain.ifPresent(t -> req.setAttribute("train", t));
            } catch (Exception e) {
                logger.debug("Could not load train for booking view", e);
            }
        }

        // If you have a ScheduleService, you can load schedule details here for better UX.
        // e.g., scheduleService.findById(...) and set schedule attribute.

        req.getRequestDispatcher("/WEB-INF/views/booking.jsp").forward(req, resp);
    }

    private static String safeTrim(String s) {
        return s == null ? null : s.trim();
    }
}
