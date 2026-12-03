/* PlaceMate frontend core: API client, session handling and safe DOM helpers.
 *
 * Token storage (demo): sessionStorage. It is wiped when the tab/browser closes and is not shared between tabs,
 * which is safer than localStorage. Remaining risk: any XSS bug could read it - so ALL user text in this app is
 * rendered as text nodes (via h()), never parsed as HTML, and the pages use a strict Content-Security-Policy.
 */
(function () {
  'use strict';

  var TOKEN_KEY = 'pm_token', USER_KEY = 'pm_user', FLASH_KEY = 'pm_flash';
  var HOME = { STUDENT: 'student.html', RECRUITER: 'recruiter.html', ADMIN: 'admin.html' };

  function safeStore(fn, fallback) { try { return fn(window.sessionStorage); } catch (e) { return fallback; } }

  var session = {
    token: function () { return safeStore(function (s) { return s.getItem(TOKEN_KEY); }, null); },
    user: function () {
      var raw = safeStore(function (s) { return s.getItem(USER_KEY); }, null);
      try { return raw ? JSON.parse(raw) : null; } catch (e) { return null; }
    },
    save: function (token, user) {
      safeStore(function (s) { s.setItem(TOKEN_KEY, token); s.setItem(USER_KEY, JSON.stringify(user)); });
    },
    clear: function () { safeStore(function (s) { s.removeItem(TOKEN_KEY); s.removeItem(USER_KEY); }); },
    flash: function (message) { safeStore(function (s) { s.setItem(FLASH_KEY, message); }); },
    takeFlash: function () {
      var m = safeStore(function (s) { var v = s.getItem(FLASH_KEY); s.removeItem(FLASH_KEY); return v; }, null);
      return m;
    }
  };

  function ApiError(status, message, fieldErrors) {
    this.status = status; this.message = message; this.fieldErrors = fieldErrors || [];
  }
  ApiError.prototype = Object.create(Error.prototype);

  /** One place for every HTTP call: JSON in/out, Authorization header, 401/403 handling. */
  function request(method, path, body, options) {
    var auth = !(options && options.auth === false);
    var headers = { 'Accept': 'application/json' };
    if (body !== undefined) { headers['Content-Type'] = 'application/json'; }
    var token = session.token();
    if (auth && token) { headers['Authorization'] = 'Bearer ' + token; }

    return fetch(path, { method: method, headers: headers, body: body === undefined ? undefined : JSON.stringify(body) })
      .catch(function () { throw new ApiError(0, 'Cannot reach the server. Is PlaceMate running?'); })
      .then(function (res) {
        return res.text().then(function (text) {
          var data = null;
          if (text) { try { data = JSON.parse(text); } catch (e) { data = null; } }
          if (res.status === 401 && auth) {
            // expired / invalid token or disabled account: back to the login page
            var reason = (data && data.message) || 'Please log in again';
            session.clear();
            session.flash(reason);
            window.location.href = 'index.html';
            throw new ApiError(401, reason);
          }
          if (!res.ok) {
            var message = (data && data.message) || ('Request failed (' + res.status + ')');
            if (res.status === 403) { message = 'You do not have permission to do that.'; }
            throw new ApiError(res.status, message, data && data.fieldErrors);
          }
          return data;
        });
      });
  }

  var api = {
    get: function (path) { return request('GET', path); },
    post: function (path, body, options) { return request('POST', path, body === undefined ? {} : body, options); },
    put: function (path, body) { return request('PUT', path, body); },
    patch: function (path, body) { return request('PATCH', path, body); }
  };

  // ------------------------------------------------------------------ DOM helpers (XSS-safe)

  /** h('div', {class: 'card', onclick: fn}, 'text', childElement, ...) - strings become TEXT nodes. */
  function h(tag, props) {
    var el = document.createElement(tag);
    Object.keys(props || {}).forEach(function (key) {
      var value = props[key];
      if (value === undefined || value === null || value === false) { return; }
      if (key === 'class') { el.className = value; }
      else if (key.indexOf('on') === 0 && typeof value === 'function') { el.addEventListener(key.slice(2), value); }
      else if (key === 'text') { el.textContent = value; }
      else if (key in el && key !== 'list') { el[key] = value; }
      else { el.setAttribute(key, value); }
    });
    for (var i = 2; i < arguments.length; i++) { append(el, arguments[i]); }
    return el;
  }
  function append(el, child) {
    if (child === undefined || child === null || child === false) { return; }
    if (Array.isArray(child)) { child.forEach(function (c) { append(el, c); }); }
    else if (child instanceof Node) { el.appendChild(child); }
    else { el.appendChild(document.createTextNode(String(child))); }
  }
  function clear(el) { while (el.firstChild) { el.removeChild(el.firstChild); } return el; }
  function render(el) { clear(el); for (var i = 1; i < arguments.length; i++) { append(el, arguments[i]); } return el; }

  var toastTimer = null;
  function toast(message, kind) {
    var old = document.getElementById('toast');
    if (old) { old.remove(); }
    var el = h('div', { id: 'toast', class: 'toast ' + (kind || ''), role: 'status', text: message });
    document.body.appendChild(el);
    clearTimeout(toastTimer);
    toastTimer = setTimeout(function () { el.remove(); }, 4500);
  }

  /** Message for an ApiError, including field-level problems from a 400 validation response. */
  function errorText(err) {
    if (!(err instanceof ApiError)) { return 'Something went wrong.'; }
    if (err.fieldErrors && err.fieldErrors.length) {
      return err.message + ': ' + err.fieldErrors.map(function (f) { return f.field + ' - ' + f.message; }).join('; ');
    }
    return err.message;
  }
  function fail(err) { if (!(err instanceof ApiError && err.status === 401)) { toast(errorText(err), 'error'); } }

  function badge(text) { return h('span', { class: 'badge ' + text, text: String(text).replace(/_/g, ' ') }); }
  function date(value) { return value ? new Date(value).toLocaleDateString() : '-'; }
  function dateTime(value) { return value ? new Date(value).toLocaleString() : '-'; }
  function money(v) { return v === null || v === undefined ? null : Number(v).toLocaleString(); }

  // ------------------------------------------------------------------ page guard + chrome

  /** Call at the top of a dashboard page: must be logged in with the right role, otherwise redirect. */
  function requireRole(role) {
    var user = session.user();
    if (!session.token() || !user) { window.location.href = 'index.html'; return null; }
    if (user.role !== role) { window.location.href = HOME[user.role] || 'index.html'; return null; }
    var who = document.getElementById('who');
    if (who) { who.textContent = (user.fullName || user.email) + ' (' + user.role.toLowerCase() + ')'; }
    var logout = document.getElementById('logout');
    if (logout) { logout.addEventListener('click', function () { session.clear(); window.location.href = 'index.html'; }); }
    return user;
  }

  /** Simple tab switching: <button class="tab" data-tab="x"> shows <section id="tab-x">. */
  function tabs(onShow) {
    var buttons = Array.prototype.slice.call(document.querySelectorAll('.tab'));
    function show(name) {
      buttons.forEach(function (b) { b.classList.toggle('active', b.getAttribute('data-tab') === name); });
      document.querySelectorAll('.tab-panel').forEach(function (p) { p.classList.toggle('hidden', p.id !== 'tab-' + name); });
      if (onShow) { onShow(name); }
    }
    buttons.forEach(function (b) { b.addEventListener('click', function () { show(b.getAttribute('data-tab')); }); });
    return show;
  }

  /** Previous / Next buttons for a PageResponse. */
  function pager(pageInfo, goTo) {
    if (!pageInfo || pageInfo.totalPages <= 1) { return null; }
    return h('div', { class: 'row' },
      h('button', { class: 'btn secondary small', disabled: pageInfo.page === 0, onclick: function () { goTo(pageInfo.page - 1); }, text: 'Previous' }),
      h('span', { class: 'muted', text: 'Page ' + (pageInfo.page + 1) + ' of ' + pageInfo.totalPages }),
      h('button', { class: 'btn secondary small', disabled: pageInfo.page + 1 >= pageInfo.totalPages, onclick: function () { goTo(pageInfo.page + 1); }, text: 'Next' }));
  }

  window.PM = {
    session: session, api: api, ApiError: ApiError, HOME: HOME,
    h: h, render: render, clear: clear, toast: toast, fail: fail, errorText: errorText,
    badge: badge, date: date, dateTime: dateTime, money: money,
    requireRole: requireRole, tabs: tabs, pager: pager
  };
})();
