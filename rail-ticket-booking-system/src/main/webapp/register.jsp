<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <title>Register | Rail Ticket Booking System</title>
    <meta name="viewport" content="width=device-width, initial-scale=1">

    <!-- Bootstrap 5 -->
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/css/bootstrap.min.css"
          rel="stylesheet"/>

    <style>
        body { background: #f8f9fa; }
        .register-box {
            max-width: 520px;
            margin: 4.5rem auto;
            padding: 2.2rem;
            background: #fff;
            border-radius: 12px;
            box-shadow: 0 6px 28px rgba(0,0,0,0.06);
        }
        .form-control { padding: 0.75rem; }
        .btn-primary { padding: 0.7rem; font-weight: 500; }
        .small-note { font-size: 0.85rem; color: #6c757d; }
    </style>
</head>
<body>

<div class="container">
    <div class="register-box">

        <h2 class="text-center mb-3">Create an account</h2>
        <p class="text-center small-note mb-4">Register to book trains, view your bookings and manage payments.</p>

        <!-- Global error/success messages set by servlet -->
        <c:if test="${not empty error}">
            <div class="alert alert-danger">${error}</div>
        </c:if>

        <c:if test="${not empty success}">
            <div class="alert alert-success">${success}</div>
        </c:if>

        <!-- Field-level errors: optional map passed by servlet as 'fieldErrors' -->
        <c:set var="fe" value="${requestScope.fieldErrors}" />

        <form action="${pageContext.request.contextPath}/register" method="post" id="registerForm" novalidate>
            <div class="mb-3">
                <label class="form-label">Full name</label>
                <input type="text" name="name" class="form-control"
                       placeholder="Your full name"
                       required maxlength="100"
                       value="${fn:escapeXml(param.name)}">
                <c:if test="${fe != null && fe['name'] != null}">
                    <div class="form-text text-danger">${fe['name']}</div>
                </c:if>
            </div>

            <div class="mb-3">
                <label class="form-label">Email</label>
                <input type="email" name="email" class="form-control"
                       placeholder="you@example.com" required maxlength="254"
                       value="${fn:escapeXml(param.email)}">
                <c:if test="${fe != null && fe['email'] != null}">
                    <div class="form-text text-danger">${fe['email']}</div>
                </c:if>
            </div>

            <div class="mb-3">
                <label class="form-label">Phone</label>
                <input type="tel" name="phone" class="form-control"
                       placeholder="+919812345678" maxlength="20"
                       value="${fn:escapeXml(param.phone)}">
                <c:if test="${fe != null && fe['phone'] != null}">
                    <div class="form-text text-danger">${fe['phone']}</div>
                </c:if>
            </div>

            <div class="mb-3">
                <label class="form-label">Password</label>
                <input type="password" name="password" id="password" class="form-control"
                       placeholder="Create a secure password" required minlength="8">
                <div id="pwHelp" class="form-text small-note">At least 8 characters, include letters and digits.</div>
                <c:if test="${fe != null && fe['password'] != null}">
                    <div class="form-text text-danger">${fe['password']}</div>
                </c:if>
            </div>

            <div class="mb-3">
                <label class="form-label">Confirm Password</label>
                <input type="password" name="confirmPassword" id="confirmPassword" class="form-control"
                       placeholder="Repeat your password" required minlength="8">
                <div id="confirmHelp" class="form-text text-danger" style="display:none;">Passwords do not match.</div>
            </div>

            <div class="d-grid mb-2">
                <button type="submit" class="btn btn-primary" id="registerBtn">Create account</button>
            </div>

            <div class="text-center">
                <small>Already have an account? <a href="${pageContext.request.contextPath}/login">Login</a></small>
            </div>
        </form>
    </div>
</div>

<!-- Simple client-side check: password match and disable submit until matched -->
<script>
    (function () {
        const form = document.getElementById('registerForm');
        const pw = document.getElementById('password');
        const cpw = document.getElementById('confirmPassword');
        const confirmHelp = document.getElementById('confirmHelp');
        const btn = document.getElementById('registerBtn');

        function checkMatch() {
            // Show message only when both fields have value
            if (pw.value && cpw.value) {
                if (pw.value !== cpw.value) {
                    confirmHelp.style.display = 'block';
                    btn.disabled = true;
                } else {
                    confirmHelp.style.display = 'none';
                    btn.disabled = false;
                }
            } else {
                confirmHelp.style.display = 'none';
                btn.disabled = false;
            }
        }

        pw.addEventListener('input', checkMatch);
        cpw.addEventListener('input', checkMatch);

        // optional: prevent submit if mismatch (defence-in-depth)
        form.addEventListener('submit', function (e) {
            if (pw.value !== cpw.value) {
                e.preventDefault();
                confirmHelp.style.display = 'block';
                btn.disabled = true;
            }
        });
    })();
</script>

<!-- Bootstrap JS -->
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>
