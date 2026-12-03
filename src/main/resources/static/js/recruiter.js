/* Recruiter dashboard: post/edit jobs and review applicants. Jobs need an admin-approved account. */
(function () {
  'use strict';
  var PM = window.PM, h = PM.h, api = PM.api;
  var user = PM.requireRole('RECRUITER');
  if (!user) { return; }

  function $(id) { return document.getElementById(id); }
  var approved = false;
  var editingId = null;
  var myJobs = [];
  var STATUSES = ['UNDER_REVIEW', 'SHORTLISTED', 'INTERVIEW_SCHEDULED', 'SELECTED', 'REJECTED'];

  // ------------------------------------------------------------------ approval status

  function loadProfile() {
    return api.get('/api/auth/me').then(function (me) {
      approved = me.approved === true;
      var banner = $('approval-banner');
      if (approved) { banner.classList.add('hidden'); }
      else {
        banner.classList.remove('hidden');
        banner.textContent = 'Your account is waiting for admin approval. You can log in, but you cannot post jobs or view applicants yet.';
      }
      $('job-save').disabled = !approved;
    });
  }

  function notApprovedMessage() {
    return h('p', { class: 'muted', text: 'Available after an admin approves your account.' });
  }

  // ------------------------------------------------------------------ my jobs

  function loadJobs() {
    if (!approved) { PM.render($('jobs-list'), notApprovedMessage()); return Promise.resolve(); }
    return api.get('/api/recruiter/jobs?size=50').then(function (page) {
      myJobs = page.content;
      PM.render($('jobs-list'), myJobs.length ? h('div', { class: 'table-wrap card' }, h('table', {},
        h('thead', {}, h('tr', {}, ['Title', 'Type', 'Min CGPA', 'Deadline', 'Status', ''].map(function (t) { return h('th', { text: t }); }))),
        h('tbody', {}, myJobs.map(function (job) {
          return h('tr', {},
            h('td', { text: job.title }), h('td', { text: job.jobType.replace('_', ' ') }), h('td', { text: job.minCgpa }),
            h('td', { text: PM.date(job.deadline) }), h('td', {}, PM.badge(job.status)),
            h('td', {}, h('div', { class: 'row' },
              h('button', { class: 'btn secondary small', type: 'button', text: 'Edit', onclick: function () { editJob(job); } }),
              h('button', { class: 'btn secondary small', type: 'button', text: 'Applicants', onclick: function () { openApplicants(job.id); } }))));
        })))) : h('p', { class: 'muted', text: 'You have not posted any job yet.' }));
    }).catch(PM.fail);
  }

  // ------------------------------------------------------------------ job form

  function resetForm() {
    editingId = null;
    $('job-form').reset();
    $('j-cgpa').value = '0';
    $('job-form-title').textContent = 'Post a job';
    $('job-save').textContent = 'Publish job';
    $('job-cancel').classList.add('hidden');
    $('j-status-wrap').classList.add('hidden');
    $('job-error').textContent = '';
  }

  function editJob(job) {
    editingId = job.id;
    $('j-title').value = job.title; $('j-description').value = job.description;
    $('j-location').value = job.location || ''; $('j-type').value = job.jobType;
    $('j-salary-min').value = job.salaryMin === null ? '' : job.salaryMin;
    $('j-salary-max').value = job.salaryMax === null ? '' : job.salaryMax;
    $('j-cgpa').value = job.minCgpa; $('j-deadline').value = job.deadline || '';
    $('j-branches').value = job.eligibleBranches || ''; $('j-status').value = job.status;
    $('job-form-title').textContent = 'Edit job #' + job.id;
    $('job-save').textContent = 'Save changes';
    $('job-cancel').classList.remove('hidden');
    $('j-status-wrap').classList.remove('hidden');
    show('post');
  }

  function number(id) { var v = $(id).value; return v === '' ? null : Number(v); }

  $('job-form').addEventListener('submit', function (event) {
    event.preventDefault();
    $('job-error').textContent = '';
    var body = {
      title: $('j-title').value.trim(), description: $('j-description').value.trim(), location: $('j-location').value.trim(),
      jobType: $('j-type').value, salaryMin: number('j-salary-min'), salaryMax: number('j-salary-max'),
      minCgpa: number('j-cgpa') === null ? 0 : number('j-cgpa'), eligibleBranches: $('j-branches').value.trim(),
      deadline: $('j-deadline').value || null
    };
    if (editingId !== null) { body.status = $('j-status').value; }
    var call = editingId === null ? api.post('/api/recruiter/jobs', body) : api.put('/api/recruiter/jobs/' + editingId, body);
    $('job-save').disabled = true;
    call.then(function (job) {
      PM.toast(editingId === null ? 'Job published: ' + job.title : 'Job updated', 'ok');
      resetForm();
      show('jobs');
    }).catch(function (err) { $('job-error').textContent = PM.errorText(err); })
      .then(function () { $('job-save').disabled = !approved; });
  });
  $('job-cancel').addEventListener('click', function () { resetForm(); show('jobs'); });

  // ------------------------------------------------------------------ applicants

  var pendingJobId = null;   // job chosen with the "Applicants" button on the jobs list

  function loadApplicantJobs() {
    var selectId = pendingJobId;
    pendingJobId = null;
    if (!approved) { PM.render($('applicants-list'), notApprovedMessage()); return Promise.resolve(); }
    return api.get('/api/recruiter/jobs?size=50').then(function (page) {
      myJobs = page.content;
      PM.render($('applicant-job'), myJobs.map(function (job) { return h('option', { value: job.id, text: job.title + ' (' + job.status + ')' }); }));
      if (!myJobs.length) { PM.render($('applicants-list'), h('p', { class: 'muted', text: 'Post a job first.' })); return; }
      if (selectId) { $('applicant-job').value = selectId; }
      return loadApplicants();
    }).catch(PM.fail);
  }

  function openApplicants(jobId) { pendingJobId = jobId; show('applicants'); }

  function loadApplicants() {
    var jobId = $('applicant-job').value;
    if (!jobId) { return Promise.resolve(); }
    return api.get('/api/recruiter/jobs/' + jobId + '/applications?size=50').then(function (page) {
      if (!page.content.length) { PM.render($('applicants-list'), h('p', { class: 'muted', text: 'No applications for this job yet.' })); return; }
      PM.render($('applicants-list'), h('div', { class: 'table-wrap card' }, h('table', {},
        h('thead', {}, h('tr', {}, ['Student', 'Branch', 'CGPA', 'Applied', 'Status', 'Update'].map(function (t) { return h('th', { text: t }); }))),
        h('tbody', {}, page.content.map(applicantRow)))));
    }).catch(PM.fail);
  }

  function applicantRow(a) {
    var select = h('select', { 'aria-label': 'New status' }, STATUSES.map(function (s) {
      return h('option', { value: s, text: s.replace(/_/g, ' '), selected: s === a.status });
    }));
    var remarks = h('input', { placeholder: 'Remarks (optional)', maxLength: 500, value: a.remarks || '', 'aria-label': 'Remarks' });
    var save = h('button', { class: 'btn small', type: 'button', text: 'Save' });
    save.addEventListener('click', function () {
      save.disabled = true;
      api.patch('/api/recruiter/applications/' + a.id + '/status', { status: select.value, remarks: remarks.value.trim() })
        .then(function () { PM.toast('Status updated', 'ok'); return loadApplicants(); })
        .catch(PM.fail).then(function () { save.disabled = false; });
    });
    return h('tr', {},
      h('td', {}, h('div', { text: a.studentName }), h('div', { class: 'muted', text: a.studentEmail })),
      h('td', { text: a.studentBranch }), h('td', { text: a.studentCgpa }), h('td', { text: PM.date(a.appliedAt) }),
      h('td', {}, PM.badge(a.status)),
      h('td', {}, h('div', { class: 'row' }, select, remarks, save)));
  }
  $('applicant-job').addEventListener('change', loadApplicants);

  // ------------------------------------------------------------------ start

  var show = PM.tabs(function (name) {
    if (name === 'jobs') { loadJobs(); }
    if (name === 'applicants') { loadApplicantJobs(); }
  });
  loadProfile().then(function () { show('jobs'); }).catch(PM.fail);
})();
