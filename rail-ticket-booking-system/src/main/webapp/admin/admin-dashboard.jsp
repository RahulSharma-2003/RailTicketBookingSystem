<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ include file="/WEB-INF/views/admin/header.jsp" %>

<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8"/>
  <title>Admin Dashboard | Rail Ticket Booking</title>
  <meta name="viewport" content="width=device-width, initial-scale=1">

  <!-- Bootstrap -->
  <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/css/bootstrap.min.css" rel="stylesheet"/>

  <style>
    body { background: #f8f9fa; padding-top: 72px; }
    .stat-card { border-radius: 10px; padding: 1rem; box-shadow: 0 6px 18px rgba(0,0,0,0.04); background: #fff; }
    .muted-small { font-size:.9rem; color:#6c757d; }
    .table-sm td, .table-sm th { vertical-align: middle; }
    .pnr { font-family: monospace; letter-spacing: 1px; }
  </style>
</head>
<body>

<nav class="navbar navbar-expand-lg navbar-light bg-white fixed-top border-bottom">
  <div class="container-fluid">
    <a class="navbar-brand fw-bold" href="${pageContext.request.contextPath}/admin/dashboard">Admin</a>

    <div class="collapse navbar-collapse">
      <ul class="navbar-nav ms-auto">
        <li class="nav-item"><a class="nav-link" href="${pageContext.request.contextPath}/admin/trains">Trains</a></li>
        <li class="nav-item"><a class="nav-link" href="${pageContext.request.contextPath}/admin/schedules">Schedules</a></li>
        <li class="nav-item"><a class="nav-link" href="${pageContext.request.contextPath}/admin/bookings">Bookings</a></li>
        <li class="nav-item"><a class="nav-link" href="${pageContext.request.contextPath}/admin/users">Users</a></li>
        <li class="nav-item"><a class="nav-link text-danger" href="${pageContext.request.contextPath}/logout">Logout</a></li>
      </ul>
    </div>
  </div>
</nav>

<div class="container-fluid">
  <div class="container mt-4">

    <c:if test="${not empty error}">
      <div class="alert alert-danger">${fn:escapeXml(error)}</div>
    </c:if>
    <c:if test="${not empty message}">
      <div class="alert alert-success">${fn:escapeXml(message)}</div>
    </c:if>

    <!-- Header -->
    <div class="d-flex justify-content-between align-items-center mb-3">
      <div>
        <h3 class="mb-0">Dashboard</h3>
        <div class="muted-small">Overview &amp; recent activity</div>
      </div>
      <div>
        <a class="btn btn-outline-primary btn-sm" href="${pageContext.request.contextPath}/admin/trains/new">+ Add Train</a>
        <a class="btn btn-outline-secondary btn-sm" href="${pageContext.request.contextPath}/admin/schedules/new">+ Add Schedule</a>
      </div>
    </div>

    <!-- Stats -->
    <div class="row g-3 mb-4">
      <div class="col-sm-6 col-md-3">
        <div class="stat-card text-center">
          <div class="text-muted-small">Total Users</div>
          <h4 class="mb-0">${totalUsers != null ? totalUsers : 0}</h4>
        </div>
      </div>

      <div class="col-sm-6 col-md-3">
        <div class="stat-card text-center">
          <div class="text-muted-small">Total Trains</div>
          <h4 class="mb-0">${totalTrains != null ? totalTrains : 0}</h4>
        </div>
      </div>

      <div class="col-sm-6 col-md-3">
        <div class="stat-card text-center">
          <div class="text-muted-small">Total Bookings</div>
          <h4 class="mb-0">${totalBookings != null ? totalBookings : 0}</h4>
          <div class="muted-small">Today: ${todayBookings != null ? todayBookings : 0}</div>
        </div>
      </div>

      <div class="col-sm-6 col-md-3">
        <div class="stat-card text-center">
          <div class="text-muted-small">Available Seats (summary)</div>
          <h4 class="mb-0">${availableSeatsSummary != null ? availableSeatsSummary : '—'}</h4>
          <div class="muted-small">Quick metric</div>
        </div>
      </div>
    </div>

    <div class="row">
      <!-- Upcoming schedules -->
      <div class="col-lg-6 mb-4">
        <div class="card shadow-sm">
          <div class="card-header d-flex justify-content-between align-items-center">
            <strong>Upcoming departures</strong>
            <a href="${pageContext.request.contextPath}/admin/schedules" class="small">View all</a>
          </div>
          <div class="card-body p-0">
            <c:if test="${empty upcomingSchedules}">
              <div class="p-3 text-muted">No upcoming schedules found.</div>
            </c:if>

            <c:if test="${not empty upcomingSchedules}">
              <div class="table-responsive">
                <table class="table table-sm mb-0">
                  <thead>
                    <tr>
                      <th>Train</th>
                      <th>Departs</th>
                      <th>Arrives</th>
                      <th class="text-end">Seats</th>
                    </tr>
                  </thead>
                  <tbody>
                    <c:forEach var="s" items="${upcomingSchedules}" varStatus="st">
                      <tr>
                        <td>
                          <strong>${fn:escapeXml(s.trainName)}</strong>
                          <div class="muted-small">${fn:escapeXml(s.trainNumber)}</div>
                        </td>
                        <td>
                          <fmt:formatDate value="${s.departureDatetime}" pattern="yyyy-MM-dd HH:mm"/>
                        </td>
                        <td>
                          <fmt:formatDate value="${s.arrivalDatetime}" pattern="yyyy-MM-dd HH:mm"/>
                        </td>
                        <td class="text-end">${s.availableSeats != null ? s.availableSeats : '-'}</td>
                      </tr>
                    </c:forEach>
                  </tbody>
                </table>
              </div>
            </c:if>
          </div>
        </div>
      </div>

      <!-- Recent bookings -->
      <div class="col-lg-6 mb-4">
        <div class="card shadow-sm">
          <div class="card-header d-flex justify-content-between align-items-center">
            <strong>Recent bookings</strong>
            <a href="${pageContext.request.contextPath}/admin/bookings" class="small">View all</a>
          </div>
          <div class="card-body p-0">
            <c:if test="${empty recentBookings}">
              <div class="p-3 text-muted">No recent bookings.</div>
            </c:if>

            <c:if test="${not empty recentBookings}">
              <div class="table-responsive">
                <table class="table table-sm mb-0">
                  <thead>
                    <tr>
                      <th>PNR</th>
                      <th>Train</th>
                      <th>Route</th>
                      <th>Seats</th>
                      <th class="text-end">Total</th>
                    </tr>
                  </thead>
                  <tbody>
                    <c:forEach var="b" items="${recentBookings}" varStatus="st">
                      <tr>
                        <td class="pnr"><a href="${pageContext.request.contextPath}/admin/bookings/view?id=${b.bookingId}">${fn:escapeXml(b.pnr)}</a></td>
                        <td>
                          ${fn:escapeXml(b.trainName)}<div class="muted-small">${fn:escapeXml(b.trainNumber)}</div>
                        </td>
                        <td>${fn:escapeXml(b.sourceStationCode)} → ${fn:escapeXml(b.destStationCode)}</td>
                        <td>${b.seatsBooked}</td>
                        <td class="text-end">₹ <fmt:formatNumber value="${b.fareTotal}" maxFractionDigits="2"/></td>
                      </tr>
                    </c:forEach>
                  </tbody>
                </table>
              </div>
            </c:if>
          </div>
        </div>
      </div>
    </div>

    <!-- Quick action / admin notes -->
    <div class="row">
      <div class="col-12 mb-4">
        <div class="card shadow-sm">
          <div class="card-body">
            <div class="d-flex justify-content-between align-items-center">
              <div>
                <strong>Quick actions</strong>
                <div class="muted-small">Common admin tasks</div>
              </div>

              <div>
                <a class="btn btn-sm btn-outline-primary" href="${pageContext.request.contextPath}/admin/trains">Manage Trains</a>
                <a class="btn btn-sm btn-outline-secondary" href="${pageContext.request.contextPath}/admin/schedules">Manage Schedules</a>
                <a class="btn btn-sm btn-outline-success" href="${pageContext.request.contextPath}/admin/bookings">Manage Bookings</a>
                <a class="btn btn-sm btn-outline-warning" href="${pageContext.request.contextPath}/admin/users">Manage Users</a>
              </div>
            </div>

            <hr/>

            <div class="muted-small">
              <strong>Notes</strong>
              <ul>
                <li>Data on this dashboard is for demo purposes. Production deployments should include filters, paging and role-based auditability.</li>
                <li>Consider adding charts (e.g., bookings per day) and export CSV for reporting.</li>
              </ul>
            </div>
          </div>
        </div>
      </div>
    </div>

  </div> <!-- container -->
</div> <!-- container-fluid -->

<!-- Bootstrap JS -->
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>
