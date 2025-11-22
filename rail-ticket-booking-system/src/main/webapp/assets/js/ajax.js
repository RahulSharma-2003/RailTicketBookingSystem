/**
 * ajax.js
 * Small helper utilities for AJAX operations (fetch wrapper, form helpers, confirm-delete)
 * Place at: src/main/webapp/assets/js/ajax.js
 *
 * Usage examples:
 *   apiPostJSON('/book', {scheduleId: 1, seats: 2}).then(...).catch(...);
 *   submitFormAjax(document.querySelector('#myForm'), {onSuccess: r => console.log(r)});
 *   confirmAction('Are you sure?', () => apiPostForm('/admin/schedules/delete', { scheduleId: 5 }));
 */

(function (window) {
  'use strict';

  // --- Utilities ------------------------------------------------------------

  // Read CSRF token from meta tag if present: <meta name="csrf-token" content="...">
  function getCsrfToken() {
    var el = document.querySelector('meta[name="csrf-token"]');
    return el ? el.getAttribute('content') : null;
  }

  // Safe JSON parse
  function safeJson(res) {
    return res.text().then(function (text) {
      try {
        return text ? JSON.parse(text) : null;
      } catch (e) {
        // Not JSON — return raw text
        return text;
      }
    });
  }

  // Generic fetch wrapper that throws on HTTP errors (but still returns body when possible)
  function apiFetch(url, opts) {
    opts = opts || {};
    opts.headers = opts.headers || {};

    // Add CSRF token header if available
    var csrf = getCsrfToken();
    if (csrf && !opts.headers['X-CSRF-Token']) {
      opts.headers['X-CSRF-Token'] = csrf;
    }

    // default credentials: same-origin so cookies/session are sent
    if (!opts.credentials) opts.credentials = 'same-origin';

    return fetch(url, opts).then(function (res) {
      if (res.ok) {
        // Try parse JSON, but return text fallback if not JSON
        return safeJson(res);
      }
      // error — attempt to parse error body too
      return safeJson(res).then(function (body) {
        var err = new Error(res.status + ' ' + res.statusText);
        err.status = res.status;
        err.body = body;
        throw err;
      });
    });
  }

  // --- Convenience API calls -----------------------------------------------

  function apiGet(url, params) {
    if (params && typeof params === 'object') {
      var query = Object.keys(params).map(function (k) {
        var v = params[k];
        if (v === null || v === undefined) return '';
        return encodeURIComponent(k) + '=' + encodeURIComponent(v);
      }).filter(Boolean).join('&');
      if (query) url += (url.indexOf('?') === -1 ? '?' : '&') + query;
    }
    return apiFetch(url, { method: 'GET' });
  }

  function apiPostJSON(url, data) {
    return apiFetch(url, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json; charset=utf-8' },
      body: JSON.stringify(data)
    });
  }

  function apiPostForm(url, formDataOrObject) {
    // Accept either FormData or plain object
    var body;
    var headers = {};
    if (formDataOrObject instanceof FormData) {
      body = formDataOrObject;
      // DO NOT set content-type for FormData (browser sets boundary)
    } else {
      // convert to URL-encoded form body
      body = Object.keys(formDataOrObject || {}).map(function (k) {
        var v = formDataOrObject[k];
        if (v === null || v === undefined) v = '';
        return encodeURIComponent(k) + '=' + encodeURIComponent(v);
      }).join('&');
      headers['Content-Type'] = 'application/x-www-form-urlencoded; charset=utf-8';
    }

    return apiFetch(url, {
      method: 'POST',
      headers: headers,
      body: body
    });
  }

  // --- Form helpers --------------------------------------------------------

  // Serialize form element to plain object (ignores disabled fields)
  function serializeForm(form) {
    if (!(form instanceof HTMLFormElement)) throw new TypeError('serializeForm expects a form element');
    var obj = {};
    var fm = new FormData(form);
    fm.forEach(function (value, key) {
      // If key already exists, convert to array
      if (obj.hasOwnProperty(key)) {
        if (!Array.isArray(obj[key])) obj[key] = [obj[key]];
        obj[key].push(value);
      } else {
        obj[key] = value;
      }
    });
    return obj;
  }

  // Submit form via AJAX; options:
  //   { url, beforeSend(form), onSuccess(data), onError(err), onFinally(), useFormData }
  function submitFormAjax(form, options) {
    if (!(form instanceof HTMLFormElement)) throw new TypeError('submitFormAjax expects a form element');
    options = options || {};
    var url = options.url || form.action || window.location.pathname;
    var method = (options.method || form.method || 'POST').toUpperCase();

    // allow beforeSend hook to cancel (return false)
    if (typeof options.beforeSend === 'function') {
      var cont = options.beforeSend(form);
      if (cont === false) return Promise.reject(new Error('beforeSend returned false'));
    }

    // disable submit buttons to prevent duplicates
    var submitButtons = form.querySelectorAll('[type="submit"]');
    submitButtons.forEach(function (b) { b.dataset._disabled = b.disabled; b.disabled = true; });

    var promise;
    if (options.useFormData) {
      var fd = new FormData(form);
      promise = apiFetch(url, { method: method, body: fd });
    } else {
      var payload = serializeForm(form);
      // If the form has enctype="multipart/form-data" we should use FormData
      var enc = form.enctype || '';
      if (enc.indexOf('multipart') !== -1) {
        var fd2 = new FormData(form);
        promise = apiFetch(url, { method: method, body: fd2 });
      } else {
        promise = apiPostForm(url, payload);
      }
    }

    return promise.then(function (data) {
      if (typeof options.onSuccess === 'function') options.onSuccess(data);
      return data;
    }).catch(function (err) {
      if (typeof options.onError === 'function') options.onError(err);
      else console.error('AJAX form submit error', err);
      throw err;
    }).finally(function () {
      submitButtons.forEach(function (b) {
        b.disabled = (b.dataset._disabled === 'true' || b.dataset._disabled === '1');
        delete b.dataset._disabled;
      });
      if (typeof options.onFinally === 'function') options.onFinally();
    });
  }

  // --- Confirm & delete helpers -------------------------------------------

  // Simple confirm then call actionFn (which must return a Promise)
  function confirmAction(message, actionFn) {
    if (!window.confirm(message || 'Are you sure?')) {
      return Promise.reject(new Error('User cancelled'));
    }
    try {
      var result = actionFn();
      if (!(result && typeof result.then === 'function')) {
        // normalize to Promise
        return Promise.resolve(result);
      }
      return result;
    } catch (e) {
      return Promise.reject(e);
    }
  }

  // Attach confirm-to-delete behavior to forms/buttons matching selector
  // Example: attachConfirmDelete('.js-delete-schedule', 'Delete schedule?', onSuccessRedirect)
  function attachConfirmDelete(selector, message, onSuccess) {
    document.addEventListener('click', function (ev) {
      var el = ev.target.closest(selector);
      if (!el) return;
      ev.preventDefault();
      // determine target url and payload depending on element type
      var url = el.getAttribute('data-url') || el.getAttribute('href') || el.form && el.form.action;
      var method = el.getAttribute('data-method') || 'POST';
      var payload = {};
      // allow arbitrary data-* attrs to be sent as form params
      Array.prototype.slice.call(el.attributes).forEach(function (attr) {
        if (attr.name.indexOf('data-') === 0 && attr.name !== 'data-url' && attr.name !== 'data-method') {
          var key = attr.name.substr(5);
          payload[key] = attr.value;
        }
      });

      confirmAction(message || 'Are you sure?', function () {
        // Call apiPostForm for simplicity
        return apiPostForm(url, payload).then(function (resp) {
          if (typeof onSuccess === 'function') onSuccess(resp, el);
          return resp;
        });
      }).catch(function (err) {
        // cancelled or failed
        // no-op
      });
    }, false);
  }

  // --- Small UI helpers (toasts, disable) ---------------------------------

  function showToast(message, kind) {
    // Basic in-page toast fallback. You can replace with your UI framework's notification.
    kind = kind || 'info';
    var container = document.getElementById('ajax-toast-container');
    if (!container) {
      container = document.createElement('div');
      container.id = 'ajax-toast-container';
      container.style.position = 'fixed';
      container.style.right = '12px';
      container.style.top = '12px';
      container.style.zIndex = 9999;
      document.body.appendChild(container);
    }
    var el = document.createElement('div');
    el.className = 'ajax-toast ajax-toast-' + kind;
    el.style.marginTop = '8px';
    el.style.padding = '8px 12px';
    el.style.borderRadius = '8px';
    el.style.background = (kind === 'error') ? '#fdecea' : (kind === 'success') ? '#e6f5ec' : '#eef6ff';
    el.style.color = (kind === 'error') ? '#842029' : (kind === 'success') ? '#0f5132' : '#084298';
    el.style.boxShadow = '0 6px 18px rgba(0,0,0,0.06)';
    el.textContent = message;
    container.appendChild(el);
    setTimeout(function () { el.style.opacity = '0'; setTimeout(function () { try { container.removeChild(el); } catch (e) {} }, 400); }, 3500);
  }

  // disable a button and set text (used for optimistic UI)
  function disableButton(btn, newText) {
    if (!btn) return function () {};
    var oldDisabled = btn.disabled;
    var oldText = btn.innerHTML;
    btn.disabled = true;
    if (typeof newText === 'string') btn.innerHTML = newText;
    return function restore() {
      btn.disabled = oldDisabled;
      btn.innerHTML = oldText;
    };
  }

  // --- Utility: debounce ---------------------------------------------------

  function debounce(fn, wait) {
    var t;
    return function () {
      var ctx = this, args = arguments;
      clearTimeout(t);
      t = setTimeout(function () { fn.apply(ctx, args); }, wait || 250);
    };
  }

  // --- Export API onto window.ajax ----------------------------------------

  window.ajax = {
    apiFetch: apiFetch,
    apiGet: apiGet,
    apiPostJSON: apiPostJSON,
    apiPostForm: apiPostForm,
    serializeForm: serializeForm,
    submitFormAjax: submitFormAjax,
    confirmAction: confirmAction,
    attachConfirmDelete: attachConfirmDelete,
    showToast: showToast,
    disableButton: disableButton,
    debounce: debounce,
    getCsrfToken: getCsrfToken
  };

  // Auto attach some defaults if desired:
  // Example: attach confirm-delete to elements with class .js-confirm-delete and message in data-confirm
  document.addEventListener('DOMContentLoaded', function () {
    // elements with class "js-confirm-delete" and data-url will trigger a POST on confirmation
    attachConfirmDelete('.js-confirm-delete', null, function (resp, el) {
      // default success handler: reload the page if server returned { success: true }
      if (resp && (resp.success === true || resp.deleted === true)) {
        showToast('Deleted successfully', 'success');
        setTimeout(function () { window.location.reload(); }, 600);
      } else {
        showToast('Action completed', 'info');
        setTimeout(function () { window.location.reload(); }, 900);
      }
    });
  });

})(window);
