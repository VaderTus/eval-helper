(function () {
  'use strict';
  function post(o) { try { AndroidBridge.post(JSON.stringify(o)); } catch (e) {} }
  function enc(s) { return encodeURIComponent(String(s == null ? '' : s)); }

  async function api(path, body) {
    var r = await fetch(path, {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8', 'X-Requested-With': 'XMLHttpRequest' },
      body: body
    });
    var t = await r.text();
    try { return JSON.parse(t); } catch (e) { return { rows: [] }; }
  }

  function semesterCode() {
    var d = new Date(), y = d.getFullYear(), m = d.getMonth() + 1;
    return m >= 8 ? (y + '01') : ((y - 1) + '02');
  }

  function parseTime(s) {
    if (!s) return 0;
    var t = new Date(String(s).replace(/-/g, '/')).getTime();
    return isNaN(t) ? 0 : t;
  }

  async function formMeta(row) {
    try {
      var url = '/new/student/kcpj/pj.page?kcrwdm=' + enc(row.kcrwdm)
        + '&wjdm=' + enc(row.wjdm) + '&xnxqdm=' + enc(row.xnxqdm);
      var html = await (await fetch(url)).text();
      var doc = new DOMParser().parseFromString(html, 'text/html');
      var qs = doc.querySelectorAll('div.question');
      var types = [], meta = [];
      for (var i = 0; i < qs.length; i++) {
        var el = qs[i];
        var t = el.getAttribute('data-txdm');
        types.push(t);
        var h3 = el.querySelector('h3');
        var plain = h3 ? h3.textContent.replace(/\s+/g, ' ').trim().slice(0, 40) : '';
        var opts = [];
        if (t === '1') {
          var ins = el.querySelectorAll('input.radio.pjzb');
          for (var k = 0; k < ins.length; k++) opts.push(ins[k].getAttribute('data-mc') || '');
        }
        meta.push({ t: t, text: plain, opts: opts });
      }
      return { sig: types.join(','), meta: meta };
    } catch (e) {
      return { sig: '?', meta: [] };
    }
  }

  (async function () {
    try {
      var xnxqdm = semesterCode();
      var now = Date.now();

      var kc = await api('/new/student/kcpj/xskcpjData',
        'xnxqdm=' + xnxqdm + '&primarySort=+kcbh+asc&page=1&rows=80&sort=kcbh&order=asc');
      var rows = (kc.rows || []).map(function (r) {
        var t = parseTime(r.jksj);
        return {
          kcmc: r.kcmc || '', kcbh: r.kcbh || '', kcrwdm: r.kcrwdm || '',
          wjdm: r.wjdm || '', xnxqdm: r.xnxqdm || xnxqdm, jksj: r.jksj || '',
          status: r.pjdm ? 'done' : (t && t <= now ? 'pending' : 'notyet')
        };
      });

      for (var i = 0; i < rows.length; i++) {
        if (rows[i].status === 'pending') {
          var fm = await formMeta(rows[i]);
          rows[i].sig = fm.sig;
          rows[i].meta = fm.meta;
        }
      }

      post({ type: 'tasks', xnxqdm: xnxqdm, items: rows, ktpj: [] });
    } catch (e) {
      post({ type: 'error', msg: String(e && e.message ? e.message : e) });
    }
  })();
})();
