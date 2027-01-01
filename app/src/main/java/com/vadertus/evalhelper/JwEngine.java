package com.vadertus.evalhelper;

import android.webkit.CookieManager;

import org.json.JSONArray;
import org.json.JSONObject;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Calendar;

/**
 * 纯 HTTP 的教务访问层（不依赖 WebView）。
 * 只用于后台定时任务；前台仍然可以让页面跑 JS。
 */
public class JwEngine {

    public static final String BASE = "https://zhjw.smu.edu.cn";

    public static String cookie() {
        String c = CookieManager.getInstance().getCookie(BASE);
        return c == null ? "" : c;
    }

    public static String request(String path, String body) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(BASE + path).openConnection();
        conn.setRequestMethod(body == null ? "GET" : "POST");
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(25000);
        conn.setRequestProperty("Cookie", cookie());
        conn.setRequestProperty("Referer", BASE + "/new/student/ktpj");
        conn.setRequestProperty("X-Requested-With", "XMLHttpRequest");
        conn.setRequestProperty("User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Mobile Safari/537.36");
        conn.setInstanceFollowRedirects(true);
        if (body != null) {
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.getBytes(StandardCharsets.UTF_8));
            }
        }
        int code = conn.getResponseCode();
        InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
        return bos.toString("UTF-8");
    }

    public static boolean sessionAlive() {
        try {
            String r = request("/new/student/ktpj/xsktpjData", "jsrq=" + today() + "&page=1&rows=1&sort=jsrq,+jcdm2&order=desc");
            JSONObject j = new JSONObject(r);
            return !"-401".equals(j.optString("code"));
        } catch (Exception e) {
            return false;
        }
    }

    public static String nowStamp() {
        return new java.text.SimpleDateFormat("yyyy-MM-ddHH:mm:ss", java.util.Locale.US)
                .format(new java.util.Date());
    }

    public static String today() {
        Calendar c = Calendar.getInstance();
        return String.format("%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    private static String semesterOverride = null;

    /** 按开学月份推：8-12 月是当年秋学期(01)，1 月仍是上一年的秋学期，2-7 月是春学期(02) */
    private static String rawSemester() {
        Calendar c = Calendar.getInstance();
        int y = c.get(Calendar.YEAR);
        int m = c.get(Calendar.MONTH) + 1;
        if (m >= 8) return y + "01";
        if (m == 1) return (y - 1) + "01";
        return (y - 1) + "02";
    }

    public static String semesterCode() {
        return semesterOverride != null ? semesterOverride : rawSemester();
    }

    /** 拉课程评价列表，返回带结构的任务数组 */
    public static JSONArray fetchTasks() throws Exception {
        String xnxqdm = semesterCode();
        String body = "xnxqdm=" + xnxqdm + "&primarySort=+kcbh+asc&page=1&rows=80&sort=kcbh&order=asc";
        JSONObject j = new JSONObject(request("/new/student/kcpj/xskcpjData", body));
        JSONArray rows = j.optJSONArray("rows");
        JSONArray out = new JSONArray();
        long now = System.currentTimeMillis();
        for (int i = 0; rows != null && i < rows.length(); i++) {
            JSONObject r = rows.getJSONObject(i);
            long t = parseTime(r.optString("jksj"));
            String status = r.optString("pjdm").isEmpty() ? (t > 0 && t <= now ? "pending" : "open") : "done";
            JSONObject o = new JSONObject();
            o.put("kcmc", r.optString("kcmc"));
            o.put("kcrwdm", r.optString("kcrwdm"));
            o.put("wjdm", r.optString("wjdm"));
            o.put("xnxqdm", r.optString("xnxqdm", xnxqdm));
            o.put("jksj", r.optString("jksj"));
            o.put("status", status);
            if ("pending".equals(status) || "open".equals(status)) {
                FormParsed fp = parseForm(r.optString("kcrwdm"), r.optString("wjdm"), o.optString("xnxqdm"));
                o.put("sig", fp.sig);
                o.put("meta", fp.meta);
            }
            out.put(o);
        }
        return out;
    }

    static long parseTime(String s) {
        try {
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            return f.parse(s).getTime();
        } catch (Exception e) {
            return 0;
        }
    }

    public static class FormParsed {
        public String sig = "";
        public JSONArray meta = new JSONArray();
        public String html = "";
    }

    public static FormParsed parseForm(String kcrwdm, String wjdm, String xnxqdm) {
        FormParsed fp = new FormParsed();
        try {
            String url = "/new/student/kcpj/pj.page?kcrwdm=" + kcrwdm + "&wjdm=" + wjdm + "&xnxqdm=" + xnxqdm;
            String html = request(url, null);
            fp.html = html;
            Document doc = Jsoup.parse(html);
            Elements qs = doc.select("div.question");
            StringBuilder sig = new StringBuilder();
            for (Element q : qs) {
                String tx = q.attr("data-txdm");
                if (sig.length() > 0) sig.append(",");
                sig.append(tx);
                JSONObject m = new JSONObject();
                m.put("t", tx);
                Element h3 = q.selectFirst("h3");
                String plain = h3 != null ? h3.text() : "";
                m.put("text", plain.length() > 40 ? plain.substring(0, 40) : plain);
                JSONArray opts = new JSONArray();
                if ("1".equals(tx)) {
                    Elements ins = q.select("input.radio.pjzb");
                    for (Element in : ins) opts.put(in.attr("data-mc"));
                }
                m.put("opts", opts);
                fp.meta.put(m);
            }
            fp.sig = sig.toString();
        } catch (Exception e) {
            fp.sig = "ERR";
        }
        return fp;
    }

    /** 按模板作答并提交，返回是否成功 */
    public static boolean submit(String kcmc, String kcrwdm, String wjdm, String xnxqdm, JSONArray answers) {
        try {
            String url = "/new/student/kcpj/pj.page?kcrwdm=" + kcrwdm + "&wjdm=" + wjdm + "&xnxqdm=" + xnxqdm;
            Document doc = Jsoup.parse(request(url, null));
            Elements qs = doc.select("div.question");
            JSONArray dt = new JSONArray();
            double wtpf = 0;

            for (int i = 0; i < qs.size(); i++) {
                Element q = qs.get(i);
                String tx = q.attr("data-txdm");
                String zbdm = q.attr("data-zbdm");
                Element h3 = q.selectFirst("h3");
                String zbmc = h3 != null ? h3.html() : "";
                JSONObject ans = answers != null && i < answers.length() ? answers.optJSONObject(i) : null;

                if ("5".equals(tx)) {
                    Element pj = q.selectFirst(".raty.pjzb");
                    if (pj == null) continue;
                    double fz = Double.parseDouble(pj.attr("data-fz"));
                    JSONArray opts = new JSONArray(pj.attr("data-wtxm"));
                    if (opts.length() == 0) continue;
                    int score = ans != null ? ans.optInt("score", 5) : 5;
                    if (score > opts.length()) score = opts.length();
                    JSONObject sel = opts.getJSONObject(score - 1);
                    double got = fz / opts.length() * score;
                    wtpf += got;
                    JSONObject d = new JSONObject();
                    d.put("txdm", "5");
                    d.put("zbdm", zbdm);
                    d.put("zbmc", zbmc);
                    d.put("zbxmdm", sel.optString("zbxmdm"));
                    d.put("fz", got);
                    StringBuilder stars = new StringBuilder();
                    for (int k = 0; k < score; k++) stars.append("★");
                    d.put("dtjg", stars.toString());
                    dt.put(d);
                } else if ("1".equals(tx)) {
                    Elements ins = q.select("input.radio.pjzb");
                    if (ins.isEmpty()) continue;
                    String want = ans != null ? ans.optString("match") : "";
                    Element target = null;
                    for (Element in : ins) {
                        if (!want.isEmpty() && want.equals(in.attr("data-mc"))) { target = in; break; }
                    }
                    if (target == null) {
                        int idx = ans != null ? ans.optInt("index", 0) : 0;
                        if (idx < 0 || idx >= ins.size()) idx = 0;
                        target = ins.get(idx);
                    }
                    JSONObject d = new JSONObject();
                    d.put("txdm", "1");
                    d.put("zbdm", zbdm);
                    d.put("zbmc", zbmc);
                    d.put("zbxmdm", target.attr("value"));
                    d.put("fz", 0);
                    d.put("dtjg", target.attr("data-mc"));
                    dt.put(d);
                } else if ("3".equals(tx)) {
                    String txt = ans != null ? ans.optString("text", "无") : "无";
                    JSONObject d = new JSONObject();
                    d.put("txdm", "3");
                    d.put("zbdm", zbdm);
                    d.put("zbmc", zbmc);
                    d.put("fz", 0);
                    d.put("dtjg", txt);
                    dt.put(d);
                }
            }

            String body = "xnxqdm=" + enc(xnxqdm) + "&wjdm=" + enc(wjdm) + "&kcrwdm=" + enc(kcrwdm)
                    + "&pfsm=" + enc("") + "&wtpf=" + wtpf + "&dt=" + enc(dt.toString());
            String resp = request("/new/student/kcpj/savePj", body);
            return new JSONObject(resp).optInt("code", -1) == 0;
        } catch (Exception e) {
            return false;
        }
    }

    static String enc(String s) {
        try {
            return java.net.URLEncoder.encode(s == null ? "" : s, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    /** 自检：不写任何数据，只读 */
    public static String selfCheck() {
        StringBuilder sb = new StringBuilder();
        try {
            String ck = cookie();
            sb.append("cookie: ").append(ck.isEmpty() ? "空" : (ck.length() + " 字符")).append("\n");
            if (ck.isEmpty()) return sb + "没有登录态，请先登录";
            boolean alive = sessionAlive();
            sb.append("session: ").append(alive ? "有效" : "失效").append("\n");
            JSONArray tasks = fetchTasks();
            int pending = 0, done = 0, notyet = 0;
            for (int i = 0; i < tasks.length(); i++) {
                String st = tasks.getJSONObject(i).optString("status");
                if ("pending".equals(st)) pending++;
                else if ("done".equals(st)) done++;
                else notyet++;
            }
            sb.append("课程: 共 ").append(tasks.length())
                    .append("，可评 ").append(pending)
                    .append("，已评 ").append(done)
                    .append("，未结课 ").append(notyet).append("\n");
            for (int i = 0; i < tasks.length(); i++) {
                JSONObject t = tasks.getJSONObject(i);
                if ("pending".equals(t.optString("status"))) {
                    sb.append("· ").append(t.optString("kcmc"))
                            .append(" 结构=").append(t.optString("sig"))
                            .append("\n");
                }
            }
        } catch (Exception e) {
            sb.append("ERR ").append(e.getMessage());
        }
        return sb.toString();
    }

    // ---------------- 课表 / 考试 ----------------

    public static JSONArray fetchWeek(int week) throws Exception {
        String body = "xnxqdm=" + semesterCode() + "&zc=" + week;
        JSONObject j = new JSONObject(request("/new/student/xsgrkb/getCalendarWeekDatas", body));
        JSONArray d = j.optJSONArray("data");
        return d != null ? d : new JSONArray();
    }

    public static JSONArray fetchTerm() throws Exception {
        String body = "xnxqdm=" + semesterCode() + "&zc=";
        JSONObject j = new JSONObject(request("/new/student/xsgrkb/getCalendarWeekDatas", body));
        JSONArray d = j.optJSONArray("data");
        return d != null ? d : new JSONArray();
    }

    private static long fmCache = 0;

    /** 第一周周一（毫秒）。从任意有 qsrq 的周反推，避免第 1 周没课就失效。 */
    public static long firstMondayMillis() {
        if (fmCache != 0) return fmCache;
        String base = rawSemester();
        String year = base.substring(0, 4);
        String[] cands;
        if (base.endsWith("01")) {
            cands = new String[]{ base, year + "02" };
        } else {
            cands = new String[]{ base, (Integer.parseInt(year) - 1) + "01" };
        }
        for (String sem : cands) {
            semesterOverride = sem;
            long fm = computeFirstMonday();
            if (fm != 0) {
                fmCache = fm;
                return fm;
            }
        }
        semesterOverride = null;
        return 0;
    }

    private static long computeFirstMonday() {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd");
        for (int w = 1; w <= 20; w++) {
            JSONArray rows;
            try {
                rows = fetchWeek(w);
            } catch (Exception e) {
                continue;
            }
            long best = Long.MAX_VALUE;
            for (int i = 0; i < rows.length(); i++) {
                JSONObject r = rows.optJSONObject(i);
                if (r == null) continue;
                String q = r.optString("qsrq");
                if (q.length() < 10) continue;
                try {
                    long t = f.parse(q.substring(0, 10)).getTime();
                    int xq = r.optInt("xq", 1);
                    t -= (xq - 1) * 86400000L;
                    if (t < best) best = t;
                } catch (Exception e) { }
            }
            if (best != Long.MAX_VALUE) {
                return best - (w - 1) * 7L * 86400000L;
            }
        }
        return 0;
    }

    public static int currentWeek() {
        long fm = firstMondayMillis();
        if (fm == 0) return 1;
        long now = System.currentTimeMillis();
        long days = (now - fm) / (24L * 3600 * 1000);
        int w = (int) (days / 7) + 1;
        if (w < 1) w = 1;
        if (w > 30) w = 30;
        return w;
    }

    /** 课程名 -> 网考号 */
    public static JSONObject examNumbers() {
        JSONObject map = new JSONObject();
        try {
            String body = "xnxqdm=" + semesterCode() + "&page=1&rows=200";
            JSONObject j = new JSONObject(request("/new/student/xskcrw/skrwDatas", body));
            JSONArray rows = j.optJSONArray("rows");
            for (int i = 0; rows != null && i < rows.length(); i++) {
                JSONObject r = rows.getJSONObject(i);
                String kc = r.optString("kcmc");
                String no = r.optString("xkh");
                if (no.isEmpty()) no = r.optString("xid");
                if (!kc.isEmpty() && !no.isEmpty()) map.put(kc, no);
            }
        } catch (Exception e) {
            // 拿不到就不显示
        }
        return map;
    }

    public static int startSection(JSONObject r) {
        try {
            String ps = r.optString("ps");
            if (!ps.isEmpty()) return Integer.parseInt(ps.trim());
            String jc = r.optString("jcdm");
            if (jc.length() >= 2) return Integer.parseInt(jc.substring(0, 2));
        } catch (Exception e) { }
        return 1;
    }

    public static int endSection(JSONObject r) {
        try {
            String pe = r.optString("pe");
            if (!pe.isEmpty()) return Integer.parseInt(pe.trim());
            String jc = r.optString("jcdm");
            if (jc.length() >= 2) return Integer.parseInt(jc.substring(jc.length() - 2));
        } catch (Exception e) { }
        return startSection(r);
    }

    // ---------------- 随堂评 ----------------

    public static JSONArray fetchKtpj(String date) throws Exception {
        JSONObject j = new JSONObject(request("/new/student/ktpj/xsktpjData", "jsrq=" + date));
        JSONArray rows = j.optJSONArray("rows");
        return rows != null ? rows : new JSONArray();
    }

    /** 取最近 backDays 天（含今天）的随堂评任务 */
    public static JSONArray fetchKtpjRange(int backDays) {
        JSONArray all = new JSONArray();
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US);
        java.util.Calendar c = java.util.Calendar.getInstance();
        for (int i = 0; i <= backDays; i++) {
            try {
                JSONArray rows = fetchKtpj(f.format(c.getTime()));
                for (int k = 0; k < rows.length(); k++) all.put(rows.getJSONObject(k));
            } catch (Exception e) { }
            c.add(java.util.Calendar.DAY_OF_MONTH, -1);
        }
        return all;
    }

    /** 自动评随堂：返回一句话总结 */
    public static String runKtpjAuto(int backDays) {
        int ok = 0, fail = 0;
        StringBuilder log = new StringBuilder();
        try {
            JSONArray rows = fetchKtpjRange(backDays);
            java.util.Set<String> done = new java.util.HashSet<>();
            String now = nowStamp();
            for (int i = 0; i < rows.length(); i++) {
                JSONObject r = rows.optJSONObject(i);
                if (r == null) continue;
                if (!r.optString("pjdm").isEmpty()) continue;
                if (r.optString("jksj").compareTo(now) > 0) continue;
                String key = r.optString("ktpj") + "|" + r.optString("teadm") + "|" + r.optString("dgksdm");
                if (!done.add(key)) continue;
                String err = submitKtpj(r);
                if (err == null) ok++;
                else {
                    fail++;
                    if (log.length() < 160) log.append(r.optString("kcmc")).append(":").append(err).append(" ");
                }
            }
        } catch (Exception e) {
            log.append(e.getMessage());
        }
        return "随堂评 成功 " + ok + "，失败 " + fail + (log.length() == 0 ? "" : "（" + log + "）");
    }

    private static String between(String s, String a, String b) {
        int i = s.indexOf(a);
        if (i < 0) return "";
        i += a.length();
        int j = s.indexOf(b, i);
        if (j < 0) return "";
        return s.substring(i, j);
    }

    /** 提交一条随堂评（四星满分），返回 null 表示成功，否则是错误信息 */
    public static String submitKtpj(JSONObject row) {
        try {
            String teadm = row.optString("teadm");
            String dgksdm = row.optString("dgksdm");
            String ktpj = row.optString("ktpj");
            String path = "/new/student/ktpj/showXsktpjwj.page?pjlxdm=6&teadm=" + teadm
                    + "&dgksdm=" + dgksdm + "&wjdm=" + ktpj;
            String html = request(path, null);
            if (html == null || html.length() < 500) return "表单为空";

            String xnxqdm = between(html, "xnxqdm:'", "'");
            String teabh = between(html, "teabh:'", "'");
            String teaxm = between(html, "teaxm:'", "'");
            String kcrwdm = between(html, "kcrwdm:'", "'");
            String kcptdm = between(html, "kcptdm:'", "'");
            String kcdm = between(html, "kcdm:'", "'");
            String jxhjdm = between(html, "jxhjdm:'", "'");

            StringBuilder dt = new StringBuilder("[");
            double total = 0;
            int cnt = 0;
            int idx = 0;
            while (true) {
                int s = html.indexOf("<div class=\"question\"", idx);
                if (s < 0) break;
                int e = html.indexOf("<div class=\"question\"", s + 10);
                String chunk = e > 0 ? html.substring(s, e) : html.substring(s);
                idx = e > 0 ? e : html.length();

                String txdm = between(chunk, "data-txdm=\"", "\"");
                String zbdm = between(chunk, "data-zbdm=\"", "\"");
                String fzStr = between(chunk, "data-fz=\"", "\"");
                String wtxm = between(chunk, "data-wtxm='", "'");
                String h3 = between(chunk, "<h3>", "</h3>");
                h3 = h3.replaceAll("<[^>]+>", "").replace("&nbsp;", " ").trim();

                if ("1".equals(txdm)) {
                    java.util.regex.Matcher m = java.util.regex.Pattern
                            .compile("<input[^>]*type=\"radio\"[^>]*>").matcher(chunk);
                    String val = "", mc = "", fzS = "0";
                    while (m.find()) {
                        String tag = m.group();
                        String v = between(tag, "value=\"", "\"");
                        String c2 = between(tag, "data-mc=\"", "\"");
                        String f2 = between(tag, "data-fz=\"", "\"");
                        if (val.isEmpty()) { val = v; mc = c2; fzS = f2; }
                        if ("否".equals(c2)) { val = v; mc = c2; fzS = f2; break; }
                    }
                    if (!val.isEmpty()) {
                        double fz = 0;
                        try { fz = Double.parseDouble(fzS.trim()); } catch (Exception ex) { }
                        total += fz;
                        if (cnt > 0) dt.append(",");
                        dt.append("{\"txdm\":\"1\",")
                          .append("\"zbdm\":\"").append(zbdm).append("\",")
                          .append("\"zbmc\":").append(JSONObject.quote(h3)).append(",")
                          .append("\"zbxmdm\":\"").append(val).append("\",")
                          .append("\"fz\":").append(fz).append(",")
                          .append("\"dtjg\":").append(JSONObject.quote(mc)).append("}");
                        cnt++;
                    }
                    continue;
                }
                if (!"5".equals(txdm) || wtxm.isEmpty()) continue;
                JSONArray opts = new JSONArray(wtxm);
                if (opts.length() == 0) continue;
                JSONObject best = opts.optJSONObject(opts.length() - 1);
                double fz = 0;
                try { fz = Double.parseDouble(fzStr.trim()); } catch (Exception ex) { }
                total += fz;
                if (cnt > 0) dt.append(",");
                dt.append("{\"txdm\":\"5\",")
                  .append("\"zbdm\":\"").append(zbdm).append("\",")
                  .append("\"zbmc\":").append(JSONObject.quote(h3)).append(",")
                  .append("\"zbxmdm\":\"").append(best.optString("zbxmdm")).append("\",")
                  .append("\"fz\":").append(fz).append(",")
                  .append("\"dtjg\":\"★★★★★\"}");
                cnt++;
            }
            dt.append("]");
            if (cnt == 0) return "没有解析到题目";

            StringBuilder body = new StringBuilder();
            body.append("xnxqdm=").append(urlEnc(xnxqdm));
            body.append("&pjlxdm=6");
            body.append("&teadm=").append(urlEnc(teadm));
            body.append("&teabh=").append(urlEnc(teabh));
            body.append("&teaxm=").append(urlEnc(teaxm));
            body.append("&wjdm=").append(urlEnc(ktpj));
            body.append("&kcrwdm=").append(urlEnc(kcrwdm));
            body.append("&kcptdm=").append(urlEnc(kcptdm));
            body.append("&kcdm=").append(urlEnc(kcdm));
            body.append("&dgksdm=").append(urlEnc(dgksdm));
            body.append("&jxhjdm=").append(urlEnc(jxhjdm));
            body.append("&wtpf=").append(String.format(java.util.Locale.US, "%.2f", total));
            body.append("&pfsm=");
            body.append("&dt=").append(urlEnc(dt.toString()));

            String res = request("/new/student/ktpj/savePj", body.toString());
            if (res == null || res.isEmpty()) return "无返回";
            JSONObject j = new JSONObject(res);
            int code = j.optInt("code", -1);
            if (code == 0 || code == 200) return null;
            return res.length() > 120 ? res.substring(0, 120) : res;
        } catch (Exception e) {
            return String.valueOf(e.getMessage());
        }
    }

    private static String urlEnc(String s) {
        try {
            return java.net.URLEncoder.encode(s == null ? "" : s, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }
}










