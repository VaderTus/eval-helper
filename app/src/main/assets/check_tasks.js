(function () {
  'use strict';
  function post(o) { try { AndroidBridge.post(JSON.stringify(o)); } catch (e) {} }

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

  (async function () {
    try {
      var xnxqdm = semesterCode();
      var now = Date.now();

      var kc = await api('/new/student/kcpj/xskcpjData',
        'xnxqdm=' + xnxqdm + '&primarySort=+kcbh+asc&page=1&rows=80&sort=kcbh&order=asc');
      var items = (kc.rows || []).map(function (r) {
        var t = parseTime(r.jksj);
        var status = r.pjdm ? 'done' : (t && t <= now ? 'pending' : 'notyet');
        return {
          kcmc: r.kcmc || '', kcbh: r.kcbh || '', kcrwdm: r.kcrwdm || '',
          wjdm: r.wjdm || '', xnxqdm: r.xnxqdm || xnxqdm, jksj: r.jksj || '', status: status
        };
      });

      var d = new Date();
      var ymd = d.getFullYear() + '-' + ('0' + (d.getMonth() + 1)).slice(-2) + '-' + ('0' + d.getDate()).slice(-2);
      var kt = await api('/new/student/ktpj/xsktpjData',
        'jsrq=' + ymd + '&page=1&rows=80&sort=jsrq,+jcdm2&order=desc');
      var ktpj = (kt.rows || []).map(function (r) {
        var t = parseTime(r.jksj);
        var status = r.pjdm ? 'done' : (t && t <= now ? 'pending' : 'notyet');
        return {
          kcmc: r.kcmc || '', teaxm: r.teaxm || '', jksj: r.jksj || '',
          pjdm: r.pjdm || '', dgksdm: r.dgksdm || '', teadm: r.teadm || '',
          ktpj: r.ktpj || '', kcrwdm: r.kcrwdm || '', status: status
        };
      });

      post({ type: 'tasks', xnxqdm: xnxqdm, items: items, ktpj: ktpj });
    } catch (e) {
      post({ type: 'error', msg: String(e && e.message ? e.message : e) });
    }
  })();
})();
