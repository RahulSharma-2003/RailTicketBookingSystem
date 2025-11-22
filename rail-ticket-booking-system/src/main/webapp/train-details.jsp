<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>

<!doctype html>
<html lang="en">
<head>
    <meta charset="utf-8"/>
    <title>Train Details | Rail Ticket Booking</title>
    <meta name="viewport" content="width=device-width, initial-scale=1">

    <!-- Bootstrap CSS -->
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/css/bootstrap.min.css" rel="stylesheet"/>

    <style>
        body { background: #f8f9fa; padding-top: 70px; }
        .train-header { margin-bottom: 1rem; }
        .route-table td, .route-table th { vertical-align: middle; }
        .schedule-card { margin-bottom: 1rem; }
        .muted-small { font-size: .9rem; color: #6c757d; }
    </style>
</head>
<body>

<nav class="navbar navbar-expand-lg navbar-light bg-white fixed-top border-bottom">
    <div class="container">
        <a class="navbar-brand fw-bold" href="${pageContext.request.contextPath}/">Rail Ticket Booking</a>
        <div class="collapse navbar-collapse">
            <ul class="navbar-nav ms-auto">
                <li class="nav-item"><a class="nav-link" href="${pageContext.request.contextPath}/search">Search</a></li>
                <li class="nav-item"><a class="nav-link" href="${pageContext.request.contextPath}/my-bookings">My Bookings</a></li>
            </ul>
        </div>
    </div>
</nav>

<div class="container">

    <c:if test="${not empty error}">
        <div class="alert alert-danger mt-3">${fn:escapeXml(error)}</div>
    </c:if>

    <c:if test="${empty train}">
        <div class="alert alert-warning mt-4">Train not found.</div>
    </c:if>

    <c:if test="${not empty train}">
        <div class="train-header mt-4 mb-3">
            <div class="row align-items-center">
                <div class="col-md-8">
                    <h3 class="mb-0">${fn:escapeXml(train.name)} <small class="text-muted">(${fn:escapeXml(train.trainNumber)})</small></h3>
                    <p class="muted-small mb-0">Train ID: ${train.trainId} • Total seats: ${train.totalSeats} • Fare (default): ₹
                        <c:out value="${train.seatFare}"/></p>
                </div>
                <div class="col-md-4 text-md-end">
                    <c:choose>
                        <c:when test="${not empty sessionScope.user}">
                            <a class="btn btn-primary" href="${pageContext.request.contextPath}/admin/trains/edit?id=${train.trainId}">Edit (admin)</a>
                        </c:when>
                        <c:otherwise>
                            <!-- non-admin: show nothing or book links below -->
                        </c:otherwise>
                    </c:choose>
                </div>
            </div>
        </div>

        <!-- Route table -->
        <div class="card mb-4">
            <div class="card-body">
                <h5 class="card-title">Route</h5>
                <p class="muted-small">Stations in order of journey</p>
                <div class="table-responsive">
                    <table class="table table-sm table-borderless route-table">
                        <thead>
                            <tr>
                                <th>#</th>
                                <th>Station Code</th>
                                <th>Station Name</th>
                                <th>Arrival</th>
                                <th>Departure</th>
                                <th class="text-end">Distance (km)</th>
                            </tr>
                        </thead>
                        <tbody>
                            <c:forEach var="r" items="${routes}">
                                <tr>
                                    <td>${r.stationOrder}</td>
                                    <td><strong>${fn:escapeXml(r.stationCode)}</strong></td>
                                    <td>${fn:escapeXml(r.stationName)}</td>
                                    <td>
                                        <c:choose>
                                            <c:when test="${not empty r.arrivalTime}">
                                                ${fn:escapeXml(r.arrivalTime)} <!-- expected HH:mm:ss or formatted string -->
                                            </c:when>
                                            <c:otherwise>--</c:otherwise>
                                        </c:choose>
                                    </td>
                                    <td>
                                        <c:choose>
                                            <c:when test="${not empty r.departureTime}">
                                                ${fn:escapeXml(r.departureTime)}
                                            </c:when>
                                            <c:otherwise>--</c:otherwise>
                                        </c:choose>
                                    </td>
                                    <td class="text-end">${r.distanceKm != null ? r.distanceKm : '-'}</td>
                                </tr>
                            </c:forEach>
                        </tbody>
                    </table>
                </div>
            </div>
        </div>

        <!-- Schedules -->
        <div class="mb-4">
            <h5>Available schedules</h5>
            <p class="muted-small">Select a date/time to book. Only schedules with available seats are shown.</p>

            <c:if test="${empty schedules}">
                <div class="alert alert-info">No schedules available for this train.</div>
            </c:if>

            <c:forEach var="s" items="${schedules}">
                <div class="card schedule-card">
                    <div class="card-body">
                        <div class="row align-items-center">
                            <div class="col-md-5">
                                <h6 class="mb-1">Travel Date:
                                    <fmt:formatDate value="${s.travelDate}" pattern="yyyy-MM-dd" />
                                </h6>
                                <p class="mb-0 muted-small">
                                    Departure:
                                    <fmt:formatDate value="${s.departureDatetime}" pattern="HH:mm" />
                                    &nbsp;•&nbsp;
                                    Arrival:
                                    <fmt:formatDate value="${s.arrivalDatetime}" pattern="HH:mm" />
                                </p>
                            </div>

                            <div class="col-md-3 text-center">
                                <p class="mb-1"><strong>Fare</strong></p>
                                <p class="mb-0">₹ <fmt:formatNumber value="${s.seatFare}" type="number" maxFractionDigits="2"/></p>
                                <small class="muted-small">per seat</small>
                            </div>

                            <div class="col-md-2 text-center">
                                <p class="mb-1"><strong>Available</strong></p>
                                <p class="mb-0">${s.availableSeats}</p>
                            </div>

                            <div class="col-md-2 text-end">
                                <c:choose>
                                    <c:when test="${not empty sessionScope.user}">
                                        <form action="${pageContext.request.contextPath}/book" method="post" class="d-inline-block">
                                            <input type="hidden" name="scheduleId" value="${s.scheduleId}" />
                                            <input type="hidden" name="trainId" value="${train.trainId}" />
                                            <input type="hidden" name="source" value="${param.source != null ? fn:escapeXml(param.source) : ''}" />
                                            <input type="hidden" name="destination" value="${param.destination != null ? fn:escapeXml(param.destination) : ''}" />
                                            <div class="input-group input-group-sm">
                                                <input type="number" name="seats" class="form-control" value="1" min="1" max="${s.availableSeats}" style="width:85px">
                                                <button type="submit" class="btn btn-success">Book</button>
                                            </div>
                                        </form>
                                    </c:when>
                                    <c:otherwise>
                                        <a class="btn btn-primary" href="${pageContext.request.contextPath}/login">Login to book</a>
                                    </c:otherwise>
                                </c:choose>
                            </div>
                        </div>
                    </div>
                </div>
            </c:forEach>
        </div>

        <!-- Back link -->
        <div class="mb-5">
            <a href="${pageContext.request.contextPath}/search" class="btn btn-outline-secondary btn-sm">← Back to search</a>
        </div>
    </c:if>
</div>

<!-- Bootstrap JS -->
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>
