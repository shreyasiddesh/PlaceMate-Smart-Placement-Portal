/* Login and registration page. */
(function () {
  'use strict';
  var PM = window.PM;
  function $(id) { return document.getElementById(id); }
  function value(id) { return $(id).value.trim(); }

  // already logged in? go straight to the dashboard
  var existing = PM.session.user();
  if (PM.session.token() && existing && PM.HOME[existing.role]) { window.location.href = PM.HOME[existing.role]; return; }

  var flash = PM.session.takeFlash();
  if (flash) { var box = $('flash'); box.textContent = flash; box.classList.remove('hidden'); }

  var show = PM.tabs();

  function busy(buttonId, isBusy, label) { var b = $(buttonId); b.disabled = isBusy; b.textContent = isBusy ? 'Please wait...' : label; }

  $('login-form').addEventListener('submit', function (event) {
    event.preventDefault();
    $('login-error').textContent = '';
    busy('login-btn', true, 'Log in');
    PM.api.post('/api/auth/login', { email: value('login-email'), password: $('login-password').value }, { auth: false })
      .then(function (data) {
        PM.session.save(data.token, data.user);
        window.location.href = PM.HOME[data.user.role] || 'index.html';
      })
      .catch(function (err) { $('login-error').textContent = PM.errorText(err); })
      .then(function () { busy('login-btn', false, 'Log in'); });
  });

  function register(formId, errorId, buttonId, label, path, bodyFn) {
    $(formId).addEventListener('submit', function (event) {
      event.preventDefault();
      $(errorId).textContent = '';
      var body = bodyFn();
      busy(buttonId, true, label);
      PM.api.post(path, body, { auth: false })
        .then(function () {
          $(formId).reset();
          $('login-email').value = body.email;
          $('login-password').value = '';
          show('login');
          PM.toast('Account created. Please log in.', 'ok');
        })
        .catch(function (err) { $(errorId).textContent = PM.errorText(err); })
        .then(function () { busy(buttonId, false, label); });
    });
  }

  register('student-form', 'student-error', 'student-btn', 'Create student account', '/api/auth/register/student', function () {
    return {
      fullName: value('s-name'), email: value('s-email'), password: $('s-password').value, phone: value('s-phone'),
      rollNo: value('s-roll'), branch: value('s-branch'),
      cgpa: $('s-cgpa').value === '' ? null : Number($('s-cgpa').value),
      graduationYear: $('s-year').value === '' ? null : Number($('s-year').value)
    };
  });

  register('recruiter-form', 'recruiter-error', 'recruiter-btn', 'Create recruiter account', '/api/auth/register/recruiter', function () {
    return {
      fullName: value('r-name'), email: value('r-email'), password: $('r-password').value, phone: value('r-phone'),
      designation: value('r-designation'), companyName: value('r-company'), companyIndustry: value('r-industry'),
      companyWebsite: value('r-website'), companyLocation: value('r-location')
    };
  });
})();
