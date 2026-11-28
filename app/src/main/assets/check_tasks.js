(function () {
  'use strict';
  function post(o) { try { AndroidBridge.post(JSON.stringify(o)); } catch (e) {} }
  function q(s) { return encodeURIComponent(s); }

  async function api(path, body) {
    var r = await fetch(path, {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8', 'X-Requested-With': 'XMLHttpRequest' },
      body: body
    });
    var t = await r.text();
    try { return JSON.parse(t); } catch (e) { return { raw: t.slice(0, 200) }; }
  }

  function semesterCode() {
    var d = new Date();
    var y = d.getFullYear(), m = d.getMonth() + 1;
    return m >= 8 ? (y + '01') : ((y - 1) + '02');
  }

  (async function () {
    try {
      var xnxqdm = semesterCode();
      var kc = await api('/new/student/kcpj/xskcpjData',
        'xnxqdm=' + xnxqdm + '&primarySort=+kcbh+asc&page=1&rows=60&sort=kcbh&order=asc');
      var rows = kc.rows || [];
      var keys = rows.length ? Object.keys(rows[0]).join(',') : '';

      var today = new Date();
      var ymd = today.getFullYear() + '-' + ('0' + (today.getMonth() + 1)).slice(-2) + '-' + ('0' + today.getDate()).slice(-2);
      var kt = await api('/new/student/ktpj/xsktpjData', 'jsrq=' + ymd + '&page=1&rows=60&sort=jsrq,+jcdm2&order=desc');
      var ktRows = kt.rows || [];

      post({
        type: 'tasks',
        xnxqdm: xnxqdm,
        kcpjTotal: rows.length,
        kcpjKeys: keys,
        kcpjSample: rows.length ? rows[0] : null,
        ktpjTotal: ktRows.length,
        ktpjSample: ktRows.length ? ktRows[0] : null
      });
    } catch (e) {
      post({ type: 'error', msg: String(e && e.message ? e.message : e) });
    }
  })();
})();
