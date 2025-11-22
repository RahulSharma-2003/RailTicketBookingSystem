<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ include file="/WEB-INF/views/admin/header.jsp" %>

<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8"/>
  <title>Add Train | Admin — Rail Ticket Booking</title>
  <meta name="viewport" content="width=device-width, initial-scale=1">

  <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/css/bootstrap.min.css" rel="stylesheet"/>

  <style>
    body { background: #f8f9fa; padding-top:72px; }
    .container { max-width: 900px; }
    .card { border-radius: 10px; box-shadow: 0 8px 30px rgba(0,0,0,0.04); }
    .muted-small { font-size:.9rem; color:#6c757d; }
    .form-help { font-size: .85rem; color: #6c757d; }
  </style>
</head>
<body>

<nav class="navbar navbar-expand-lg navbar-light bg-white fixed-top border-bottom">
  <div class="container">
    <a class="navbar-brand" href="${pageContext.request.contextPath}/admin/dashboard">Admin</a>
    <div class="ms-auto">
      <a class="btn btn-outline-secondary btn-sm" href="${pageContext.request.contextPath}/admin/trains">Back to Trains</a>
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
    <h4 class="mb-3">Add / Create Train</h4>
    <p class="muted-small mb-3">Create a new train entry. Fields marked <span class="text-danger">*</span> are required.</p>

    <form action="${pageContext.request.contextPath}/admin/trains" method="post" novalidate>
      <!-- CSRF token placeholder (optional) -->
      <!-- <input type="hidden" name="_csrf" value="${sessionScope.csrfToken}" /> -->

      <div class="row g-3">
        <div class="col-md-4">
          <label class="form-label">Train number <span class="text-danger">*</span></label>
          <input type="text" name="trainNumber" class="form-control" required maxlength="32"
                 value="${fn:escapeXml(param.trainNumber)}" placeholder="e.g. 12345 / EXP001">
          <div class="form-help">Unique train identifier (alphanumeric).</div>
        </div>

        <div class="col-md-8">
          <label class="form-label">Train name <span class="text-danger">*</span></label>
          <input type="text" name="name" class="form-control" required maxlength="200"
                 value="${fn:escapeXml(param.name)}" placeholder="e.g. Intercity Express">
        </div>

        <div class="col-md-4">
          <label class="form-label">Class / Type</label>
          <input type="text" name="type" class="form-control" maxlength="64"
                 value="${fn:escapeXml(param.type)}" placeholder="e.g. Express / Passenger">
          <div class="form-help">Optional descriptive type</div>
        </div>

        <div class="col-md-4">
          <label class="form-label">Seats (capacity) <span class="text-danger">*</span></label>
          <input type="number" name="totalSeats" class="form-control" required min="1" step="1"
                 value="${fn:escapeXml(param.totalSeats)}" placeholder="e.g. 300">
        </div>

        <div class="col-md-4">
          <label class="form-label">Default fare per seat (₹) <span class="text-danger">*</span></label>
          <input type="number" name="seatFare" class="form-control" required min="0" step="0.01"
                 value="${fn:escapeXml(param.seatFare)}" placeholder="e.g. 350.00">
        </div>

        <div class="col-12">
          <label class="form-label">Description / Notes</label>
          <textarea name="description" rows="4" class="form-control" maxlength="2000" placeholder="Optional description">${fn:escapeXml(param.description)}</textarea>
          <div class="form-help">Optional extra information: coach layout, amenities, route highlights, etc.</div>
        </div>

        <div class="col-12">
          <label class="form-label">Default route & stations (optional)</label>
          <input type="text" name="defaultRoute" class="form-control" maxlength="1000"
                 value="${fn:escapeXml(param.defaultRoute)}" placeholder="Comma-separated station codes: DEL, AGC, LKO">
          <div class="form-help">If provided, you can import or map stations to create a basic route. Format: comma-separated station codes.</div>
        </div>

        <div class="col-12 text-end mt-2">
          <a class="btn btn-outline-secondary" href="${pageContext.request.contextPath}/admin/trains">Cancel</a>
          <button type="submit" class="btn btn-primary">Create train</button>
        </div>
      </div>
    </form>
  </div>

  <div class="mt-3 muted-small">
    <strong>Tips</strong>
    <ul>
      <li>Train number should be unique. The backend will validate and return an error if it already exists.</li>
      <li>Use the "Default route" only for quick seed data; real route creation is usually handled via the schedules/routes admin pages.</li>
    </ul>
  </div>
</div>

<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>
