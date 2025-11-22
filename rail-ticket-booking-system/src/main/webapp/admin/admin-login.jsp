<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ include file="/WEB-INF/views/admin/header.jsp" %>

<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8"/>
  <title>Admin Login | Rail Ticket Booking - Admin</title>
  <meta name="viewport" content="width=device-width, initial-scale=1">

  <!-- Bootstrap CSS -->
  <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/css/bootstrap.min.css" rel="stylesheet"/>

  <style>
    body { background: #f4f6f8; }
    .login-box {
      max-width: 420px;
      margin: 6rem auto;
      background: #fff;
      padding: 2.2rem;
      border-radius: 10px;
      box-shadow: 0 8px 30px rgba(15, 15, 15, 0.06);
    }
    .form-control { padding: 0.7rem; }
    .btn-primary { padding: 0.65rem 1rem; }
    .small-note { font-size: .9rem; color: #6c757d; }
    .brand { font-weight: 700; letter-spacing: .4px; }
  </style>
</head>
<body>

<div class="container">
  <div class="login-box">

    <div class="text-center mb-3">
      <div class="brand">Rail Ticket Booking — Admin</div>
      <small class="small-note">Administrator sign-in</small>
    </div>

    <!-- Global error / success messages set by servlet -->
    <c:if test="${not empty error}">
      <div class="alert alert-danger">${error}</div>
    </c:if>

    <c:if test="${not empty success}">
      <div class="alert alert-success">${success}</div>
    </c:if>

    <form action="${pageContext.request.contextPath}/admin/login" method="post" novalidate>
      <div class="mb-3">
        <label class="form-label">Username</label>
        <input type="text" name="username" class="form-control" required maxlength="100"
               placeholder="admin username" value="${fn:escapeXml(param.username)}">
      </div>

      <div class="mb-3">
        <label class="form-label">Password</label>
        <input type="password" name="password" class="form-control" required placeholder="Password">
      </div>

      <div class="d-flex justify-content-between align-items-center mb-3">
        <div class="form-check">
          <input class="form-check-input" type="checkbox" name="remember" id="remember">
          <label class="form-check-label small-note" for="remember">Remember me</label>
        </div>
        <div>
          <a class="small-note" href="${pageContext.request.contextPath}/">Back to site</a>
        </div>
      </div>

      <div class="d-grid">
        <button type="submit" class="btn btn-primary">Sign in</button>
      </div>

      <div class="text-center mt-3 small-note">
        For demo purposes, admin credentials are stored in the DB. Use a secure password in production.
      </div>
    </form>
  </div>
</div>

<!-- Bootstrap JS -->
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>
