/* Admin dashboard: approve recruiters, create/view jobs, review all applications. */
(function () {
  'use strict';
  var PM = window.PM, h = PM.h, api = PM.api;
  var user = PM.requireRole('ADMIN');
  if (!user) { return; }

  function $(id) { return document.getElementById(id); }
  var STATUSES = ['UNDER_REVIEW', 'SHORTLISTED', 'INTERVIEW_SCHEDULED', 'SELECTED', 'REJECTED'];

  function headRow(titles) { return h('thead', {}, h('tr', {}, titles.map(function (t) { return h('th', { text: t }); }))); }

  // ------------------------------------------------------------------ recruiter approvals

  function loadRecruiters() {
    return api.get('/api/admin/recruiters/pending').then(function (list) {
      if (!list.length) { PM.render($('recruiters-list'), h('p', { class: 'muted', text: 'No recruiters are waiting for approval.' })); return; }
      PM.render($('recruiters-list'), h('div', { class: 'table-wrap card' }, h('table', {},
        headRow(['Recruiter', 'Company', 'Phone', 'Registered', 'Decision']),
        h('tbody', {}, list.map(function (r) {
          return h('tr', {},
            h('td', {}, h('div', { text: r.fullName }), h('div', { class: 'muted', text: r.email + (r.designation ? ' - ' + r.designation : '') })),
            h('td', { text: r.companyName }), h('td', { text: r.phone || '-' }), h('td', { text: PM.date(r.createdAt) }),
            h('td', {}, h('div', { class: 'row' },
              decision(r, true, 'Approve', 'ok'), decision(r, false, 'Reject', 'bad'))));
        })))));
    }).catch(PM.fail);
  }

  function decision(recruiter, approve, label, tone) {
    var button = h('button', { class: 'btn small ' + tone, type: 'button', text: label });
    button.addEventListener('click', function () {
      if (!approve && !window.confirm('Reject ' + recruiter.fullName + '? Their account will be disabled.')) { return; }
      button.disabled = true;
      api.patch('/api/admin/recruiters/' + recruiter.id + '/approval', { approved: approve })
        .then(function () { PM.toast(recruiter.fullName + (approve ? ' approved' : ' rejected'), 'ok'); return loadRecruiters(); })
        .catch(function (err) { button.disabled = false; PM.fail(err); });
    });
    return button;
  }

  // ------------------------------------------------------------------ jobs

  function loadCompanies() {
    return api.get('/api/admin/companies').then(function (companies) {
      PM.render($('j-company'), companies.map(function (c) { return h('option', { value: c.id, text: c.name + (c.verified ? '' : ' (unverified)') }); }));
    }).catch(PM.fail);
  }

  function loadJobs(page) {
    return api.get('/api/admin/jobs?size=15&page=' + (page || 0)).then(function (data) {
      PM.render($('jobs-list'), data.content.length ? h('div', { class: 'table-wrap card' }, h('table', {},
        headRow(['Title', 'Company', 'Type', 'Min CGPA', 'Deadline', 'Status']),
        h('tbody', {}, data.content.map(function (j) {
          return h('tr', {}, h('td', { text: j.title }), h('td', { text: j.companyName }), h('td', { text: j.jobType.replace('_', ' ') }),
            h('td', { text: j.minCgpa }), h('td', { text: PM.date(j.deadline) }), h('td', {}, PM.badge(j.status)));
        })))) : h('p', { class: 'muted', text: 'No jobs yet.' }));
      PM.render($('jobs-pager'), PM.pager(data, loadJobs));
    }).catch(PM.fail);
  }

  $('job-form').addEventListener('submit', function (event) {
    event.preventDefault();
    $('job-error').textContent = '';
    var cgpa = $('j-cgpa').value;
    var body = {
      companyId: Number($('j-company').value), title: $('j-title').value.trim(), description: $('j-description').value.trim(),
      location: $('j-location').value.trim(), jobType: $('j-type').value, minCgpa: cgpa === '' ? 0 : Number(cgpa),
      deadline: $('j-deadline').value || null
    };
    $('job-save').disabled = true;
    api.post('/api/admin/jobs', body)
      .then(function (job) { PM.toast('Job created: ' + job.title, 'ok'); $('job-form').reset(); $('j-cgpa').value = '0'; return loadJobs(0); })
      .catch(function (err) { $('job-error').textContent = PM.errorText(err); })
      .then(function () { $('job-save').disabled = false; });
  });

  // ------------------------------------------------------------------ applications

  function loadApplications(page) {
    return api.get('/api/admin/applications?size=15&page=' + (page || 0)).then(function (data) {
      if (!data.content.length) { PM.render($('applications-list'), h('p', { class: 'muted', text: 'No applications yet.' })); PM.clear($('applications-pager')); return; }
      PM.render($('applications-list'), h('div', { class: 'table-wrap card' }, h('table', {},
        headRow(['Student', 'Job', 'Applied', 'Status', 'Update']),
        h('tbody', {}, data.content.map(function (a) { return applicationRow(a, page || 0); })))));
      PM.render($('applications-pager'), PM.pager(data, loadApplications));
    }).catch(PM.fail);
  }

  function applicationRow(a, page) {
    var select = h('select', { 'aria-label': 'New status' }, STATUSES.map(function (s) {
      return h('option', { value: s, text: s.replace(/_/g, ' '), selected: s === a.status });
    }));
    var save = h('button', { class: 'btn small', type: 'button', text: 'Save' });
    save.addEventListener('click', function () {
      save.disabled = true;
      api.patch('/api/admin/applications/' + a.id + '/status', { status: select.value })
        .then(function () { PM.toast('Status updated', 'ok'); return loadApplications(page); })
        .catch(PM.fail).then(function () { save.disabled = false; });
    });
    return h('tr', {},
      h('td', {}, h('div', { text: a.studentName }), h('div', { class: 'muted', text: a.studentEmail + ' - CGPA ' + a.studentCgpa })),
      h('td', {}, h('div', { text: a.jobTitle }), h('div', { class: 'muted', text: a.companyName })),
      h('td', { text: PM.date(a.appliedAt) }), h('td', {}, PM.badge(a.status)),
      h('td', {}, h('div', { class: 'row' }, select, save)));
  }

  var show = PM.tabs(function (name) {
    if (name === 'recruiters') { loadRecruiters(); }
    if (name === 'jobs') { loadCompanies(); loadJobs(0); }
    if (name === 'applications') { loadApplications(0); }
  });
  show('recruiters');
})();
