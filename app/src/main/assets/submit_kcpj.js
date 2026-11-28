(function () {
  'use strict';
  function post(o) { try { AndroidBridge.post(JSON.stringify(o)); } catch (e) {} }
  function enc(s) { return encodeURIComponent(String(s == null ? '' : s)); }

  function pickRadio(inputs, ans) {
    var list = [];
    for (var i = 0; i < inputs.length; i++) {
      list.push({
        el: inputs[i],
        mc: inputs[i].getAttribute('data-mc') || '',
        idx: i
      });
    }
    if (!list.length) return null;
    if (ans && ans.match) {
      for (var k = 0; k < list.length; k++) if (list[k].mc === ans.match) return list[k];
    }
    if (ans && typeof ans.index === 'number' && ans.index >= 0 && ans.index < list.length) return list[ans.index];
    return list[0];
  }

  async function submitOne(task) {
    var url = '/new/student/kcpj/pj.page?kcrwdm=' + enc(task.kcrwdm)
      + '&wjdm=' + enc(task.wjdm) + '&xnxqdm=' + enc(task.xnxqdm);
    var html = await (await fetch(url)).text();
    var doc = new DOMParser().parseFromString(html, 'text/html');
    var qs = doc.querySelectorAll('div.question');
    if (!qs.length) return { kcmc: task.kcmc, ok: false, msg: '表单为空' };

    var tpl = task.answers || [];
    var dt = [], wtpf = 0, warn = [];

    for (var i = 0; i < qs.length; i++) {
      var el = qs[i];
      var txdm = el.getAttribute('data-txdm');
      var zbdm = el.getAttribute('data-zbdm');
      var h3 = el.querySelector('h3');
      var zbmc = h3 ? h3.innerHTML : '';
      var ans = tpl[i] || null;

      if (txdm === '5') {
        var pj = el.querySelector('.raty.pjzb');
        if (!pj) continue;
        var fz = parseFloat(pj.getAttribute('data-fz') || '0');
        var opts = JSON.parse(pj.getAttribute('data-wtxm') || '[]');
        if (!opts.length) continue;
        var score = (ans && ans.score) ? ans.score : 5;
        if (score > opts.length) score = opts.length;
        var sel = opts[score - 1];
        var got = fz / opts.length * score;
        wtpf += got;
        dt.push({ txdm: '5', zbdm: zbdm, zbmc: zbmc, zbxmdm: sel.zbxmdm, fz: got, dtjg: '★★★★★'.slice(0, score) });
      } else if (txdm === '1') {
        var inputs = el.querySelectorAll('input.radio.pjzb');
        var target = pickRadio(inputs, ans);
        if (target) {
          dt.push({ txdm: '1', zbdm: zbdm, zbmc: zbmc, zbxmdm: target.el.value, fz: 0, dtjg: target.mc });
          if (ans && ans.match && target.mc !== ans.match && ans.index == null) {
            warn.push('第' + (i + 1) + '题未匹配到「' + ans.match + '」，用了「' + target.mc + '」');
          }
        }
      } else if (txdm === '3') {
        var txt = (ans && typeof ans.text === 'string') ? ans.text : '无';
        dt.push({ txdm: '3', zbdm: zbdm, zbmc: zbmc, fz: 0, dtjg: txt });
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
    return { kcmc: task.kcmc, ok: ok, wtpf: wtpf, msg: (ok ? '' : t.slice(0, 100)) + (warn.length ? ' ⚠ ' + warn.join('；') : '') };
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
