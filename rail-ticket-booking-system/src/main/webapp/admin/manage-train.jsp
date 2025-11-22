<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ include file="/WEB-INF/views/admin/header.jsp" %>

<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8"/>
  <title>Manage Trains | Admin — Rail Ticket Booking</title>
  <meta name="viewport" content="width=device-width, initial-scale=1">

  <!-- Bootstrap CSS -->
  <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/css/bootstrap.min.css" rel="stylesheet"/>

  <style>
    body { background: #f8f9fa; padding-top:72px; }
    .container { max-width: 1100px; }
    .muted-small { font-size:.9rem; color:#6c757d; }
    .table thead th { vertical-align: middle; }
    .truncate { max-width: 300px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    .actions .btn { margin-left: .25rem; }
  </style>
</head>
<body>

<nav class="navbar navbar-expand-lg navbar-light bg-white fixed-top border-bottom">
  <div class="container">
    <a class="navbar-brand" href="${pageContext.request.contextPath}/admin/dashboard">Admin</a>

    <div class="ms-auto">
      <a class="btn btn-outline-primary btn-sm" href="${pageContext.request.contextPath}/admin/trains/new">+ Add Train</a>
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
      <strong>Manage Trains</strong>
      <div class="d-flex align-items-center">
        <form class="me-2" method="get" action="${pageContext.request.contextPath}/admin/trains">
          <div class="input-group input-group-sm">
            <input type="search" name="q" class="form-control" placeholder="Search by name/number" value="${fn:escapeXml(param.q)}"/>
            <button class="btn btn-outline-secondary" type="submit">Search</button>
          </div>
        </form>
        <a class="btn btn-outline-secondary btn-sm" href="${pageContext.request.contextPath}/admin/trains?export=csv">Export CSV</a>
      </div>
    </div>

    <div class="card-body p-0">
      <c:if test="${empty trains}">
        <div class="p-3 text-center text-muted">No trains found. <a href="${pageContext.request.contextPath}/admin/trains/new">Create one</a>.</div>
      </c:if>

      <c:if test="${not empty trains}">
        <div class="table-responsive">
          <table class="table table-striped table-hover mb-0">
            <thead class="table-light">
              <tr>
                <th style="width:1%">#</th>
                <th style="width:12%">Train No.</th>
                <th style="width:28%">Name</th>
                <th style="width:10%">Type</th>
                <th style="width:10%" class="text-end">Seats</th>
                <th style="width:12%" class="text-end">Fare (₹)</th>
                <th style="width:18%">Created</th>
                <th style="width:9%" class="text-end">Actions</th>
              </tr>
            </thead>
            <tbody>
              <c:forEach var="t" items="${trains}" varStatus="st">
                <tr>
                  <td>${st.count}</td>
                  <td><strong>${fn:escapeXml(t.trainNumber)}</strong></td>
                  <td>
                    <div><strong>${fn:escapeXml(t.name)}</strong></div>
                    <div class="truncate muted-small">${fn:escapeXml(t.description)}</div>
                  </td>
                  <td>${fn:escapeXml(t.type)}</td>
                  <td class="text-end">${t.totalSeats}</td>
                  <td class="text-end"> 
                    <fmt:formatNumber value="${t.seatFare}" type="number" maxFractionDigits="2"/>
                  </td>
                  <td>
                    <fmt:formatDate value="${t.createdAt}" pattern="yyyy-MM-dd HH:mm"/>
                  </td>
                  <td class="text-end actions">
                    <a class="btn btn-sm btn-outline-secondary" href="${pageContext.request.contextPath}/admin/trains/edit?id=${t.trainId}">Edit</a>

                    <form action="${pageContext.request.contextPath}/admin/trains/delete" method="post" style="display:inline;"
                          onsubmit="return confirm('Delete train ${fn:escapeXml(t.name)} (number ${fn:escapeXml(t.trainNumber)})? This cannot be undone.');">
                      <input type="hidden" name="trainId" value="${t.trainId}" />
                      <button type="submit" class="btn btn-sm btn-outline-danger">Delete</button>
                    </form>
                  </td>
                </tr>
              </c:forEach>
            </tbody>
          </table>
        </div>

        <!-- Pagination (if provided) -->
        <c:if test="${not empty page && not empty totalPages}">
          <nav class="p-3">
            <ul class="pagination justify-content-center mb-0">
              <li class="page-item ${page <= 1 ? 'disabled' : ''}">
                <a class="page-link" href="${pageContext.request.contextPath}/admin/trains?page=${page - 1}&q=${fn:escapeXml(param.q)}">Previous</a>
              </li>

              <c:forEach begin="1" end="${totalPages}" var="p">
                <li class="page-item ${p == page ? 'active' : ''}">
                  <a class="page-link" href="${pageContext.request.contextPath}/admin/trains?page=${p}&q=${fn:escapeXml(param.q)}">${p}</a>
                </li>
              </c:forEach>

              <li class="page-item ${page >= totalPages ? 'disabled' : ''}">
                <a class="page-link" href="${pageContext.request.contextPath}/admin/trains?page=${page + 1}&q=${fn:escapeXml(param.q)}">Next</a>
              </li>
            </ul>
          </nav>
        </c:if>
      </c:if>
    </div>
  </div>
</div>

<!-- Optional small script to disable delete button while submitting -->
<script>
  document.addEventListener('submit', function(e){
    const f = e.target;
    if(f && f.action && f.action.endsWith('/admin/trains/delete')) {
      const btn = f.querySelector('button[type="submit"]');
      if(btn) {
        btn.disabled = true;
        btn.innerText = 'Deleting...';
      }
    }
  }, true);
</script>

<!-- Bootstrap JS -->
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>
