<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ include file="/WEB-INF/views/admin/header.jsp" %>

<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8"/>
  <title>Manage Schedules | Admin — Rail Ticket Booking</title>
  <meta name="viewport" content="width=device-width, initial-scale=1">

  <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/css/bootstrap.min.css" rel="stylesheet"/>

  <style>
    body { background: #f8f9fa; padding-top:72px; }
    .container { max-width: 1200px; }
    .muted-small { font-size:.9rem; color:#6c757d; }
    .table thead th { vertical-align: middle; }
    .nowrap { white-space: nowrap; }
    .actions .btn { margin-left: .25rem; }
  </style>
</head>
<body>

<nav class="navbar navbar-expand-lg navbar-light bg-white fixed-top border-bottom">
  <div class="container">
    <a class="navbar-brand" href="${pageContext.request.contextPath}/admin/dashboard">Admin</a>
    <div class="ms-auto">
      <a class="btn btn-outline-primary btn-sm" href="${pageContext.request.contextPath}/admin/schedules/new">+ Add Schedule</a>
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

  <div class="card shadow-sm">
    <div class="card-header d-flex justify-content-between align-items-center">
      <strong>Manage Schedules</strong>

      <div class="d-flex align-items-center">
        <form class="me-2" method="get" action="${pageContext.request.contextPath}/admin/schedules">
          <div class="input-group input-group-sm">
            <input type="search" name="q" class="form-control" placeholder="Search by train, number or date" value="${fn:escapeXml(param.q)}"/>
            <button class="btn btn-outline-secondary" type="submit">Search</button>
          </div>
        </form>

        <a class="btn btn-outline-secondary btn-sm me-2" href="${pageContext.request.contextPath}/admin/schedules?export=csv${param.q != null ? '&q=' + fn:escapeXml(param.q) : ''}">Export CSV</a>
        <a class="btn btn-outline-secondary btn-sm" href="${pageContext.request.contextPath}/admin/schedules?refresh=1">Refresh</a>
      </div>
    </div>

    <div class="card-body p-0">
      <c:if test="${empty schedules}">
        <div class="p-3 text-center text-muted">No schedules found. <a href="${pageContext.request.contextPath}/admin/schedules/new">Create one</a>.</div>
      </c:if>

      <c:if test="${not empty schedules}">
        <div class="table-responsive">
          <table class="table table-hover table-sm mb-0">
            <thead class="table-light">
              <tr>
                <th style="width:1%">#</th>
                <th style="width:18%">Train</th>
                <th style="width:14%">Travel Date</th>
                <th style="width:16%">Departure</th>
                <th style="width:16%">Arrival</th>
                <th style="width:8%" class="text-end">Seats</th>
                <th style="width:10%" class="text-end">Fare (₹)</th>
                <th style="width:9%">Status</th>
                <th style="width:8%" class="text-end">Actions</th>
              </tr>
            </thead>
            <tbody>
              <c:forEach var="s" items="${schedules}" varStatus="st">
                <tr>
                  <td>${st.count}</td>

                  <td>
                    <div><strong>${fn:escapeXml(s.trainName)}</strong></div>
                    <div class="muted-small">${fn:escapeXml(s.trainNumber)}</div>
                  </td>

                  <td class="nowrap">
                    <fmt:formatDate value="${s.travelDate}" pattern="yyyy-MM-dd"/>
                  </td>

                  <td class="nowrap">
                    <c:choose>
                      <c:when test="${not empty s.departureDatetime}">
                        <fmt:formatDate value="${s.departureDatetime}" pattern="yyyy-MM-dd HH:mm"/>
                      </c:when>
                      <c:otherwise>
                        <span class="text-muted">--</span>
                      </c:otherwise>
                    </c:choose>
                  </td>

                  <td class="nowrap">
                    <c:choose>
                      <c:when test="${not empty s.arrivalDatetime}">
                        <fmt:formatDate value="${s.arrivalDatetime}" pattern="yyyy-MM-dd HH:mm"/>
                      </c:when>
                      <c:otherwise>
                        <span class="text-muted">--</span>
                      </c:otherwise>
                    </c:choose>
                  </td>

                  <td class="text-end">${s.availableSeats}</td>

                  <td class="text-end">
                    <fmt:formatNumber value="${s.seatFare}" type="number" maxFractionDigits="2"/>
                  </td>

                  <td>
                    <c:choose>
                      <c:when test="${s.status == 'SCHEDULED'}">
                        <span class="badge bg-success">SCHEDULED</span>
                      </c:when>
                      <c:when test="${s.status == 'CANCELLED'}">
                        <span class="badge bg-danger">CANCELLED</span>
                      </c:when>
                      <c:when test="${s.status == 'COMPLETED'}">
                        <span class="badge bg-secondary">COMPLETED</span>
                      </c:when>
                      <c:otherwise>
                        <span class="badge bg-light text-dark">${fn:escapeXml(s.status)}</span>
                      </c:otherwise>
                    </c:choose>
                  </td>

                  <td class="text-end actions">
                    <a class="btn btn-sm btn-outline-secondary" href="${pageContext.request.contextPath}/admin/schedules/edit?id=${s.scheduleId}">Edit</a>

                    <form action="${pageContext.request.contextPath}/admin/schedules/delete" method="post" style="display:inline;"
                          onsubmit="return confirm('Delete schedule for ${fn:escapeXml(s.trainName)} on ${fn:escapeXml(new java.text.SimpleDateFormat(\"yyyy-MM-dd\").format(s.travelDate))}? This cannot be undone.');">
                      <input type="hidden" name="scheduleId" value="${s.scheduleId}" />
                      <button type="submit" class="btn btn-sm btn-outline-danger">Delete</button>
                    </form>
                  </td>
                </tr>
              </c:forEach>
            </tbody>
          </table>
        </div>

        <!-- Pagination -->
        <c:if test="${not empty page && not empty totalPages}">
          <nav class="p-3">
            <ul class="pagination justify-content-center mb-0">
              <li class="page-item ${page <= 1 ? 'disabled' : ''}">
                <a class="page-link" href="${pageContext.request.contextPath}/admin/schedules?page=${page - 1}&q=${fn:escapeXml(param.q)}">Previous</a>
              </li>

              <c:forEach begin="1" end="${totalPages}" var="p">
                <li class="page-item ${p == page ? 'active' : ''}">
                  <a class="page-link" href="${pageContext.request.contextPath}/admin/schedules?page=${p}&q=${fn:escapeXml(param.q)}">${p}</a>
                </li>
              </c:forEach>

              <li class="page-item ${page >= totalPages ? 'disabled' : ''}">
                <a class="page-link" href="${pageContext.request.contextPath}/admin/schedules?page=${page + 1}&q=${fn:escapeXml(param.q)}">Next</a>
              </li>
            </ul>
          </nav>
        </c:if>

      </c:if>
    </div>
  </div>
</div>

<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>
