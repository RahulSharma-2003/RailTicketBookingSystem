<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>

<!doctype html>
<html lang="en">
<head>
    <meta charset="utf-8"/>
    <title>Booking Confirmed | Rail Ticket Booking</title>
    <meta name="viewport" content="width=device-width, initial-scale=1">

    <!-- Bootstrap CSS -->
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/css/bootstrap.min.css" rel="stylesheet"/>

    <style>
        body { background:#f8f9fa; padding-top:70px; }
        .box { max-width: 900px; margin: 2.5rem auto; }
        .ticket { border-radius: 8px; box-shadow: 0 8px 30px rgba(0,0,0,0.06); background: #fff; padding: 1.5rem; }
        .muted-small { font-size:.9rem; color:#6c757d; }
        .head { display:flex; justify-content:space-between; align-items:center; margin-bottom:1rem;}
        .pnr { font-family: monospace; letter-spacing: 2px; font-weight:700; font-size:1.25rem; }
        .btn-group-sm > .btn { padding: .45rem .75rem; }
        @media print {
            .no-print { display:none !important; }
            body { background: #fff; }
        }
    </style>
</head>
<body>

<nav class="navbar navbar-expand-lg navbar-light bg-white fixed-top border-bottom no-print">
    <div class="container">
        <a class="navbar-brand" href="${pageContext.request.contextPath}/">Rail Ticket Booking</a>
        <div class="ms-auto">
            <a class="btn btn-outline-secondary btn-sm" href="${pageContext.request.contextPath}/my-bookings">My Bookings</a>
        </div>
    </div>
</nav>

<div class="container box">
    <c:if test="${not empty error}">
        <div class="alert alert-danger">${fn:escapeXml(error)}</div>
    </c:if>

    <c:if test="${not empty booking}">
        <div class="ticket">
            <div class="head">
                <div>
                    <h4 class="mb-0">${fn:escapeXml(train.name)} <small class="text-muted">(${fn:escapeXml(train.trainNumber)})</small></h4>
                    <div class="muted-small">Booking for <fmt:formatDate value="${booking.bookedAt}" pattern="yyyy-MM-dd HH:mm" /></div>
                </div>

                <div class="text-end">
                    <div class="muted-small">PNR</div>
                    <div class="pnr text-primary">${fn:escapeXml(booking.pnr)}</div>
                    <div class="muted-small">Status: <strong>${fn:escapeXml(booking.status)}</strong></div>
                </div>
            </div>

            <hr/>

            <div class="row mb-3">
                <div class="col-md-6">
                    <p class="mb-1"><strong>From</strong></p>
                    <p class="mb-1">${fn:escapeXml(booking.sourceStationCode)}</p>
                    <p class="muted-small">Departure:
                        <fmt:formatDate value="${schedule.departureDatetime}" pattern="yyyy-MM-dd HH:mm"/></p>
                </div>

                <div class="col-md-6 text-end">
                    <p class="mb-1"><strong>To</strong></p>
                    <p class="mb-1">${fn:escapeXml(booking.destStationCode)}</p>
                    <p class="muted-small">Arrival:
                        <fmt:formatDate value="${schedule.arrivalDatetime}" pattern="yyyy-MM-dd HH:mm"/></p>
                </div>
            </div>

            <div class="row mb-2">
                <div class="col-md-4">
                    <p class="mb-1 muted-small">Seats</p>
                    <p class="mb-0">${booking.seatsBooked}</p>
                </div>
                <div class="col-md-4">
                    <p class="mb-1 muted-small">Fare / Seat</p>
                    <p class="mb-0">₹ <fmt:formatNumber value="${booking.farePerSeat}" maxFractionDigits="2"/></p>
                </div>
                <div class="col-md-4 text-end">
                    <p class="mb-1 muted-small">Total Paid</p>
                    <p class="mb-0">₹ <fmt:formatNumber value="${booking.fareTotal}" maxFractionDigits="2"/></p>
                </div>
            </div>

            <hr/>

            <div class="d-flex justify-content-between align-items-center">
                <div class="muted-small">
                    <div>Booking Id: <strong>${booking.bookingId}</strong></div>
                    <div>Payment reference: <strong><c:out value="${payment.providerReference}"/></strong></div>
                </div>

                <div class="no-print">
                    <div class="btn-group btn-group-sm" role="group" aria-label="actions">
                        <button class="btn btn-primary" onclick="window.print()">Print Ticket</button>
                        <a class="btn btn-outline-secondary" href="${pageContext.request.contextPath}/my-bookings">My Bookings</a>
                        <c:if test="${not empty payment.status && payment.status == 'SUCCESS'}">
                            <a class="btn btn-outline-success" href="${pageContext.request.contextPath}/ticket-download?bookingId=${booking.bookingId}">Download PDF</a>
                        </c:if>
                    </div>
                </div>
            </div>
        </div>
    </c:if>

    <c:if test="${empty booking && empty error}">
        <div class="alert alert-warning">No booking to display. If you were just redirected here, ensure the bookingId query parameter is present.</div>
    </c:if>
</div>

<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>
