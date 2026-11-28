(function () {
  'use strict';

  function post(obj) {
    try { AndroidBridge.post(JSON.stringify(obj)); } catch (e) {}
  }
  function log(msg) { post({ type: 'log', msg: String(msg) }); }
  function sleep(ms) { return new Promise(function (r) { setTimeout(r, ms); }); }

  function waitFor(fn, timeout, interval) {
    interval = interval || 200;
    return new Promise(function (resolve, reject) {
      var t0 = Date.now();
      var timer = setInterval(function () {
        var v = null;
        try { v = fn(); } catch (e) {}
        if (v) { clearInterval(timer); resolve(v); }
        else if (Date.now() - t0 > timeout) { clearInterval(timer); reject(new Error('timeout')); }
      }, interval);
    });
  }

  function openCaptchaFrame() {
    var frames = document.querySelectorAll('iframe');
    for (var i = 0; i < frames.length; i++) {
      var src = frames[i].src || '';
      if (src.indexOf('/new/captcha') >= 0) {
        try { return frames[i].contentWindow; } catch (e) { return null; }
      }
    }
    return null;
  }

  function maskFromCanvas(ctx, w, h) {
    var data = ctx.getImageData(0, 0, w, h).data;
    var m = new Uint8Array(w * h);
    for (var i = 0, p = 0; i < w * h; i++, p += 4) {
      var r = data[p], g = data[p + 1], b = data[p + 2];
      var v = Math.max(r, Math.max(g, b));
      if (b > 45 && b > g + 12 && v > 60) m[i] = 1;
    }
    return m;
  }

  function erode(m, w, h, k) {
    var cur = m;
    for (var it = 0; it < k; it++) {
      var out = new Uint8Array(w * h);
      for (var y = 0; y < h; y++) {
        for (var x = 0; x < w; x++) {
          var ok = 1;
          for (var dy = -1; dy <= 1 && ok; dy++) {
            for (var dx = -1; dx <= 1 && ok; dx++) {
              var yy = y + dy, xx = x + dx;
              if (yy < 0 || yy >= h || xx < 0 || xx >= w || !cur[yy * w + xx]) ok = 0;
            }
          }
          out[y * w + x] = ok;
        }
      }
      cur = out;
    }
    return cur;
  }

  function dilate(m, w, h, k) {
    var cur = m;
    for (var it = 0; it < k; it++) {
      var out = new Uint8Array(w * h);
      for (var y = 0; y < h; y++) {
        for (var x = 0; x < w; x++) {
          var v = 0;
          for (var dy = -1; dy <= 1 && !v; dy++) {
            for (var dx = -1; dx <= 1 && !v; dx++) {
              var yy = y + dy, xx = x + dx;
              if (yy >= 0 && yy < h && xx >= 0 && xx < w && cur[yy * w + xx]) v = 1;
            }
          }
          out[y * w + x] = v;
        }
      }
      cur = out;
    }
    return cur;
  }

  function solve(bgImg, tplImg) {
    var W = bgImg.naturalWidth || 600, H = bgImg.naturalHeight || 360;
    var c = document.createElement('canvas');
    c.width = W; c.height = H;
    var ctx = c.getContext('2d');
    ctx.drawImage(bgImg, 0, 0);
    ctx.drawImage(tplImg, Math.floor((W - tplImg.naturalWidth) / 2), 0);
    var mask = maskFromCanvas(ctx, W, H);
    var thick = erode(mask, W, H, 2);

    var cx = W / 2, cy = H / 2, R = Math.min(W, H) / 2 - 80;
    var i, x, y, d;

    // 底边
    var yb = -1, xl = 0, xr = 0;
    for (y = Math.floor(cy + R * 0.4); y < H; y++) {
      var minx = 1e9, maxx = -1, cnt = 0;
      for (x = 0; x < W; x++) {
        if (!thick[y * W + x]) continue;
        d = Math.sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy));
        if (d <= R + 5) continue;
        cnt++; if (x < minx) minx = x; if (x > maxx) maxx = x;
      }
      if (cnt >= 40 && maxx - minx > (yb >= 0 ? xr - xl : -1)) {
        yb = y; xl = minx; xr = maxx;
      }
    }
    if (yb < 0) return null;

    // 顶点
    var apex = null;
    for (y = 0; y < Math.floor(cy - R * 0.5) && !apex; y++) {
      var sx = 0, n = 0;
      for (x = 0; x < W; x++) {
        if (!thick[y * W + x]) continue;
        if (Math.abs(x - cx) >= W * 0.25) continue;
        d = Math.sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy));
        if (d <= R + 5) continue;
        sx += x; n++;
      }
      if (n >= 3) apex = { x: sx / n, y: y };
    }
    if (!apex) return null;

    // 圆盘内笔画
    var inner = new Uint8Array(W * H);
    for (y = 0; y < H; y++) {
      for (x = 0; x < W; x++) {
        if (!thick[y * W + x]) continue;
        d = Math.sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy));
        if (d < R - 14) inner[y * W + x] = 1;
      }
    }
    inner = dilate(inner, W, H, 2);

    function coverage(deg) {
      var t = deg * Math.PI / 180, co = Math.cos(t), si = Math.sin(t);
      var total = 0, hit = 0;
      var lines = [[apex.x, apex.y, xl, yb], [apex.x, apex.y, xr, yb]];
      for (var li = 0; li < 2; li++) {
        var L = lines[li];
        var ax = L[0] - cx, ay = L[1] - cy, bx = L[2] - cx, by = L[3] - cy;
        var rax = ax * co - ay * si, ray = ax * si + ay * co;
        var rbx = bx * co - by * si, rby = bx * si + by * co;
        rax += cx; ray += cy; rbx += cx; rby += cy;
        for (var k = 1; k < 300; k++) {
          var px = rax + (rbx - rax) * k / 300;
          var py = ray + (rby - ray) * k / 300;
          var dd = (px - cx) * (px - cx) + (py - cy) * (py - cy);
          if (dd > (R - 16) * (R - 16)) continue;
          var xi = Math.round(px), yi = Math.round(py);
          if (xi < 0 || xi >= W || yi < 0 || yi >= H) continue;
          total++;
          if (inner[yi * W + xi]) hit++;
        }
      }
      return total ? hit / total : 0;
    }

    var bestDeg = 0, bestCov = -1, runner = 0;
    for (var deg = 0; deg < 360; deg++) {
      var cov = coverage(deg);
      if (cov > bestCov) { runner = bestCov; bestCov = cov; bestDeg = deg; }
    }
    return { phi: bestDeg, cover: bestCov, runner: runner, movex: ((360 - bestDeg) % 360) * 242 / 360 };
  }

  function fire(win, el, type, x, y) {
    var Ev = (win && win.MouseEvent) ? win.MouseEvent : MouseEvent;
    var ev = new Ev(type, { bubbles: true, cancelable: true, clientX: x, clientY: y, view: win });
    (el || win).dispatchEvent(ev);
  }

  async function main() {
    try {
      var acc = window.__ACC__ || '', pwd = window.__PWD__ || '';
      if (!acc) { post({ type: 'error', msg: '账号为空' }); return; }

      // 切到密码登录
      var tab = document.querySelector('.login-switch-item[data-mode="1"]');
      if (tab) tab.click();
      await sleep(600);

      var a = document.querySelector('#L_account');
      var p = document.querySelector('#L_pass');
      if (!a || !p) { post({ type: 'error', msg: '找不到登录表单' }); return; }
      a.value = acc; a.dispatchEvent(new Event('input', { bubbles: true }));
      p.value = pwd; p.dispatchEvent(new Event('input', { bubbles: true }));
      await sleep(200);
      var btn = document.querySelector('button[lay-filter="login"]');
      if (btn) btn.click();
      log('已点击登录，等待验证码');

      var win = await waitFor(openCaptchaFrame, 20000, 300);
      await waitFor(function () { return win.document && win.document.querySelector('#tianai-captcha-slider-move-btn'); }, 20000, 300);

      var bgImg = win.document.querySelector('#tianai-captcha-slider-bg-img');
      var tplImg = win.document.querySelector('#tianai-captcha-slider-move-img');
      await waitFor(function () { return bgImg && bgImg.complete && bgImg.naturalWidth > 0 && tplImg && tplImg.complete && tplImg.naturalWidth > 0; }, 10000, 200);

      var res = solve(bgImg, tplImg);
      if (!res) { post({ type: 'error', msg: '解算失败' }); return; }
      log('角度=' + res.phi + ' 覆盖率=' + res.cover.toFixed(3) + ' 位移=' + res.movex.toFixed(1));

      var sbtn = win.document.querySelector('#tianai-captcha-slider-move-btn');
      var r = sbtn.getBoundingClientRect();
      var x0 = r.x + r.width / 2, y0 = r.y + r.height / 2;
      fire(win, sbtn, 'mousedown', x0, y0);
      var steps = 25;
      for (var i = 1; i <= steps; i++) {
        await sleep(16);
        fire(win, win, 'mousemove', x0 + res.movex * i / steps, y0 + (Math.random() - 0.5));
      }
      fire(win, win, 'mouseup', x0 + res.movex, y0);
      post({ type: 'done', phi: res.phi, cover: res.cover, movex: res.movex });
    } catch (e) {
      post({ type: 'error', msg: String(e && e.message ? e.message : e) });
    }
  }

  main();
})();
