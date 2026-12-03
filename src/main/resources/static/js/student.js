/* Student dashboard: browse/apply for jobs, track applications, take mock interviews. */
(function () {
  'use strict';
  var PM = window.PM, h = PM.h, api = PM.api;
  var user = PM.requireRole('STUDENT');
  if (!user) { return; }

  function $(id) { return document.getElementById(id); }
  var jobQuery = '';
  var appliedJobIds = {};          // jobId -> true, so the Apply button can show "Applied"

  // ------------------------------------------------------------------ jobs

  function loadApplied() {
    return api.get('/api/student/applications?size=50').then(function (page) {
      appliedJobIds = {};
      page.content.forEach(function (a) { appliedJobIds[a.jobId] = true; });
    });
  }

  function loadJobs(page) {
    var url = '/api/jobs?page=' + (page || 0) + '&size=9' + (jobQuery ? '&q=' + encodeURIComponent(jobQuery) : '');
    return Promise.all([loadApplied(), api.get(url)]).then(function (results) {
      var data = results[1];
      PM.render($('jobs-list'), data.content.length ? data.content.map(jobCard) : h('p', { class: 'muted', text: 'No open jobs found.' }));
      PM.render($('jobs-pager'), PM.pager(data, loadJobs));
    }).catch(PM.fail);
  }

  function jobCard(job) {
    var salary = job.salaryMin || job.salaryMax
      ? (PM.money(job.salaryMin) || '?') + ' - ' + (PM.money(job.salaryMax) || '?') : null;
    var applied = appliedJobIds[job.id];
    var button = h('button', { class: 'btn small', type: 'button', disabled: applied, text: applied ? 'Applied' : 'Apply' });
    button.addEventListener('click', function () {
      button.disabled = true;
      api.post('/api/student/applications', { jobId: job.id }).then(function () {
        button.textContent = 'Applied';
        appliedJobIds[job.id] = true;
        PM.toast('Application submitted for ' + job.title, 'ok');
      }).catch(function (err) { button.disabled = false; PM.fail(err); });
    });
    return h('div', { class: 'card' },
      h('h3', { text: job.title }),
      h('div', { class: 'muted', text: job.companyName + (job.location ? ' - ' + job.location : '') }),
      h('div', { class: 'meta' },
        h('span', { text: job.jobType.replace('_', ' ') }),
        salary && h('span', { text: 'Salary: ' + salary }),
        h('span', { text: 'Min CGPA: ' + job.minCgpa }),
        job.deadline && h('span', { text: 'Apply by ' + PM.date(job.deadline) })),
      job.eligibleBranches && h('div', { class: 'meta' }, h('span', { text: 'Branches: ' + job.eligibleBranches })),
      h('p', { text: job.description.length > 220 ? job.description.slice(0, 220) + '...' : job.description }),
      h('div', {}, button));
  }

  $('job-search').addEventListener('submit', function (event) {
    event.preventDefault();
    jobQuery = $('job-q').value.trim();
    loadJobs(0);
  });

  // ------------------------------------------------------------------ applications

  function loadApplications() {
    return api.get('/api/student/applications?size=50').then(function (page) {
      if (!page.content.length) {
        PM.render($('applications-list'), h('p', { class: 'muted', text: 'You have not applied for any job yet.' }));
        return;
      }
      PM.render($('applications-list'), h('div', { class: 'table-wrap card' }, h('table', {},
        h('thead', {}, h('tr', {}, ['Job', 'Company', 'Status', 'Remarks', 'Applied on'].map(function (t) { return h('th', { text: t }); }))),
        h('tbody', {}, page.content.map(function (a) {
          return h('tr', {},
            h('td', { text: a.jobTitle }), h('td', { text: a.companyName }),
            h('td', {}, PM.badge(a.status)), h('td', { text: a.remarks || '-' }), h('td', { text: PM.date(a.appliedAt) }));
        })))));
    }).catch(PM.fail);
  }

  // ------------------------------------------------------------------ mock interview

  var timerHandle = null;
  var spent = {};            // questionId -> milliseconds the answer box had focus
  var focusSince = {};       // questionId -> timestamp when focus started

  function stopTimer() { if (timerHandle) { clearInterval(timerHandle); timerHandle = null; } }

  function startInterview() {
    var category = $('iv-category').value;
    var body = { count: Number($('iv-count').value) };
    if (category) { body.category = category; }
    $('iv-start').disabled = true;
    api.post('/api/student/interviews', body).then(showSession).catch(PM.fail)
      .then(function () { $('iv-start').disabled = false; });
  }

  /** The interview in progress: questions, countdown, submit. */
  function showSession(interview) {
    stopTimer();
    spent = {}; focusSince = {};
    $('interview-start').classList.add('hidden');
    var remaining = interview.remainingSeconds;
    var timerEl = h('span', { class: 'timer', text: format(remaining) });
    var submitBtn = h('button', { class: 'btn', type: 'button', text: 'Submit answers' });
    var boxes = {};

    var questionCards = interview.questions.map(function (q, index) {
      var box = h('textarea', { id: 'answer-' + q.questionId, maxLength: 4000, 'aria-label': 'Answer to question ' + (index + 1) });
      boxes[q.questionId] = box;
      box.addEventListener('focus', function () { focusSince[q.questionId] = Date.now(); });
      box.addEventListener('blur', function () { closeFocus(q.questionId); });
      return h('div', { class: 'card question' },
        h('div', { class: 'row between' },
          h('strong', { text: 'Question ' + (index + 1) + ' of ' + interview.questions.length }),
          h('span', {}, PM.badge(q.category), ' ', h('span', { class: 'muted', text: q.difficulty + ' - suggested ' + q.timeLimitSec + 's' }))),
        h('p', { text: q.questionText }), box);
    });

    var done = false;
    function submit() {
      if (done) { return; }
      done = true; stopTimer(); submitBtn.disabled = true;
      var answers = interview.questions.map(function (q) {
        closeFocus(q.questionId);
        var text = boxes[q.questionId].value.trim();
        var seconds = Math.round((spent[q.questionId] || 0) / 1000);
        return { questionId: q.questionId, answerText: text, timeTakenSec: text ? seconds : null };
      });
      api.post('/api/student/interviews/' + interview.id + '/submit', { answers: answers })
        .then(function (result) { showResult(result); loadHistory(); })
        .catch(function (err) {
          PM.fail(err);
          // time over or already submitted: show what the server says now
          return api.get('/api/student/interviews/' + interview.id).then(function (current) {
            if (current.status === 'IN_PROGRESS') { done = false; submitBtn.disabled = false; stopTimer(); startTicking(); }
            else { showResult(current); loadHistory(); }
          });
        }).catch(PM.fail);
    }
    submitBtn.addEventListener('click', submit);

    function startTicking() {
      timerHandle = setInterval(function () {
        remaining -= 1;
        timerEl.textContent = format(remaining);
        timerEl.classList.toggle('low', remaining <= 60);
        if (remaining <= 0) { submit(); }
      }, 1000);
    }
    startTicking();

    PM.render($('interview-main'),
      h('div', { class: 'card row between' },
        h('div', {}, h('strong', { text: 'Interview in progress' }),
          h('div', { class: 'muted', text: 'Answer in your own words. Submit before the timer ends.' })),
        h('div', {}, h('div', { class: 'muted', text: 'Time left' }), timerEl)),
      questionCards,
      h('p', {}, submitBtn));
    window.scrollTo(0, 0);
  }

  function closeFocus(questionId) {
    if (focusSince[questionId]) {
      spent[questionId] = (spent[questionId] || 0) + (Date.now() - focusSince[questionId]);
      focusSince[questionId] = 0;
    }
  }

  function format(seconds) {
    var s = Math.max(0, seconds);
    return String(Math.floor(s / 60)).padStart(2, '0') + ':' + String(s % 60).padStart(2, '0');
  }

  /** Final score, feedback and per-question breakdown of a finished interview. */
  function showResult(interview) {
    stopTimer();
    $('interview-start').classList.add('hidden');
    if (interview.status !== 'COMPLETED') {
      PM.render($('interview-main'), h('div', { class: 'card' },
        h('h3', {}, 'Interview ', PM.badge(interview.status)),
        h('p', { class: 'muted', text: 'This interview was not completed, so it has no score.' }),
        backButton()));
      return;
    }
    var score = Number(interview.overallScore);
    var tone = score >= 70 ? 'good' : score >= 45 ? 'fair' : 'poor';
    PM.render($('interview-main'),
      h('div', { class: 'card' },
        h('div', { class: 'row between' },
          h('div', {}, h('div', { class: 'muted', text: 'Overall score' }), h('div', { class: 'score-big ' + tone, text: score.toFixed(1) + '%' })),
          backButton()),
        h('p', { text: interview.overallFeedback })),
      interview.questions.map(function (q, i) {
        return h('div', { class: 'card question' },
          h('div', { class: 'row between' },
            h('strong', { text: 'Q' + (i + 1) + '. ' + q.questionText }),
            h('strong', { text: Number(q.totalScore).toFixed(1) + ' / 100' })),
          h('div', { class: 'breakdown' },
            h('span', { text: 'Keywords ' + Number(q.keywordScore).toFixed(1) + '/50' }),
            h('span', { text: 'Completeness ' + Number(q.completenessScore).toFixed(1) + '/20' }),
            h('span', { text: 'Clarity ' + Number(q.clarityScore).toFixed(1) + '/15' }),
            h('span', { text: 'Time ' + Number(q.timeScore).toFixed(1) + '/15' })),
          h('p', {}, h('strong', { text: 'Feedback: ' }), q.feedback),
          h('div', { class: 'muted', text: 'Your answer' }),
          h('div', { class: 'answer-text', text: q.answerText || '(no answer)' }),
          h('div', { class: 'muted', text: 'Model answer' }),
          h('div', { class: 'model', text: q.modelAnswer || '-' }));
      }));
    window.scrollTo(0, 0);
  }

  function backButton() {
    return h('button', { class: 'btn secondary', type: 'button', text: 'Back to interviews', onclick: function () {
      PM.clear($('interview-main'));
      $('interview-start').classList.remove('hidden');
      loadHistory();
    } });
  }

  function loadHistory() {
    return api.get('/api/student/interviews?size=20').then(function (page) {
      if (!page.content.length) { PM.render($('interview-history'), h('p', { class: 'muted', text: 'No interviews yet.' })); return; }
      PM.render($('interview-history'), h('div', { class: 'card' }, h('h3', { text: 'Interview history' }),
        h('div', { class: 'table-wrap' }, h('table', {},
          h('thead', {}, h('tr', {}, ['Started', 'Type', 'Questions', 'Status', 'Score', ''].map(function (t) { return h('th', { text: t }); }))),
          h('tbody', {}, page.content.map(function (i) {
            return h('tr', {},
              h('td', { text: PM.dateTime(i.startedAt) }), h('td', { text: i.interviewType }), h('td', { text: i.questionCount }),
              h('td', {}, PM.badge(i.status)),
              h('td', { text: i.overallScore === null || i.overallScore === undefined ? '-' : Number(i.overallScore).toFixed(1) + '%' }),
              h('td', {}, h('button', { class: 'btn secondary small', type: 'button', text: i.status === 'IN_PROGRESS' ? 'Resume' : 'View', onclick: function () {
                api.get('/api/student/interviews/' + i.id).then(function (iv) { if (iv.status === 'IN_PROGRESS') { showSession(iv); } else { showResult(iv); } }).catch(PM.fail);
              } })));
          }))))));
    }).catch(PM.fail);
  }

  $('iv-start').addEventListener('click', startInterview);

  var show = PM.tabs(function (name) {
    if (name === 'jobs') { loadJobs(0); }
    if (name === 'applications') { loadApplications(); }
    if (name === 'interview') { loadHistory(); }
  });
  show('jobs');
})();
