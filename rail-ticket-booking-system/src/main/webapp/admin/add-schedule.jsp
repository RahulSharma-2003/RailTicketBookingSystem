<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ include file="/WEB-INF/views/admin/header.jsp" %>

<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8"/>
  <title>Add Schedule | Admin — Rail Ticket Booking</title>
  <meta name="viewport" content="width=device-width, initial-scale=1">

  <!-- Bootstrap CSS -->
  <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/css/bootstrap.min.css" rel="stylesheet"/>

  <style>
    body { background: #f8f9fa; padding-top:72px; }
    .container { max-width: 900px; }
    .card { border-radius: 10px; box-shadow: 0 8px 30px rgba(0,0,0,0.04); }
    .muted-small { font-size:.9rem; color:#6c757d; }
    .form-help { font-size:.85rem; color:#6c757d; }
  </style>
</head>
<body>

<nav class="navbar navbar-expand-lg navbar-light bg-white fixed-top border-bottom">
  <div class="container">
    <a class="navbar-brand" href="${pageContext.request.contextPath}/admin/dashboard">Admin</a>
    <div class="ms-auto">
      <a class="btn btn-outline-secondary btn-sm" href="${pageContext.request.contextPath}/admin/schedules">Back to Schedules</a>
    </div>
  </div>
</nav>

<div class="container mt-4">

  <c:if test="${not empty error}">
    <div class="alert alert-danger">${fn:escapeXml(error)}</div>
  </c:if>
  <c:if test="${not empty message}">
    <div class="alert alert-success">${fn:escapeXml(message)}</div>
  </c:if>

  <div class="card p-4">
    <h4 class="mb-3">Create Schedule / Run</h4>
    <p class="muted-small mb-3">Create a scheduled run for a train on a specific date. Fields marked <span class="text-danger">*</span> are required.</p>

    <form action="${pageContext.request.contextPath}/admin/schedules" method="post" novalidate>
      <!-- CSRF token placeholder -->
      <!-- <input type="hidden" name="_csrf" value="${sessionScope.csrfToken}" /> -->

      <div class="row g-3">

        <div class="col-md-6">
          <label class="form-label">Train <span class="text-danger">*</span></label>
          <select name="trainId" class="form-select" required>
            <option value="">-- select train --</option>
            <c:forEach var="t" items="${trains}">
              <c:set var="selected" value="${param.trainId != null && param.trainId == t.trainId ? 'selected' : ''}" />
              <option value="${t.trainId}" ${selected}>
                ${fn:escapeXml(t.trainNumber)} — ${fn:escapeXml(t.name)}
              </option>
            </c:forEach>
          </select>
          <div class="form-help">Choose the train for which you want to create a schedule.</div>
        </div>

        <div class="col-md-3">
          <label class="form-label">Travel date <span class="text-danger">*</span></label>
          <input type="date" name="travelDate" class="form-control" required
                 value="${fn:escapeXml(param.travelDate)}" />
          <div class="form-help">Date of journey (YYYY-MM-DD)</div>
        </div>

        <div class="col-md-3">
          <label class="form-label">Status</label>
          <select name="status" class="form-select">
            <option value="SCHEDULED" ${param.status == 'SCHEDULED' ? 'selected' : ''}>SCHEDULED</option>
            <option value="CANCELLED" ${param.status == 'CANCELLED' ? 'selected' : ''}>CANCELLED</option>
            <option value="COMPLETED" ${param.status == 'COMPLETED' ? 'selected' : ''}>COMPLETED</option>
          </select>
        </div>

        <div class="col-md-6">
          <label class="form-label">Departure (datetime)</label>
          <!-- HTML5 datetime-local expects "YYYY-MM-DDTHH:mm" -->
          <input type="datetime-local" name="departureDatetime" class="form-control"
                 value="${fn:escapeXml(param.departureDatetime)}" />
          <div class="form-help">Optional full departure timestamp (local). If left blank, app can build from travelDate + route time.</div>
        </div>

        <div class="col-md-6">
          <label class="form-label">Arrival (datetime)</label>
          <input type="datetime-local" name="arrivalDatetime" class="form-control"
                 value="${fn:escapeXml(param.arrivalDatetime)}" />
          <div class="form-help">Optional full arrival timestamp (local).</div>
        </div>

        <div class="col-md-4">
          <label class="form-label">Available seats <span class="text-danger">*</span></label>
          <input type="number" name="availableSeats" class="form-control" required min="0" step="1"
                 value="${fn:escapeXml(param.availableSeats != null ? param.availableSeats : '')}" />
          <div class="form-help">Initial available seats for this run. Decremented transactionally when bookings are made.</div>
        </div>

        <div class="col-md-4">
          <label class="form-label">Fare per seat (₹)</label>
          <input type="number" name="seatFare" class="form-control" min="0" step="0.01"
                 value="${fn:escapeXml(param.seatFare)}" />
          <div class="form-help">Optional override fare for this schedule. If blank, train's default fare is used.</div>
        </div>

        <div class="col-md-4">
          <label class="form-label">Notes / Remarks</label>
          <input type="text" name="remarks" class="form-control" maxlength="500"
                 value="${fn:escapeXml(param.remarks)}" placeholder="Optional notes (e.g., 'holiday special')" />
        </div>

        <div class="col-12 text-end mt-2">
          <a class="btn btn-outline-secondary" href="${pageContext.request.contextPath}/admin/schedules">Cancel</a>
          <button type="submit" class="btn btn-primary">Create schedule</button>
        </div>
      </div>
    </form>
  </div>

  <div class="mt-3 muted-small">
    <strong>Tips</strong>
    <ul>
      <li>If you don't set full datetimes, ensure your route entries contain departure/arrival times so the application can compute expected times.</li>
      <li>On creation, the application should initialize `available_seats` typically from the train's `total_seats` value unless you explicitly set it here.</li>
      <li>Consider validating that the same train does not already have a schedule for the selected travel date (DB UNIQUE constraint exists).</li>
    </ul>
  </div>
</div>

<!-- Bootstrap JS -->
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>
