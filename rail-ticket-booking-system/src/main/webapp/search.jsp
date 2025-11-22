<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>

<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <title>Search Trains | Rail Ticket Booking</title>
    <meta name="viewport" content="width=device-width, initial-scale=1">

    <!-- Bootstrap CSS -->
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/css/bootstrap.min.css" rel="stylesheet"/>

    <style>
        body { background: #f8f9fa; padding-top: 70px; }
        .search-panel { max-width: 980px; margin: 0 auto 1rem; }
        .result-card { margin-bottom: 1rem; }
        .small-muted { font-size: 0.9rem; color: #6c757d; }
    </style>
</head>
<body>

<nav class="navbar navbar-expand-lg navbar-light bg-white fixed-top border-bottom">
    <div class="container">
        <a class="navbar-brand fw-bold" href="${pageContext.request.contextPath}/">Rail Ticket Booking</a>
        <div class="collapse navbar-collapse">
            <ul class="navbar-nav ms-auto">
                <li class="nav-item"><a class="nav-link" href="${pageContext.request.contextPath}/">Home</a></li>
                <li class="nav-item"><a class="nav-link active" href="${pageContext.request.contextPath}/search">Search</a></li>
            </ul>
        </div>
    </div>
</nav>

<div class="container search-panel">
    <div class="card">
        <div class="card-body">
            <h5 class="card-title mb-3">Find trains</h5>

            <c:if test="${not empty error}">
                <div class="alert alert-danger">${fn:escapeXml(error)}</div>
            </c:if>
            <c:if test="${not empty message}">
                <div class="alert alert-success">${fn:escapeXml(message)}</div>
            </c:if>

            <form method="get" action="${pageContext.request.contextPath}/search" class="row g-3 align-items-end">
                <div class="col-md-3">
                    <label class="form-label small">From (station code)</label>
                    <input type="text" name="source" class="form-control" maxlength="6"
                           value="${fn:escapeXml(requestScope.source)}" required placeholder="e.g. NDLS">
                </div>

                <div class="col-md-3">
                    <label class="form-label small">To (station code)</label>
                    <input type="text" name="destination" class="form-control" maxlength="6"
                           value="${fn:escapeXml(requestScope.destination)}" required placeholder="e.g. BCT">
                </div>

                <div class="col-md-3">
                    <label class="form-label small">Travel date</label>
                    <input type="date" name="date" class="form-control"
                           value="${fn:escapeXml(requestScope.date)}" required>
                </div>

                <div class="col-md-2">
                    <label class="form-label small">Seats</label>
                    <input type="number" name="seats" class="form-control" min="1" max="100"
                           value="${param.seats != null ? fn:escapeXml(param.seats) : '1'}">
                </div>

                <div class="col-md-1 d-grid">
                    <button type="submit" class="btn btn-primary">Search</button>
                </div>
            </form>
        </div>
    </div>

    <!-- Results -->
    <div class="mt-4">
        <c:choose>
            <c:when test="${empty schedules}">
                <div class="text-center py-5 text-muted">
                    <h5>No trains found</h5>
                    <p class="small-muted">Try different stations or another date.</p>
                </div>
            </c:when>

            <c:otherwise>
                <h5 class="mb-3">Search results</h5>

                <c:forEach var="s" items="${schedules}">
                    <!-- Expect `s` to have: scheduleId, trainId/train (with name & trainNumber), travelDate,
                         departureDatetime, arrivalDatetime, availableSeats, seatFare -->
                    <div class="card result-card">
                        <div class="card-body">
                            <div class="row align-items-center">
                                <div class="col-md-6">
                                    <h6 class="mb-1">
                                        <c:choose>
                                            <c:when test="${not empty s.train}">
                                                ${fn:escapeXml(s.train.name)} <small class="text-muted">(${fn:escapeXml(s.train.trainNumber)})</small>
                                            </c:when>
                                            <c:otherwise>
                                                Train ID: ${s.trainId}
                                            </c:otherwise>
                                        </c:choose>
                                    </h6>
                                    <p class="mb-1 small-muted">
                                        <strong>Travel Date:</strong>
                                        <fmt:formatDate value="${s.travelDate}" pattern="yyyy-MM-dd" />
                                        &nbsp;•&nbsp;
                                        <strong>Dep:</strong>
                                        <fmt:formatDate value="${s.departureDatetime}" pattern="HH:mm" />
                                        &nbsp;•&nbsp;
                                        <strong>Arr:</strong>
                                        <fmt:formatDate value="${s.arrivalDatetime}" pattern="HH:mm" />
                                    </p>

                                    <p class="mb-0 small-muted">
                                        <strong>Route:</strong>
                                        ${fn:escapeXml(requestScope.source)} → ${fn:escapeXml(requestScope.destination)}
                                    </p>
                                </div>

                                <div class="col-md-3 text-md-center">
                                    <p class="mb-1"><strong>Fare</strong></p>
                                    <p class="mb-0">₹ <fmt:formatNumber value="${s.seatFare}" type="number" maxFractionDigits="2" /></p>
                                    <small class="text-muted">per seat</small>
                                </div>

                                <div class="col-md-3 text-end">
                                    <p class="mb-1"><strong>Available</strong></p>
                                    <p class="mb-0">${s.availableSeats}</p>

                                    <div class="mt-2">
                                        <c:choose>
                                            <c:when test="${not empty sessionScope.user}">
                                                <form action="${pageContext.request.contextPath}/book" method="post" class="d-inline-block">
                                                    <input type="hidden" name="scheduleId" value="${s.scheduleId}" />
                                                    <input type="hidden" name="trainId" value="${s.trainId}" />
                                                    <input type="hidden" name="source" value="${fn:escapeXml(requestScope.source)}" />
                                                    <input type="hidden" name="destination" value="${fn:escapeXml(requestScope.destination)}" />
                                                    <input type="hidden" name="seats" value="${param.seats != null ? fn:escapeXml(param.seats) : '1'}" />
                                                    <button type="submit" class="btn btn-success btn-sm"
                                                            <c:if test="${s.availableSeats <= 0}">disabled</c:if> >
                                                        Book
                                                    </button>
                                                </form>

                                                <a class="btn btn-outline-secondary btn-sm ms-1"
                                                   href="${pageContext.request.contextPath}/train/details?id=${s.trainId}">Details</a>
                                            </c:when>
                                            <c:otherwise>
                                                <a class="btn btn-primary btn-sm" href="${pageContext.request.contextPath}/login">
                                                    Login to book
                                                </a>
                                                <a class="btn btn-outline-secondary btn-sm ms-1"
                                                   href="${pageContext.request.contextPath}/train/details?id=${s.trainId}">Details</a>
                                            </c:otherwise>
                                        </c:choose>
                                    </div>
                                </div>
                            </div>
                        </div>
                    </div>
                </c:forEach>

                <!-- Simple pagination placeholder (if your servlet provides paging info) -->
                <c:if test="${not empty page && not empty totalPages}">
                    <nav aria-label="Search results pages">
                        <ul class="pagination justify-content-center">
                            <li class="page-item ${page <= 1 ? 'disabled' : ''}">
                                <a class="page-link" href="${pageContext.request.contextPath}/search?source=${fn:escapeXml(requestScope.source)}&destination=${fn:escapeXml(requestScope.destination)}&date=${fn:escapeXml(requestScope.date)}&page=${page - 1}">Previous</a>
                            </li>
                            <c:forEach var="p" begin="1" end="${totalPages}">
                                <li class="page-item ${p == page ? 'active' : ''}">
                                    <a class="page-link" href="${pageContext.request.contextPath}/search?source=${fn:escapeXml(requestScope.source)}&destination=${fn:escapeXml(requestScope.destination)}&date=${fn:escapeXml(requestScope.date)}&page=${p}">${p}</a>
                                </li>
                            </c:forEach>
                            <li class="page-item ${page >= totalPages ? 'disabled' : ''}">
                                <a class="page-link" href="${pageContext.request.contextPath}/search?source=${fn:escapeXml(requestScope.source)}&destination=${fn:escapeXml(requestScope.destination)}&date=${fn:escapeXml(requestScope.date)}&page=${page + 1}">Next</a>
                            </li>
                        </ul>
                    </nav>
                </c:if>

            </c:otherwise>
        </c:choose>
    </div>
</div>

<!-- Bootstrap JS -->
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>
