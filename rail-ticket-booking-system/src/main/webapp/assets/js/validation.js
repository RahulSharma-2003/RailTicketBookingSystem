/**
 * validation.js
 * Client-side validation helpers for Rail Ticket Booking System
 * Place at: src/main/webapp/assets/js/validation.js
 *
 * Usage:
 *  - Include after ajax.js (optional) and after DOM ready or with `defer` attribute.
 *  - Forms auto-bound: #loginForm, #registerForm, #bookingForm, #addTrainForm, #addScheduleForm
 *  - You can manually call validation.validateRegisterForm(form) etc.
 */

(function (window, document) {
  'use strict';

  // --------------------
  // Basic validators
  // --------------------
  function isRequired(value) {
    return value !== null && value !== undefined && String(value).trim().length > 0;
  }

  // Simple but practical email regex
  function isEmail(value) {
    if (!isRequired(value)) return false;
    var re = /^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;
    return re.test(String(value).trim());
  }

  // Password strength: at least 8 chars, one upper, one lower, one digit. Special chars optional.
  function isStrongPassword(value, minLen) {
    if (!isRequired(value)) return false;
    minLen = minLen || 8;
    var s = String(value);
    if (s.length < minLen) return false;
    var hasUpper = /[A-Z]/.test(s);
    var hasLower = /[a-z]/.test(s);
    var hasDigit = /[0-9]/.test(s);
    return hasUpper && hasLower && hasDigit;
  }

  // Phone: allow +, digits, spaces, dashes; ensure 7-15 digits
  function isPhone(value) {
    if (!isRequired(value)) return false;
    var s = String(value).replace(/[\s\-().]/g, '');
    // allow leading +
    if (s.charAt(0) === '+') s = s.substring(1);
    if (!/^\d+$/.test(s)) return false;
    return s.length >= 7 && s.length <= 15;
  }

  // Integer within optional range
  function isIntegerInRange(value, min, max) {
    if (!isRequired(value)) return false;
    var n = Number(value);
    if (!Number.isInteger(n)) return false;
    if (typeof min === 'number' && n < min) return false;
    if (typeof max === 'number' && n > max) return false;
    return true;
  }

  // Decimal (money) non-negative
  function isNonNegativeDecimal(value) {
    if (!isRequired(value)) return false;
    var n = Number(value);
    return !isNaN(n) && n >= 0;
  }

  // Date in YYYY-MM-DD (basic)
  function isDate(value) {
    if (!isRequired(value)) return false;
    // browser date inputs often produce YYYY-MM-DD; this is a light check
    var re = /^\d{4}-\d{2}-\d{2}$/;
    if (!re.test(value)) return false;
    var d = new Date(value);
    return !isNaN(d.getTime());
  }

  // --------------------
  // UI helpers
  // --------------------
  function findOrCreateErrorEl(field) {
    // look for sibling .invalid-feedback, or create one
    var next = field.nextElementSibling;
    if (next && next.classList && next.classList.contains('invalid-feedback')) {
      return next;
    }
    var el = document.createElement('div');
    el.className = 'invalid-feedback';
    // insert after field
    field.parentNode.insertBefore(el, field.nextSibling);
    return el;
  }

  function showFieldError(field, message) {
    if (!field) return;
    field.classList.add('is-invalid');
    var el = findOrCreateErrorEl(field);
    el.textContent = message;
    el.style.display = 'block';
  }

  function clearFieldError(field) {
    if (!field) return;
    field.classList.remove('is-invalid');
    var next = field.nextElementSibling;
    if (next && next.classList && next.classList.contains('invalid-feedback')) {
      next.textContent = '';
      next.style.display = 'none';
    }
  }

  function clearFormErrors(form) {
    var invalids = form.querySelectorAll('.is-invalid');
    invalids.forEach(function (f) { f.classList.remove('is-invalid'); });
    var feedbacks = form.querySelectorAll('.invalid-feedback');
    feedbacks.forEach(function (fb) { fb.textContent = ''; fb.style.display = 'none'; });
  }

  // Focus first invalid field
  function focusFirstInvalid(form) {
    var f = form.querySelector('.is-invalid');
    if (f && typeof f.focus === 'function') f.focus();
  }

  // --------------------
  // Form validators (per form)
  // --------------------

  // Login form: email + password
  function validateLoginForm(form) {
    if (!form) return { valid: false, errors: ['Form missing'] };

    clearFormErrors(form);
    var email = form.querySelector('[name="email"]');
    var password = form.querySelector('[name="password"]');
    var valid = true;
    var errors = [];

    if (!isRequired(email && email.value)) {
      showFieldError(email, 'Email is required.');
      errors.push('Email required');
      valid = false;
    } else if (!isEmail(email.value)) {
      showFieldError(email, 'Enter a valid email address.');
      errors.push('Invalid email');
      valid = false;
    }

    if (!isRequired(password && password.value)) {
      showFieldError(password, 'Password is required.');
      errors.push('Password required');
      valid = false;
    }

    if (!valid) {
      focusFirstInvalid(form);
    }

    return { valid: valid, errors: errors };
  }

  // Register form: name, email, password, confirmPassword, optional phone
  function validateRegisterForm(form) {
    if (!form) return { valid: false, errors: ['Form missing'] };

    clearFormErrors(form);
    var name = form.querySelector('[name="name"]');
    var email = form.querySelector('[name="email"]');
    var password = form.querySelector('[name="password"]');
    var confirm = form.querySelector('[name="confirmPassword"]') || form.querySelector('[name="confirm"]');
    var phone = form.querySelector('[name="phone"]');

    var valid = true;
    var errors = [];

    if (!isRequired(name && name.value)) {
      showFieldError(name, 'Your name is required.');
      errors.push('Name required');
      valid = false;
    }

    if (!isRequired(email && email.value)) {
      showFieldError(email, 'Email is required.');
      errors.push('Email required');
      valid = false;
    } else if (!isEmail(email.value)) {
      showFieldError(email, 'Enter a valid email address.');
      errors.push('Invalid email');
      valid = false;
    }

    if (!isRequired(password && password.value)) {
      showFieldError(password, 'Password is required.');
      errors.push('Password required');
      valid = false;
    } else if (!isStrongPassword(password.value, 8)) {
      showFieldError(password, 'Password must be at least 8 characters and include upper/lowercase letters and a number.');
      errors.push('Weak password');
      valid = false;
    }

    if (confirm) {
      if (!isRequired(confirm.value)) {
        showFieldError(confirm, 'Please confirm your password.');
        errors.push('Confirm required');
        valid = false;
      } else if (password && password.value !== confirm.value) {
        showFieldError(confirm, 'Passwords do not match.');
        errors.push('Passwords mismatch');
        valid = false;
      }
    }

    if (phone && phone.value) {
      if (!isPhone(phone.value)) {
        showFieldError(phone, 'Enter a valid phone number (7-15 digits).');
        errors.push('Invalid phone');
        valid = false;
      }
    }

    if (!valid) focusFirstInvalid(form);
    return { valid: valid, errors: errors };
  }

  // Booking form: scheduleId, source, destination, seats
  function validateBookingForm(form) {
    if (!form) return { valid: false, errors: ['Form missing'] };
    clearFormErrors(form);

    var scheduleId = form.querySelector('[name="scheduleId"]');
    var source = form.querySelector('[name="source"]');
    var destination = form.querySelector('[name="destination"]');
    var seats = form.querySelector('[name="seats"]');

    var valid = true;
    var errors = [];

    if (!isRequired(scheduleId && scheduleId.value)) {
      showFieldError(scheduleId, 'Please select a schedule.');
      errors.push('Schedule required');
      valid = false;
    }

    if (!isRequired(source && source.value) || !isRequired(destination && destination.value)) {
      showFieldError(source || destination, 'Select source and destination.');
      errors.push('Route required');
      valid = false;
    } else if ((source.value || '').trim().toUpperCase() === (destination.value || '').trim().toUpperCase()) {
      showFieldError(destination, 'Source and destination cannot be the same.');
      errors.push('Same station');
      valid = false;
    }

    if (!isRequired(seats && seats.value)) {
      showFieldError(seats, 'Number of seats is required.');
      errors.push('Seats required');
      valid = false;
    } else if (!isIntegerInRange(seats.value, 1, 999)) {
      showFieldError(seats, 'Enter a valid number of seats (1-999).');
      errors.push('Invalid seats');
      valid = false;
    }

    if (!valid) focusFirstInvalid(form);
    return { valid: valid, errors: errors };
  }

  // Admin: add schedule validate (trainId, travelDate, availableSeats optional)
  function validateAddScheduleForm(form) {
    if (!form) return { valid: false, errors: ['Form missing'] };
    clearFormErrors(form);

    var trainId = form.querySelector('[name="trainId"]');
    var travelDate = form.querySelector('[name="travelDate"]');
    var availableSeats = form.querySelector('[name="availableSeats"]');
    var seatFare = form.querySelector('[name="seatFare"]');

    var valid = true;
    var errors = [];

    if (!isRequired(trainId && trainId.value)) {
      showFieldError(trainId, 'Select a train.');
      errors.push('Train required');
      valid = false;
    }

    if (!isRequired(travelDate && travelDate.value) || !isDate(travelDate.value)) {
      showFieldError(travelDate, 'Valid travel date required (YYYY-MM-DD).');
      errors.push('Date required');
      valid = false;
    }

    if (availableSeats && availableSeats.value) {
      if (!isIntegerInRange(availableSeats.value, 0, 1000000)) {
        showFieldError(availableSeats, 'Enter a valid number of seats (0 or greater).');
        errors.push('Invalid seats');
        valid = false;
      }
    }

    if (seatFare && seatFare.value) {
      if (!isNonNegativeDecimal(seatFare.value)) {
        showFieldError(seatFare, 'Enter a valid fare (0 or greater).');
        errors.push('Invalid fare');
        valid = false;
      }
    }

    if (!valid) focusFirstInvalid(form);
    return { valid: valid, errors: errors };
  }

  // Admin: add train validation (trainNumber, name, totalSeats, seatFare)
  function validateAddTrainForm(form) {
    if (!form) return { valid: false, errors: ['Form missing'] };
    clearFormErrors(form);

    var trainNumber = form.querySelector('[name="trainNumber"]');
    var name = form.querySelector('[name="name"]');
    var totalSeats = form.querySelector('[name="totalSeats"]');
    var seatFare = form.querySelector('[name="seatFare"]');

    var valid = true;
    var errors = [];

    if (!isRequired(trainNumber && trainNumber.value)) {
      showFieldError(trainNumber, 'Train number is required.');
      errors.push('Train number required');
      valid = false;
    }
    if (!isRequired(name && name.value)) {
      showFieldError(name, 'Train name is required.');
      errors.push('Train name required');
      valid = false;
    }
    if (!isRequired(totalSeats && totalSeats.value) || !isIntegerInRange(totalSeats.value, 0, 1000000)) {
      showFieldError(totalSeats, 'Enter valid total seats (0 or greater).');
      errors.push('Invalid seats');
      valid = false;
    }
    if (seatFare && seatFare.value) {
      if (!isNonNegativeDecimal(seatFare.value)) {
        showFieldError(seatFare, 'Enter a valid fare (0 or greater).');
        errors.push('Invalid fare');
        valid = false;
      }
    }

    if (!valid) focusFirstInvalid(form);
    return { valid: valid, errors: errors };
  }

  // --------------------
  // Auto-bind common forms (if present)
  // --------------------
  function bindFormWithValidation(formSelector, validatorFn, onValid) {
    var form = document.querySelector(formSelector);
    if (!form) return;
    form.addEventListener('submit', function (ev) {
      // Allow server-side handling if JS disabled
      ev.preventDefault();
      var result = validatorFn(form);
      if (!result.valid) {
        // Optionally show a top-level message
        var top = form.querySelector('.form-error-top');
        if (top) {
          top.textContent = result.errors.length ? result.errors[0] : 'Please fix the errors.';
          top.style.display = 'block';
        }
        return false;
      }
      if (typeof onValid === 'function') {
        return onValid(form, ev);
      }
      // default: submit normally after validation
      form.submit();
      return true;
    }, { passive: false });
  }

  // --------------------
  // Public API
  // --------------------
  var api = {
    // primitive validators
    isRequired: isRequired,
    isEmail: isEmail,
    isStrongPassword: isStrongPassword,
    isPhone: isPhone,
    isIntegerInRange: isIntegerInRange,
    isNonNegativeDecimal: isNonNegativeDecimal,
    isDate: isDate,

    // form-level validators
    validateLoginForm: validateLoginForm,
    validateRegisterForm: validateRegisterForm,
    validateBookingForm: validateBookingForm,
    validateAddScheduleForm: validateAddScheduleForm,
    validateAddTrainForm: validateAddTrainForm,

    // UI helpers
    showFieldError: showFieldError,
    clearFieldError: clearFieldError,
    clearFormErrors: clearFormErrors,
    focusFirstInvalid: focusFirstInvalid,

    // binder
    bindFormWithValidation: bindFormWithValidation
  };

  // Expose to window
  window.validation = api;

  // Auto-bind (only when DOM ready)
  document.addEventListener('DOMContentLoaded', function () {
    // login
    bindFormWithValidation('#loginForm', validateLoginForm, function (form) {
      // If you use ajax.js you can submit via AJAX; otherwise normal submit
      if (window.ajax && typeof window.ajax.submitFormAjax === 'function') {
        window.ajax.submitFormAjax(form, {
          onSuccess: function (resp) {
            // if backend returns redirect url, honor it
            if (resp && resp.redirect) {
              window.location = resp.redirect;
            } else {
              window.location.reload();
            }
          },
          onError: function (err) {
            var msg = (err && err.body && err.body.error) || (err && err.message) || 'Login failed.';
            window.ajax && window.ajax.showToast ? window.ajax.showToast(msg, 'error') : alert(msg);
          }
        }).catch(function(){});
        return false;
      } else {
        form.submit();
        return true;
      }
    });

    // register
    bindFormWithValidation('#registerForm', validateRegisterForm, function (form) {
      if (window.ajax && typeof window.ajax.submitFormAjax === 'function') {
        window.ajax.submitFormAjax(form, {
          onSuccess: function (resp) {
            if (resp && resp.redirect) window.location = resp.redirect;
            else window.location = (form.getAttribute('data-success-redirect') || '/login');
          },
          onError: function (err) {
            var m = (err && err.body && err.body.error) || (err && err.message) || 'Registration failed.';
            window.ajax && window.ajax.showToast ? window.ajax.showToast(m, 'error') : alert(m);
          }
        }).catch(function(){});
        return false;
      } else {
        form.submit();
        return true;
      }
    });

    // booking
    bindFormWithValidation('#bookingForm', validateBookingForm, function (form) {
      if (window.ajax && typeof window.ajax.submitFormAjax === 'function') {
        window.ajax.submitFormAjax(form, {
          onSuccess: function (resp) {
            if (resp && resp.redirect) window.location = resp.redirect;
            else window.location.reload();
          },
          onError: function (err) {
            var m = (err && err.body && err.body.error) || (err && err.message) || 'Booking failed.';
            window.ajax && window.ajax.showToast ? window.ajax.showToast(m, 'error') : alert(m);
          }
        }).catch(function(){});
        return false;
      } else {
        form.submit();
        return true;
      }
    });

    // admin add schedule
    bindFormWithValidation('#addScheduleForm', validateAddScheduleForm, function (form) {
      // default submit (or ajax)
      form.submit();
      return true;
    });

    // admin add train
    bindFormWithValidation('#addTrainForm', validateAddTrainForm, function (form) {
      form.submit();
      return true;
    });

    // Generic live-clear of errors on input
    document.body.addEventListener('input', function (ev) {
      var t = ev.target;
      if (t && t.matches && (t.matches('input') || t.matches('select') || t.matches('textarea'))) {
        clearFieldError(t);
        // hide top-level message if present
        var form = t.closest('form');
        if (form) {
          var top = form.querySelector('.form-error-top');
          if (top) { top.textContent = ''; top.style.display = 'none'; }
        }
      }
    }, true);
  });

})(window, document);
