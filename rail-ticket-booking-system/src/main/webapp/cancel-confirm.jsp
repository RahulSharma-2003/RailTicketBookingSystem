<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>

<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8"/>
  <title>Confirm Cancellation | Rail Ticket Booking</title>
  <meta name="viewport" content="width=device-width, initial-scale=1">

  <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/css/bootstrap.min.css" rel="stylesheet"/>

  <style>
    body { background: #f8f9fa; padding-top: 76px; }
    .box { max-width: 720px; margin: 2.5rem auto; }
    .ticket { background: #fff; padding: 1.25rem; border-radius: 8px; box-shadow: 0 10px 30px rgba(0,0,0,0.05); }
    .muted-small { font-size: .9rem; color:#6c757d; }
    .pnr { font-family: monospace; letter-spacing: 1px; font-weight:600; }
  </style>
</head>
<body>

<nav class="navbar navbar-light bg-white fixed-top border-bottom">
  <div class="container">
    <a class="navbar-brand" href="${pageContext.request.contextPath}/">Rail Ticket Booking</a>
  </div>
</nav>

<div class="container box">
  <c:if test="${not empty error}">
    <div class="alert alert-danger">${fn:escapeXml(error)}</div>
  </c:if>
  <c:if test="${not empty message}">
    <div class="alert alert-success">${fn:escapeXml(message)}</div>
  </c:if>

  <c:choose>
    <c:when test="${empty booking}">
      <div class="alert alert-warning">No booking selected for cancellation.</div>
      <a class="btn btn-outline-secondary" href="${pageContext.request.contextPath}/my-bookings">Back to My Bookings</a>
    </c:when>

    <c:otherwise>
      <div class="ticket">
        <div class="d-flex justify-content-between align-items-start mb-3">
          <div>
            <h5 class="mb-1">${fn:escapeXml(train != null ? train.name : 'Train')}</h5>
            <div class="muted-small">${fn:escapeXml(train != null ? train.trainNumber : '')}</div>
          </div>

          <div class="text-end">
            <div class="muted-small">PNR</div>
            <div class="pnr text-danger">${fn:escapeXml(booking.pnr)}</div>
            <div class="muted-small">Status: <strong>${fn:escapeXml(booking.status)}</strong></div>
          </div>
        </div>

        <div class="row mb-2">
          <div class="col-md-6">
            <p class="mb-1"><strong>From</strong></p>
            <p class="mb-1">${fn:escapeXml(booking.sourceStationCode)}</p>
            <p class="muted-small">Departure:
              <c:choose>
                <c:when test="${not empty schedule}">
                  <fmt:formatDate value="${schedule.departureDatetime}" pattern="yyyy-MM-dd HH:mm" />
                </c:when>
                <c:otherwise>
                  --
                </c:otherwise>
              </c:choose>
            </p>
          </div>

          <div class="col-md-6 text-end">
            <p class="mb-1"><strong>To</strong></p>
            <p class="mb-1">${fn:escapeXml(booking.destStationCode)}</p>
            <p class="muted-small">Arrival:
              <c:choose>
                <c:when test="${not empty schedule}">
                  <fmt:formatDate value="${schedule.arrivalDatetime}" pattern="yyyy-MM-dd HH:mm" />
                </c:when>
                <c:otherwise>
                  --
                </c:otherwise>
              </c:choose>
            </p>
          </div>
        </div>

        <hr/>

        <div class="row mb-2">
          <div class="col-md-6">
            <p class="mb-1 muted-small">Seats to cancel</p>
            <p class="mb-0"><strong>${booking.seatsBooked}</strong></p>
          </div>
          <div class="col-md-6 text-end">
            <p class="mb-1 muted-small">Total paid</p>
            <p class="mb-0">₹ <fmt:formatNumber value="${booking.fareTotal}" maxFractionDigits="2" /></p>
          </div>
        </div>

        <div class="row mb-3">
          <div class="col-md-12">
            <p class="mb-1 muted-small">Estimated refund</p>
            <p class="mb-0"><strong>₹ <fmt:formatNumber value="${refundAmount != null ? refundAmount : 0}" maxFractionDigits="2" /></strong></p>
            <small class="text-muted">Refund policy: full refund shown here is simulated. Real refunds depend on payment provider and cancellation policy.</small>
          </div>
        </div>

        <form action="${pageContext.request.contextPath}/cancel" method="post">
          <!-- Hidden booking id -->
          <input type="hidden" name="bookingId" value="${booking.bookingId}" />

          <!-- CSRF token placeholder: add your token input if implemented -->
          <!-- <input type="hidden" name="_csrf" value="${sessionScope.csrfToken}" /> -->

          <div class="d-flex justify-content-between mt-4">
            <a class="btn btn-outline-secondary" href="${pageContext.request.contextPath}/my-bookings">Back</a>

            <div>
              <button type="button" class="btn btn-light me-2" onclick="window.location.href='${pageContext.request.contextPath}/booking-success?bookingId=${booking.bookingId}'">View Booking</button>
              <button type="submit" class="btn btn-danger"
                      onclick="return confirm('Are you sure you want to cancel booking PNR: ${fn:escapeXml(booking.pnr)} ?');">
                Confirm Cancellation
              </button>
            </div>
          </div>
        </form>
      </div>
    </c:otherwise>
  </c:choose>
</div>

<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>
