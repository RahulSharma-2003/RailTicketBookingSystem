<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>

<!doctype html>
<html lang="en">
<head>
    <meta charset="utf-8"/>
    <title>Booking | Rail Ticket Booking</title>
    <meta name="viewport" content="width=device-width, initial-scale=1">

    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/css/bootstrap.min.css" rel="stylesheet"/>

    <style>
        body { background:#f8f9fa; padding-top:70px; }
        .box { max-width: 960px; margin: 2rem auto; }
        .summary-card { margin-bottom: 1rem; }
        .muted-small { font-size:.9rem; color:#6c757d; }
        .label { font-weight:600; }
    </style>
</head>
<body>

<nav class="navbar navbar-expand-lg navbar-light bg-white fixed-top border-bottom">
    <div class="container">
        <a class="navbar-brand" href="${pageContext.request.contextPath}/">Rail Ticket Booking</a>
    </div>
</nav>

<div class="container box">
    <c:if test="${not empty error}">
        <div class="alert alert-danger">${fn:escapeXml(error)}</div>
    </c:if>
    <c:if test="${not empty success}">
        <div class="alert alert-success">${fn:escapeXml(success)}</div>
    </c:if>

    <c:choose>
        <!-- If booking exists (after booking flow) show booking details -->
        <c:when test="${not empty booking}">
            <div class="card mb-3">
                <div class="card-body">
                    <h4 class="card-title">Booking ${fn:escapeXml(booking.status)}</h4>
                    <p class="muted-small mb-2">PNR: <strong>${fn:escapeXml(booking.pnr)}</strong></p>

                    <div class="row">
                        <div class="col-md-6">
                            <p class="mb-1"><span class="label">Train:</span> ${fn:escapeXml(train.name)} (${fn:escapeXml(train.trainNumber)})</p>
                            <p class="mb-1"><span class="label">From:</span> ${fn:escapeXml(source)}</p>
                            <p class="mb-1"><span class="label">To:</span> ${fn:escapeXml(destination)}</p>
                            <p class="mb-1"><span class="label">Travel Date:</span>
                                <fmt:formatDate value="${booking.bookedAt}" pattern="yyyy-MM-dd" /></p>
                        </div>
                        <div class="col-md-6 text-md-end">
                            <p class="mb-1"><span class="label">Seats:</span> ${booking.seatsBooked}</p>
                            <p class="mb-1"><span class="label">Fare / seat:</span> ₹ <fmt:formatNumber value="${booking.farePerSeat}" maxFractionDigits="2"/></p>
                            <p class="mb-1"><span class="label">Total:</span> ₹ <fmt:formatNumber value="${booking.fareTotal}" maxFractionDigits="2"/></p>
                        </div>
                    </div>

                    <hr/>

                    <c:choose>
                        <c:when test="${booking.status == 'PENDING'}">
                            <p class="text-warning">Payment pending. Please complete payment below.</p>
                            <!-- show a simple payment button that sends user to payment page -->
                            <form action="${pageContext.request.contextPath}/payment" method="post">
                                <input type="hidden" name="bookingId" value="${booking.bookingId}" />
                                <div class="mb-2">
                                    <label class="form-label small">Select payment method</label>
                                    <select name="paymentMethod" class="form-select" required>
                                        <c:forEach var="m" items="${paymentMethods}">
                                            <option value="${m}">${m}</option>
                                        </c:forEach>
                                    </select>
                                </div>
                                <button class="btn btn-success" type="submit">Pay ₹ <fmt:formatNumber value="${booking.fareTotal}" maxFractionDigits="2"/></button>
                            </form>
                        </c:when>
                        <c:when test="${booking.status == 'CONFIRMED'}">
                            <p class="text-success">Your booking is confirmed. A confirmation email has been sent (if configured).</p>
                            <a class="btn btn-outline-primary" href="${pageContext.request.contextPath}/my-bookings">View my bookings</a>
                        </c:when>
                        <c:otherwise>
                            <p class="text-muted">Booking status: <strong>${fn:escapeXml(booking.status)}</strong></p>
                            <a class="btn btn-outline-primary" href="${pageContext.request.contextPath}/my-bookings">View my bookings</a>
                        </c:otherwise>
                    </c:choose>
                </div>
            </div>
        </c:when>

        <!-- Otherwise show booking summary and booking form -->
        <c:otherwise>
            <div class="card summary-card">
                <div class="card-body">
                    <h4 class="card-title mb-3">Booking summary</h4>

                    <div class="row">
                        <div class="col-md-6">
                            <p class="mb-1"><span class="label">Train:</span> ${fn:escapeXml(train.name)} (${fn:escapeXml(train.trainNumber)})</p>
                            <p class="mb-1"><span class="label">From:</span> ${fn:escapeXml(source)}</p>
                            <p class="mb-1"><span class="label">To:</span> ${fn:escapeXml(destination)}</p>
                            <p class="mb-1"><span class="label">Travel Date:</span>
                                <fmt:formatDate value="${schedule.travelDate}" pattern="yyyy-MM-dd" />
                            </p>
                            <p class="mb-1"><span class="label">Departure:</span>
                                <fmt:formatDate value="${schedule.departureDatetime}" pattern="HH:mm" />
                            </p>
                        </div>

                        <div class="col-md-6 text-md-end">
                            <p class="mb-1"><span class="label">Seats:</span> ${seats}</p>
                            <p class="mb-1"><span class="label">Fare / seat:</span> ₹ <fmt:formatNumber value="${farePerSeat}" maxFractionDigits="2"/></p>
                            <p class="mb-1"><span class="label">Total Fare:</span> <strong>₹ <fmt:formatNumber value="${totalFare}" maxFractionDigits="2"/></strong></p>
                            <p class="mb-1 muted-small">Available seats: ${schedule.availableSeats}</p>
                        </div>
                    </div>

                    <hr/>

                    <c:if test="${not empty sessionScope.user}">
                        <form action="${pageContext.request.contextPath}/book" method="post" class="row g-2">
                            <input type="hidden" name="scheduleId" value="${schedule.scheduleId}" />
                            <input type="hidden" name="trainId" value="${train.trainId}" />
                            <input type="hidden" name="source" value="${fn:escapeXml(source)}" />
                            <input type="hidden" name="destination" value="${fn:escapeXml(destination)}" />
                            <input type="hidden" name="seats" value="${seats}" />

                            <div class="col-md-6">
                                <label class="form-label small">Payment method</label>
                                <select name="paymentMethod" class="form-select" required>
                                    <c:forEach var="m" items="${paymentMethods}">
                                        <option value="${m}">${m}</option>
                                    </c:forEach>
                                </select>
                            </div>

                            <div class="col-md-6 d-flex align-items-end justify-content-end">
                                <button class="btn btn-success" type="submit">Confirm &amp; Pay ₹ <fmt:formatNumber value="${totalFare}" maxFractionDigits="2"/></button>
                            </div>
                        </form>
                    <c:else>
                        <div class="alert alert-info">
                            Please <a href="${pageContext.request.contextPath}/login">login</a> to proceed with booking.
                        </div>
                    </c:if>
                </div>
            </div>

            <div class="text-muted small">
                <p class="mb-1">By confirming you agree to the terms and conditions of this demo system.</p>
            </div>
        </c:otherwise>
    </c:choose>

    <div class="mt-3">
        <a class="btn btn-outline-secondary btn-sm" href="${pageContext.request.contextPath}/search">← Back to search</a>
    </div>
</div>

<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>
