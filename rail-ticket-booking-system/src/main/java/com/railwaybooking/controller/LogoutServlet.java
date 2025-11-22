package com.railwaybooking.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.IOException;

/**
 * LogoutServlet - logs out the current user by invalidating the session
 * and clearing the JSESSIONID cookie, then redirects to the login page.
 *
 * URL: /logout
 *
 * Supports GET and POST (so logout can be triggered from a link or a form).
 */
@WebServlet(name = "LogoutServlet", urlPatterns = {"/logout"})
public class LogoutServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(LogoutServlet.class);

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        performLogout(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        performLogout(req, resp);
    }

    private void performLogout(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        HttpSession session = req.getSession(false);
        if (session != null) {
            Object userObj = session.getAttribute("user");
            try {
                session.removeAttribute("user");
                session.invalidate();
                if (userObj != null) {
                    logger.info("User logged out: {}", userObj.toString());
                } else {
                    logger.info("Anonymous session invalidated during logout.");
                }
            } catch (IllegalStateException ise) {
                // session already invalidated
                logger.debug("Session already invalidated: {}", ise.getMessage());
            }
        } else {
            logger.debug("No session found for logout request.");
        }

        // Remove JSESSIONID cookie from browser (best-effort)
        Cookie[] cookies = req.getCookies();
        if (cookies != null) {
            String contextPath = req.getContextPath();
            for (Cookie cookie : cookies) {
                if ("JSESSIONID".equalsIgnoreCase(cookie.getName())) {
                    Cookie toDelete = new Cookie(cookie.getName(), "");
                    // set path to context path (or "/" if empty) so it matches cookie path
                    toDelete.setPath((contextPath == null || contextPath.isEmpty()) ? "/" : contextPath);
                    toDelete.setMaxAge(0);
                    toDelete.setHttpOnly(true);
                    // do not force secure flag here; container handles it in production
                    resp.addCookie(toDelete);
                    logger.debug("Cleared JSESSIONID cookie");
                    break;
                }
            }
        }

        // Redirect to login page (you can change to homepage if preferred)
        String loginUrl = req.getContextPath() + "/login";
        resp.sendRedirect(loginUrl);
    }
}
