(function () {
  'use strict';
  function post(o) { try { AndroidBridge.post(JSON.stringify(o)); } catch (e) {} }
  function enc(s) { return encodeURIComponent(String(s == null ? '' : s)); }

  async function submitOne(task) {
    var url = '/new/student/kcpj/pj.page?kcrwdm=' + enc(task.kcrwdm)
      + '&wjdm=' + enc(task.wjdm) + '&xnxqdm=' + enc(task.xnxqdm);
    var resp = await fetch(url);
    var html = await resp.text();
    var doc = new DOMParser().parseFromString(html, 'text/html');
    var qs = doc.querySelectorAll('div.question');
    if (!qs.length) return { kcmc: task.kcmc, ok: false, msg: '表单为空' };

    var dt = [], wtpf = 0;
    for (var i = 0; i < qs.length; i++) {
      var el = qs[i];
      var txdm = el.getAttribute('data-txdm');
      var zbdm = el.getAttribute('data-zbdm');
      var h3 = el.querySelector('h3');
      var zbmc = h3 ? h3.innerHTML : '';
      var plain = h3 ? h3.textContent : '';

      if (txdm === '5') {
        var pj = el.querySelector('.raty.pjzb');
        if (!pj) continue;
        var fz = parseFloat(pj.getAttribute('data-fz') || '0');
        var opts = JSON.parse(pj.getAttribute('data-wtxm') || '[]');
        if (!opts.length) continue;
        var score = 5;
        var sel = opts[Math.min(score, opts.length) - 1];
        var got = fz / opts.length * score;
        wtpf += got;
        dt.push({ txdm: '5', zbdm: zbdm, zbmc: zbmc, zbxmdm: sel.zbxmdm, fz: got, dtjg: '★★★★★' });
      } else if (txdm === '1') {
        var inputs = el.querySelectorAll('input.radio.pjzb');
        var want = /职务/.test(plain) ? '无职务'
          : /学习要求/.test(plain) ? '按要求完成了学习'
            : /比例/.test(plain) ? '课程学时30%以内' : '';
        var target = null;
        for (var k = 0; k < inputs.length; k++) {
          if (inputs[k].getAttribute('data-mc') === want) target = inputs[k];
        }
        if (!target && inputs.length) target = inputs[0];
        if (target) {
          dt.push({ txdm: '1', zbdm: zbdm, zbmc: zbmc, zbxmdm: target.value, fz: 0, dtjg: target.getAttribute('data-mc') });
        }
      } else if (txdm === '3') {
        dt.push({ txdm: '3', zbdm: zbdm, zbmc: zbmc, fz: 0, dtjg: '无' });
      }
    }

    var body = new URLSearchParams();
    body.set('xnxqdm', task.xnxqdm);
    body.set('wjdm', task.wjdm);
    body.set('kcrwdm', task.kcrwdm);
    body.set('pfsm', '');
    body.set('wtpf', String(wtpf));
    body.set('dt', JSON.stringify(dt));

    var r2 = await fetch('/new/student/kcpj/savePj', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8',
        'X-Requested-With': 'XMLHttpRequest'
      },
      body: body.toString()
    });
    var t = await r2.text();
    var ok = false;
    try { ok = JSON.parse(t).code === 0; } catch (e) {}
    return { kcmc: task.kcmc, ok: ok, wtpf: wtpf, msg: t.slice(0, 120) };
  }

  (async function () {
    var tasks = window.__TASKS__ || [];
    var results = [];
    for (var i = 0; i < tasks.length; i++) {
      var res;
      try {
        res = await submitOne(tasks[i]);
      } catch (e) {
        res = { kcmc: tasks[i].kcmc, ok: false, msg: String(e && e.message ? e.message : e) };
      }
      results.push(res);
      post({ type: 'progress', done: i + 1, total: tasks.length, last: tasks[i].kcmc, ok: res.ok });
      await new Promise(function (r) { setTimeout(r, 800); });
    }
    post({ type: 'result', results: results });
  })();
})();
