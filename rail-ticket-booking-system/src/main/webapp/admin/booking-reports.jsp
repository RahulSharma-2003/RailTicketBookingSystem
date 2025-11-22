<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ include file="/WEB-INF/views/admin/header.jsp" %>

<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8"/>
  <title>Booking Reports | Admin — Rail Ticket Booking</title>
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/css/bootstrap.min.css" rel="stylesheet"/>
  <style>
    body { background: #f8f9fa; padding-top:72px; }
    .container { max-width: 1200px; }
    .muted-small { font-size:.9rem; color:#6c757d; }
    .table-sm td, .table-sm th { vertical-align: middle; }
    .pnr { font-family: monospace; letter-spacing: 1px; }
  </style>
</head>
<body>

<nav class="navbar navbar-expand-lg navbar-light bg-white fixed-top border-bottom">
  <div class="container">
    <a class="navbar-brand" href="${pageContext.request.contextPath}/admin/dashboard">Admin</a>
    <div class="ms-auto">
      <a class="btn btn-outline-secondary btn-sm" href="${pageContext.request.contextPath}/admin/bookings">Manage Bookings</a>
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

  <div class="card shadow-sm mb-3">
    <div class="card-body">
      <form method="get" action="${pageContext.request.contextPath}/admin/reports/bookings" class="row g-2 align-items-end">

        <div class="col-auto">
          <label class="form-label small mb-0">From</label>
          <input type="date" name="from" class="form-control form-control-sm" value="${fn:escapeXml(param.from)}" />
        </div>

        <div class="col-auto">
          <label class="form-label small mb-0">To</label>
          <input type="date" name="to" class="form-control form-control-sm" value="${fn:escapeXml(param.to)}" />
        </div>

        <div class="col-auto">
          <label class="form-label small mb-0">Train</label>
          <select name="trainId" class="form-select form-select-sm">
            <option value="">All trains</option>
            <c:forEach var="t" items="${trains}">
              <option value="${t.trainId}" ${param.trainId != null && param.trainId == t.trainId ? 'selected' : ''}>
                ${fn:escapeXml(t.trainNumber)} — ${fn:escapeXml(t.name)}
              </option>
            </c:forEach>
          </select>
        </div>

        <div class="col-auto">
          <label class="form-label small mb-0">Status</label>
          <select name="status" class="form-select form-select-sm">
            <option value="">Any</option>
            <option value="CONFIRMED" ${param.status == 'CONFIRMED' ? 'selected' : ''}>CONFIRMED</option>
            <option value="CANCELLED" ${param.status == 'CANCELLED' ? 'selected' : ''}>CANCELLED</option>
            <option value="REFUNDED" ${param.status == 'REFUNDED' ? 'selected' : ''}>REFUNDED</option>
            <option value="FAILED" ${param.status == 'FAILED' ? 'selected' : ''}>FAILED</option>
          </select>
        </div>

        <div class="col-auto">
          <label class="form-label small mb-0">User email</label>
          <input type="search" name="email" class="form-control form-control-sm" placeholder="user@example.com" value="${fn:escapeXml(param.email)}" />
        </div>

        <div class="col-auto">
          <label class="form-label small mb-0">Rows</label>
          <select name="pageSize" class="form-select form-select-sm">
            <option value="10" ${param.pageSize == '10' ? 'selected' : ''}>10</option>
            <option value="25" ${param.pageSize == '25' ? 'selected' : ''}>25</option>
            <option value="50" ${param.pageSize == '50' ? 'selected' : ''}>50</option>
            <option value="100" ${param.pageSize == '100' ? 'selected' : ''}>100</option>
          </select>
        </div>

        <div class="col-auto">
          <button type="submit" class="btn btn-primary btn-sm">Filter</button>
          <a class="btn btn-outline-secondary btn-sm" href="${pageContext.request.contextPath}/admin/reports/bookings">Reset</a>
        </div>

        <div class="col text-end">
          <c:url var="csvUrl" value="/admin/reports/bookings">
            <c:param name="export" value="csv" />
            <c:if test="${not empty param.from}"><c:param name="from" value="${param.from}" /></c:if>
            <c:if test="${not empty param.to}"><c:param name="to" value="${param.to}" /></c:if>
            <c:if test="${not empty param.trainId}"><c:param name="trainId" value="${param.trainId}" /></c:if>
            <c:if test="${not empty param.status}"><c:param name="status" value="${param.status}" /></c:if>
            <c:if test="${not empty param.email}"><c:param name="email" value="${param.email}" /></c:if>
          </c:url>
          <a class="btn btn-outline-success btn-sm" href="${pageContext.request.contextPath}${csvUrl}">Export CSV</a>
        </div>

      </form>
    </div>
  </div>

  <div class="card shadow-sm">
    <div class="card-body p-0">
      <div class="p-3 border-bottom d-flex justify-content-between align-items-center">
        <div>
          <strong>Booking reports</strong>
          <div class="muted-small">Results: ${totalBookings != null ? totalBookings : (reports != null ? fn:length(reports) : 0)}</div>
        </div>
        <div class="text-end">
          <div class="muted-small">Total revenue: ₹ <fmt:formatNumber value="${totalRevenue != null ? totalRevenue : 0}" maxFractionDigits="2"/></div>
        </div>
      </div>

      <div class="table-responsive">
        <table class="table table-sm table-hover mb-0">
          <thead class="table-light">
            <tr>
              <th>#</th>
              <th>PNR</th>
              <th>User</th>
              <th>Train</th>
              <th>Travel Date</th>
              <th>Route</th>
              <th class="text-end">Seats</th>
              <th class="text-end">Total (₹)</th>
              <th>Status</th>
              <th>Payment</th>
              <th class="text-end">Booked At</th>
            </tr>
          </thead>
          <tbody>
            <c:choose>
              <c:when test="${empty reports}">
                <tr>
                  <td colspan="11" class="text-center text-muted py-4">No bookings found for the selected filters.</td>
                </tr>
              </c:when>

              <c:otherwise>
                <c:forEach var="r" items="${reports}" varStatus="st">
                  <tr>
                    <td>${st.index + 1}</td>
                    <td class="pnr"><a href="${pageContext.request.contextPath}/admin/bookings/view?id=${r.bookingId}">${fn:escapeXml(r.pnr)}</a></td>
                    <td>
                      <div><strong>${fn:escapeXml(r.userName)}</strong></div>
                      <div class="muted-small">${fn:escapeXml(r.userEmail)}</div>
                    </td>
                    <td>
                      <div><strong>${fn:escapeXml(r.trainName)}</strong></div>
                      <div class="muted-small">${fn:escapeXml(r.trainNumber)}</div>
                    </td>
                    <td class="nowrap">
                      <fmt:formatDate value="${r.travelDate}" pattern="yyyy-MM-dd"/>
                    </td>
                    <td>${fn:escapeXml(r.sourceStationCode)} → ${fn:escapeXml(r.destStationCode)}</td>
                    <td class="text-end">${r.seatsBooked}</td>
                    <td class="text-end"><fmt:formatNumber value="${r.fareTotal}" type="number" maxFractionDigits="2"/></td>
                    <td>
                      <c:choose>
                        <c:when test="${r.bookingStatus == 'CONFIRMED'}"><span class="badge bg-success">CONFIRMED</span></c:when>
                        <c:when test="${r.bookingStatus == 'CANCELLED'}"><span class="badge bg-danger">CANCELLED</span></c:when>
                        <c:when test="${r.bookingStatus == 'REFUNDED'}"><span class="badge bg-warning text-dark">REFUNDED</span></c:when>
                        <c:otherwise><span class="badge bg-secondary">${fn:escapeXml(r.bookingStatus)}</span></c:otherwise>
                      </c:choose>
                    </td>
                    <td>${fn:escapeXml(r.paymentStatus)}</td>
                    <td class="text-end nowrap"><fmt:formatDate value="${r.bookedAt}" pattern="yyyy-MM-dd HH:mm"/></td>
                  </tr>
                </c:forEach>
              </c:otherwise>
            </c:choose>
          </tbody>
        </table>
      </div>

      <!-- Pagination (if provided) -->
      <c:if test="${not empty page && not empty totalPages}">
        <nav class="p-3">
          <ul class="pagination justify-content-center mb-0">
            <li class="page-item ${page <= 1 ? 'disabled' : ''}">
              <a class="page-link" href="${pageContext.request.contextPath}/admin/reports/bookings?page=${page - 1}&pageSize=${pageSize}&from=${param.from}&to=${param.to}&trainId=${param.trainId}&status=${param.status}&email=${param.email}">Previous</a>
            </li>

            <c:forEach begin="1" end="${totalPages}" var="p">
              <li class="page-item ${p == page ? 'active' : ''}">
                <a class="page-link" href="${pageContext.request.contextPath}/admin/reports/bookings?page=${p}&pageSize=${pageSize}&from=${param.from}&to=${param.to}&trainId=${param.trainId}&status=${param.status}&email=${param.email}">${p}</a>
              </li>
            </c:forEach>

            <li class="page-item ${page >= totalPages ? 'disabled' : ''}">
              <a class="page-link" href="${pageContext.request.contextPath}/admin/reports/bookings?page=${page + 1}&pageSize=${pageSize}&from=${param.from}&to=${param.to}&trainId=${param.trainId}&status=${param.status}&email=${param.email}">Next</a>
            </li>
          </ul>
        </nav>
      </c:if>

    </div>
  </div>
</div>

<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>
