<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>

<!doctype html>
<html lang="en">
<head>
    <meta charset="utf-8"/>
    <title>My Bookings | Rail Ticket Booking</title>
    <meta name="viewport" content="width=device-width, initial-scale=1">

    <!-- Bootstrap CSS -->
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/css/bootstrap.min.css" rel="stylesheet"/>

    <style>
        body { background: #f8f9fa; padding-top: 76px; }
        .container { max-width: 1000px; }
        .booking-card { margin-bottom: 1rem; }
        .muted-small { font-size: .9rem; color:#6c757d; }
        .pnr { font-family: monospace; letter-spacing:1px; }
        .actions .btn { margin-left: .25rem; margin-top: .25rem; }
    </style>
</head>
<body>

<nav class="navbar navbar-expand-lg navbar-light bg-white fixed-top border-bottom">
    <div class="container">
        <a class="navbar-brand" href="${pageContext.request.contextPath}/">Rail Ticket Booking</a>
        <div class="collapse navbar-collapse">
            <ul class="navbar-nav ms-auto">
                <li class="nav-item"><a class="nav-link" href="${pageContext.request.contextPath}/search">Search</a></li>
                <li class="nav-item"><a class="nav-link active" href="${pageContext.request.contextPath}/my-bookings">My Bookings</a></li>
            </ul>
        </div>
    </div>
</nav>

<div class="container mt-4">

    <c:if test="${not empty message}">
        <div class="alert alert-success">${fn:escapeXml(message)}</div>
    </c:if>

    <c:if test="${not empty error}">
        <div class="alert alert-danger">${fn:escapeXml(error)}</div>
    </c:if>

    <h3 class="mb-3">My Bookings</h3>

    <c:choose>
        <c:when test="${empty bookings}">
            <div class="card">
                <div class="card-body text-center text-muted">
                    <p class="mb-1">You have no bookings yet.</p>
                    <a class="btn btn-primary btn-sm" href="${pageContext.request.contextPath}/search">Search trains & book</a>
                </div>
            </div>
        </c:when>

        <c:otherwise>
            <c:forEach var="b" items="${bookings}">
                <div class="card booking-card">
                    <div class="card-body">
                        <div class="row">
                            <div class="col-md-8">
                                <div class="d-flex justify-content-between">
                                    <div>
                                        <h5 class="mb-1">${fn:escapeXml(b.trainName)} <small class="text-muted">(${fn:escapeXml(b.trainNumber)})</small></h5>
                                        <div class="muted-small">
                                            <span class="pnr">PNR: <strong>${fn:escapeXml(b.pnr)}</strong></span>
                                            &nbsp;•&nbsp;
                                            Status:
                                            <strong>
                                                <c:choose>
                                                    <c:when test="${fn:toUpperCase(b.status) == 'CONFIRMED'}">
                                                        <span class="text-success">${fn:escapeXml(b.status)}</span>
                                                    </c:when>
                                                    <c:when test="${fn:toUpperCase(b.status) == 'PENDING'}">
                                                        <span class="text-warning">${fn:escapeXml(b.status)}</span>
                                                    </c:when>
                                                    <c:when test="${fn:toUpperCase(b.status) == 'CANCELLED'}">
                                                        <span class="text-danger">${fn:escapeXml(b.status)}</span>
                                                    </c:when>
                                                    <c:otherwise>
                                                        <span>${fn:escapeXml(b.status)}</span>
                                                    </c:otherwise>
                                                </c:choose>
                                            </strong>
                                        </div>
                                    </div>

                                    <div class="text-end muted-small">
                                        <div>Booked at: <fmt:formatDate value="${b.bookedAt}" pattern="yyyy-MM-dd HH:mm" /></div>
                                        <c:if test="${not empty b.cancelledAt}">
                                            <div>Cancelled: <fmt:formatDate value="${b.cancelledAt}" pattern="yyyy-MM-dd HH:mm" /></div>
                                        </c:if>
                                    </div>
                                </div>

                                <p class="mb-1 mt-2">
                                    <strong>Route:</strong> ${fn:escapeXml(b.sourceStationCode)} → ${fn:escapeXml(b.destStationCode)}
                                </p>
                                <p class="mb-0 muted-small">
                                    <strong>Seats:</strong> ${b.seatsBooked}
                                    &nbsp;•&nbsp;
                                    <strong>Fare / seat:</strong> ₹ <fmt:formatNumber value="${b.farePerSeat}" maxFractionDigits="2"/>
                                    &nbsp;•&nbsp;
                                    <strong>Total:</strong> ₹ <fmt:formatNumber value="${b.fareTotal}" maxFractionDigits="2"/>
                                </p>
                            </div>

                            <div class="col-md-4 text-end actions">
                                <a class="btn btn-outline-secondary btn-sm" href="${pageContext.request.contextPath}/booking-success?bookingId=${b.bookingId}">View</a>

                                <c:choose>
                                    <c:when test="${fn:toUpperCase(b.status) == 'CONFIRMED'}">
                                        <form action="${pageContext.request.contextPath}/cancel" method="post" style="display:inline;">
                                            <input type="hidden" name="bookingId" value="${b.bookingId}" />
                                            <button type="submit" class="btn btn-danger btn-sm" onclick="return confirm('Cancel booking PNR: ${fn:escapeXml(b.pnr)}?')">Cancel</button>
                                        </form>

                                        <a class="btn btn-outline-primary btn-sm" href="${pageContext.request.contextPath}/ticket-download?bookingId=${b.bookingId}">Download</a>
                                    </c:when>

                                    <c:when test="${fn:toUpperCase(b.status) == 'PENDING'}">
                                        <a class="btn btn-success btn-sm" href="${pageContext.request.contextPath}/booking?bookingId=${b.bookingId}">Pay</a>
                                        <form action="${pageContext.request.contextPath}/cancel" method="post" style="display:inline;">
                                            <input type="hidden" name="bookingId" value="${b.bookingId}" />
                                            <button type="submit" class="btn btn-danger btn-sm" onclick="return confirm('Cancel pending booking PNR: ${fn:escapeXml(b.pnr)}?')">Cancel</button>
                                        </form>
                                    </c:when>

                                    <c:otherwise>
                                        <button class="btn btn-secondary btn-sm" disabled>—</button>
                                    </c:otherwise>
                                </c:choose>
                            </div>
                        </div>
                    </div>
                </div>
            </c:forEach>

            <!-- Pagination placeholder (if provided by servlet) -->
            <c:if test="${not empty page && not empty totalPages}">
                <nav aria-label="Bookings pages">
                    <ul class="pagination justify-content-center">
                        <li class="page-item ${page <= 1 ? 'disabled' : ''}">
                            <a class="page-link" href="${pageContext.request.contextPath}/my-bookings?page=${page - 1}">Previous</a>
                        </li>
                        <c:forEach begin="1" end="${totalPages}" var="p">
                            <li class="page-item ${p == page ? 'active' : ''}">
                                <a class="page-link" href="${pageContext.request.contextPath}/my-bookings?page=${p}">${p}</a>
                            </li>
                        </c:forEach>
                        <li class="page-item ${page >= totalPages ? 'disabled' : ''}">
                            <a class="page-link" href="${pageContext.request.contextPath}/my-bookings?page=${page + 1}">Next</a>
                        </li>
                    </ul>
                </nav>
            </c:if>
        </c:otherwise>
    </c:choose>
</div>

<!-- Bootstrap JS -->
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>
