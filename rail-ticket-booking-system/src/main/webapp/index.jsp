<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<!doctype html>
<html lang="en">
<head>
    <meta charset="utf-8"/>
    <title>Rail Ticket Booking System</title>
    <meta name="viewport" content="width=device-width, initial-scale=1">

    <!-- Bootstrap (CDN) -->
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/css/bootstrap.min.css" rel="stylesheet"
          integrity="sha384-ENjdO4Dr2bkBIFxQpeoYz1Hn6QZ8b1qz5i6t2e1q0j0q0bK0h0gq0Q0n5aI1j2x" crossorigin="anonymous">

    <style>
        /* Small site-specific tweaks */
        body { padding-top: 70px; }
        .hero { background: linear-gradient(90deg, #0d6efd22, rgba(13,110,253,0.05)); padding: 40px 0; border-radius: 6px; }
        .search-card { margin-top: -30px; box-shadow: 0 8px 24px rgba(0,0,0,0.06); }
        .feature { padding: 2rem 1rem; }
        footer { padding: 2rem 0; color: #6c757d; }
    </style>
</head>
<body>

<nav class="navbar navbar-expand-lg navbar-light bg-white fixed-top border-bottom">
    <div class="container">
        <a class="navbar-brand fw-bold" href="${pageContext.request.contextPath}/">Rail Ticket Booking</a>
        <button class="navbar-toggler" type="button" data-bs-toggle="collapse" data-bs-target="#mainNav"
                aria-controls="mainNav" aria-expanded="false" aria-label="Toggle navigation">
            <span class="navbar-toggler-icon"></span>
        </button>

        <div class="collapse navbar-collapse" id="mainNav">
            <ul class="navbar-nav ms-auto align-items-center">
                <li class="nav-item">
                    <a class="nav-link" href="${pageContext.request.contextPath}/">Home</a>
                </li>
                <li class="nav-item">
                    <a class="nav-link" href="${pageContext.request.contextPath}/search">Search Trains</a>
                </li>

                <c:choose>
                    <c:when test="${not empty sessionScope.user}">
                        <li class="nav-item dropdown">
                            <a class="nav-link dropdown-toggle" href="#" id="userMenu" role="button" data-bs-toggle="dropdown"
                               aria-expanded="false">
                                <i class="bi bi-person-circle"></i> ${fn:escapeXml(sessionScope.user.name)}
                            </a>
                            <ul class="dropdown-menu dropdown-menu-end" aria-labelledby="userMenu">
                                <li><a class="dropdown-item" href="${pageContext.request.contextPath}/profile">Profile</a></li>
                                <li><a class="dropdown-item" href="${pageContext.request.contextPath}/my-bookings">My Bookings</a></li>
                                <li><hr class="dropdown-divider"/></li>
                                <li>
                                    <form action="${pageContext.request.contextPath}/logout" method="post" class="m-0">
                                        <button type="submit" class="dropdown-item">Logout</button>
                                    </form>
                                </li>
                            </ul>
                        </li>
                    </c:when>
                    <c:otherwise>
                        <li class="nav-item">
                            <a class="nav-link" href="${pageContext.request.contextPath}/login">Login</a>
                        </li>
                        <li class="nav-item">
                            <a class="nav-link" href="${pageContext.request.contextPath}/register">Register</a>
                        </li>
                    </c:otherwise>
                </c:choose>

                <li class="nav-item">
                    <a class="nav-link text-muted" href="${pageContext.request.contextPath}/admin/login">Admin</a>
                </li>
            </ul>
        </div>
    </div>
</nav>

<div class="container">
    <!-- Hero -->
    <div class="hero p-4 my-4">
        <div class="row align-items-center">
            <div class="col-md-7">
                <h1 class="display-6 mb-3">Book train tickets easily — fast search, secure payments.</h1>
                <p class="lead text-muted">Search schedules, book seats, and manage your bookings. Demo project built with Java Servlets, JDBC, MySQL and HikariCP.</p>
                <p>
                    <a href="${pageContext.request.contextPath}/search" class="btn btn-primary btn-lg me-2">Search Trains</a>
                    <a href="${pageContext.request.contextPath}/register" class="btn btn-outline-secondary btn-lg">Create Account</a>
                </p>
            </div>

            <div class="col-md-5">
                <!-- Quick search card -->
                <div class="card search-card p-3">
                    <div class="card-body">
                        <h5 class="card-title mb-3">Quick search</h5>
                        <form method="get" action="${pageContext.request.contextPath}/search">
                            <div class="mb-2">
                                <label class="form-label small">From (station code)</label>
                                <input name="source" type="text" class="form-control" placeholder="e.g. NDLS" maxlength="6" required>
                            </div>
                            <div class="mb-2">
                                <label class="form-label small">To (station code)</label>
                                <input name="destination" type="text" class="form-control" placeholder="e.g. BCT" maxlength="6" required>
                            </div>
                            <div class="mb-3">
                                <label class="form-label small">Travel date</label>
                                <input name="date" type="date" class="form-control" required>
                            </div>
                            <div class="d-grid">
                                <button class="btn btn-success" type="submit">Search Trains</button>
                            </div>
                        </form>
                    </div>
                </div>
                <!-- /card -->
            </div>
        </div>
    </div>

    <!-- Features / quick links -->
    <div class="row text-center mb-4">
        <div class="col-md-4 feature">
            <h5>Find trains</h5>
            <p class="text-muted small">Search by route and date to view schedules and availability.</p>
            <a class="btn btn-sm btn-outline-primary" href="${pageContext.request.contextPath}/search">Start search</a>
        </div>
        <div class="col-md-4 feature">
            <h5>Manage bookings</h5>
            <p class="text-muted small">View, cancel, and download your booking details from your account.</p>
            <a class="btn btn-sm btn-outline-primary" href="${pageContext.request.contextPath}/my-bookings">My Bookings</a>
        </div>
        <div class="col-md-4 feature">
            <h5>Secure payments</h5>
            <p class="text-muted small">Integrated payment workflow with confirmation and receipts.</p>
            <a class="btn btn-sm btn-outline-primary" href="${pageContext.request.contextPath}/payment">Payments</a>
        </div>
    </div>

    <!-- Optional: Featured trains (if controller provides 'featuredTrains' attribute) -->
    <c:if test="${not empty requestScope.featuredTrains}">
        <h3 class="mb-3">Featured trains</h3>
        <div class="list-group mb-4">
            <c:forEach var="t" items="${requestScope.featuredTrains}">
                <a href="${pageContext.request.contextPath}/train/details?id=${t.trainId}" class="list-group-item list-group-item-action">
                    <div class="d-flex w-100 justify-content-between">
                        <h5 class="mb-1">${fn:escapeXml(t.name)} (${fn:escapeXml(t.trainNumber)})</h5>
                        <small>Seats: ${t.totalSeats}</small>
                    </div>
                    <p class="mb-1 text-muted">Fare: ${t.seatFare}</p>
                </a>
            </c:forEach>
        </div>
    </c:if>

    <footer class="border-top mt-5">
        <div class="row">
            <div class="col-md-8">
                <p class="mb-0">© <fmt:formatDate value="${pageContext.request.time}" pattern="yyyy" /> Railway Inc. — Demo project.</p>
            </div>
            <div class="col-md-4 text-end">
                <small class="text-muted">Built with Java, Servlets, JDBC &amp; MySQL</small>
            </div>
        </div>
    </footer>
</div>

<!-- Bootstrap JS (CDN) -->
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/js/bootstrap.bundle.min.js"
        integrity="sha384-qQ1N6zWv7r7WfWQyTgwF6F9k6g1q0h0gq2Z0k0Wq0q0h0gq0k0Q0n5aI1j2x" crossorigin="anonymous"></script>

<!-- Optional: include icons (Bootstrap icons CDN) -->
<link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.css">

</body>
</html>
