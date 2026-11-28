package com.vadertus.evalhelper;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {

    private static final String BASE = "https://zhjw.smu.edu.cn";
    private static final String LOGIN_URL = BASE + "/";
    private static final String HOME_URL = BASE + "/new/welcome.page?ui=new";
    private static final String PREFS = "eval_helper";

    private WebView webView;
    private TextView statusView;
    private TextView logView;
    private Button loginButton;
    private Button submitButton;
    private LinearLayout listBox;
    private SharedPreferences prefs;

    private boolean loginRequested = false;
    private boolean injected = false;
    private boolean loggedIn = false;

    private final List<TaskItem> items = new ArrayList<>();

    static class TaskItem {
        String kcmc, kcbh, kcrwdm, wjdm, xnxqdm, jksj, status, sig;
        JSONArray meta;
        CheckBox box;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        FrameLayout root = new FrameLayout(this);

        webView = new WebView(this);
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        webView.addJavascriptInterface(new Bridge(), "AndroidBridge");
        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                if (url == null) return;
                if (loginRequested && !injected && url.contains("zhjw.smu.edu.cn") && !url.contains("welcome.page")) {
                    injected = true;
                    injectLoginScript();
                } else if (url.contains("welcome.page")) {
                    loginRequested = false;
                    injected = false;
                    setLoggedIn(true);
                } else if (!loginRequested && url.endsWith("zhjw.smu.edu.cn/")) {
                    setLoggedIn(false);
                }
            }
        });
        root.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ScrollView panel = new ScrollView(this);
        panel.setBackgroundColor(Color.WHITE);
        panel.setFillViewport(true);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(24), dp(20), dp(20));

        TextView title = new TextView(this);
        title.setText("评课助手");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTextColor(Color.parseColor("#111111"));
        box.addView(title);

        statusView = new TextView(this);
        statusView.setText("检查中…");
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        statusView.setTextColor(Color.parseColor("#666666"));
        statusView.setPadding(0, dp(8), 0, dp(16));
        box.addView(statusView);

        loginButton = button("登录教务系统", v -> {
            if (loggedIn) doLogout();
            else startLogin();
        });
        box.addView(loginButton);

        box.addView(button("设置账号", v -> showSettings()));
        box.addView(button("检查待评", v -> checkTasks()));

        submitButton = button("一键评完所选", v -> confirmSubmit());
        submitButton.setEnabled(false);
        box.addView(submitButton);

        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        listBox.setPadding(0, dp(8), 0, dp(8));
        box.addView(listBox);

        logView = new TextView(this);
        logView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        logView.setTextColor(Color.parseColor("#333333"));
        logView.setPadding(0, dp(8), 0, 0);
        logView.setTextIsSelectable(true);
        box.addView(logView);

        panel.addView(box);
        root.addView(panel, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(root);
        webView.loadUrl(HOME_URL);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private Button button(String text, android.view.View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        b.setLayoutParams(lp);
        b.setOnClickListener(l);
        return b;
    }

    private void setStatus(String t) {
        runOnUiThread(() -> statusView.setText(t));
    }

    private void appendLog(String t) {
        runOnUiThread(() -> logView.setText(t));
    }

    private void setLoggedIn(boolean v) {
        runOnUiThread(() -> {
            loggedIn = v;
            if (v) {
                statusView.setText("已登录：" + prefs.getString("acc", ""));
                loginButton.setText("退出登录");
            } else {
                statusView.setText("未登录");
                loginButton.setText("登录教务系统");
            }
        });
    }

    private void startLogin() {
        String acc = prefs.getString("acc", "");
        if (acc.isEmpty()) {
            Toast.makeText(this, "请先设置账号密码", Toast.LENGTH_SHORT).show();
            showSettings();
            return;
        }
        loginRequested = true;
        injected = false;
        setStatus("正在登录…");
        webView.loadUrl(LOGIN_URL);
    }

    private void doLogout() {
        CookieManager.getInstance().removeAllCookies(null);
        CookieManager.getInstance().flush();
        setLoggedIn(false);
        items.clear();
        runOnUiThread(() -> {
            listBox.removeAllViews();
            submitButton.setEnabled(false);
        });
        webView.loadUrl(LOGIN_URL);
    }

    private void checkTasks() {
        if (!loggedIn) {
            Toast.makeText(this, "请先登录", Toast.LENGTH_SHORT).show();
            return;
        }
        setStatus("正在检查待评…");
        injectAsset("check_tasks.js");
    }

    // ---------- 模板 ----------

    private JSONArray loadTemplates() {
        try {
            return new JSONArray(prefs.getString("templates", "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void saveTemplates(JSONArray arr) {
        prefs.edit().putString("templates", arr.toString()).apply();
    }

    private JSONObject findTemplate(String sig) {
        JSONArray arr = loadTemplates();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject t = arr.optJSONObject(i);
            if (t != null && sig.equals(t.optString("sig"))) return t;
        }
        return null;
    }

    private void createTemplateDialog(String sig, JSONArray meta) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(12), dp(20), dp(8));

        TextView head = new TextView(this);
        head.setText("检测到新表单结构（" + (meta != null ? meta.length() : 0) + " 题）。\n星级固定 5 星、主观填「无」，请选择单选题答案：");
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        box.addView(head);

        List<Spinner> spinners = new ArrayList<>();
        List<Integer> spinnerIdx = new ArrayList<>();

        for (int i = 0; meta != null && i < meta.length(); i++) {
            JSONObject q = meta.optJSONObject(i);
            if (q == null) continue;
            if (!"1".equals(q.optString("t"))) continue;
            JSONArray opts = q.optJSONArray("opts");
            if (opts == null || opts.length() == 0) continue;

            TextView label = new TextView(this);
            label.setText("第 " + (i + 1) + " 题：" + q.optString("text"));
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            label.setPadding(0, dp(10), 0, 0);
            box.addView(label);

            String[] arr = new String[opts.length()];
            for (int k = 0; k < opts.length(); k++) arr[k] = opts.optString(k);

            Spinner sp = new Spinner(this);
            ArrayAdapter<String> ad = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, arr);
            sp.setAdapter(ad);
            box.addView(sp);
            spinners.add(sp);
            spinnerIdx.add(i);
        }

        ScrollView sc = new ScrollView(this);
        sc.addView(box);

        new AlertDialog.Builder(this)
                .setTitle("新建模板")
                .setView(sc)
                .setPositiveButton("保存模板", (d, w) -> {
                    try {
                        JSONObject tpl = new JSONObject();
                        tpl.put("sig", sig);
                        tpl.put("name", "模板 " + (sig.split(",").length) + " 题");
                        JSONArray answers = new JSONArray();
                        int sp = 0;
                        for (int i = 0; meta != null && i < meta.length(); i++) {
                            JSONObject q = meta.optJSONObject(i);
                            String t = q != null ? q.optString("t") : "5";
                            JSONObject a = new JSONObject();
                            if ("5".equals(t)) {
                                a.put("type", "star");
                                a.put("score", 5);
                            } else if ("1".equals(t)) {
                                a.put("type", "radio");
                                if (sp < spinners.size()) {
                                    int sel = spinners.get(sp).getSelectedItemPosition();
                                    JSONArray opts = q.optJSONArray("opts");
                                    a.put("match", opts != null ? opts.optString(sel) : "");
                                    a.put("index", sel);
                                }
                                sp++;
                            } else {
                                a.put("type", "textarea");
                                a.put("text", "无");
                            }
                            answers.put(a);
                        }
                        tpl.put("answers", answers);
                        JSONArray arr = loadTemplates();
                        arr.put(tpl);
                        saveTemplates(arr);
                        Toast.makeText(this, "模板已保存", Toast.LENGTH_SHORT).show();
                        checkTasks();
                    } catch (Exception e) {
                        Toast.makeText(this, "保存失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    // ---------- 提交 ----------

    private void confirmSubmit() {
        JSONArray tasks = new JSONArray();
        StringBuilder missing = new StringBuilder();
        for (TaskItem t : items) {
            if (t.box == null || !t.box.isChecked() || !"pending".equals(t.status)) continue;
            JSONObject tpl = findTemplate(t.sig);
            if (tpl == null) {
                missing.append(t.kcmc).append(" ");
                continue;
            }
            try {
                JSONObject o = new JSONObject();
                o.put("kcmc", t.kcmc);
                o.put("kcrwdm", t.kcrwdm);
                o.put("wjdm", t.wjdm);
                o.put("xnxqdm", t.xnxqdm);
                o.put("answers", tpl.optJSONArray("answers"));
                tasks.put(o);
            } catch (Exception e) {
                // ignore
            }
        }
        if (missing.length() > 0) {
            Toast.makeText(this, "这些课程还没有模板：" + missing, Toast.LENGTH_LONG).show();
            return;
        }
        if (tasks.length() == 0) {
            Toast.makeText(this, "没有勾选任何课程", Toast.LENGTH_SHORT).show();
            return;
        }
        final String taskJson = tasks.toString();
        new AlertDialog.Builder(this)
                .setTitle("确认提交")
                .setMessage("将提交 " + tasks.length() + " 门课程评价，提交后不可撤回，确定吗？")
                .setPositiveButton("提交", (d, w) -> {
                    setStatus("正在提交…");
                    submitButton.setEnabled(false);
                    try {
                        String script = "window.__TASKS__=" + taskJson + ";" + readAsset("submit_kcpj.js");
                        webView.evaluateJavascript(script, null);
                    } catch (Exception e) {
                        setStatus("读取脚本失败: " + e.getMessage());
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    // ---------- 脚本注入 ----------

    private void injectLoginScript() {
        String acc = prefs.getString("acc", "");
        String pwd = prefs.getString("pwd", "");
        try {
            String script = "window.__ACC__=" + JSONObject.quote(acc)
                    + ";window.__PWD__=" + JSONObject.quote(pwd) + ";" + readAsset("run_login.js");
            setStatus("正在自动过验证码…");
            webView.evaluateJavascript(script, null);
        } catch (Exception e) {
            setStatus("读取脚本失败: " + e.getMessage());
        }
    }

    private void injectAsset(String name) {
        try {
            webView.evaluateJavascript(readAsset(name), null);
        } catch (Exception e) {
            setStatus("读取脚本失败: " + e.getMessage());
        }
    }

    private String readAsset(String name) throws Exception {
        InputStream in = getAssets().open(name);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private void showSettings() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(16), dp(24), dp(8));

        TextView hint = new TextView(this);
        hint.setText("学号");
        box.addView(hint);

        EditText eAcc = new EditText(this);
        eAcc.setText(prefs.getString("acc", ""));
        box.addView(eAcc);

        TextView hint2 = new TextView(this);
        hint2.setText("密码");
        box.addView(hint2);

        EditText ePwd = new EditText(this);
        ePwd.setText(prefs.getString("pwd", ""));
        ePwd.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        box.addView(ePwd);

        new AlertDialog.Builder(this)
                .setTitle("账号设置")
                .setView(box)
                .setPositiveButton("保存", (d, w) -> {
                    prefs.edit()
                            .putString("acc", eAcc.getText().toString().trim())
                            .putString("pwd", ePwd.getText().toString())
                            .apply();
                    setStatus("账号已保存");
                })
                .setNegativeButton("取消", null)
                .show();
    }

    // ---------- 列表渲染 ----------

    private void renderTasks(JSONObject o) {
        try {
            JSONArray arr = o.optJSONArray("items");
            items.clear();
            listBox.removeAllViews();
            int pending = 0;
            Map<String, JSONArray> missingSigs = new HashMap<>();

            for (int i = 0; arr != null && i < arr.length(); i++) {
                JSONObject r = arr.getJSONObject(i);
                TaskItem t = new TaskItem();
                t.kcmc = r.optString("kcmc");
                t.kcbh = r.optString("kcbh");
                t.kcrwdm = r.optString("kcrwdm");
                t.wjdm = r.optString("wjdm");
                t.xnxqdm = r.optString("xnxqdm");
                t.jksj = r.optString("jksj");
                t.status = r.optString("status");
                t.sig = r.optString("sig", "");
                t.meta = r.optJSONArray("meta");

                CheckBox cb = new CheckBox(this);
                String label = t.kcmc + " · " + t.jksj;
                if ("done".equals(t.status)) {
                    cb.setText(label + "（已评）");
                    cb.setEnabled(false);
                } else if ("notyet".equals(t.status)) {
                    cb.setText(label + "（未结课）");
                    cb.setEnabled(false);
                } else {
                    boolean hasTpl = t.sig.isEmpty() || findTemplate(t.sig) != null;
                    cb.setText(label + (hasTpl ? "" : "（需新建模板）"));
                    cb.setChecked(hasTpl);
                    pending++;
                    if (!hasTpl && t.meta != null) missingSigs.put(t.sig, t.meta);
                }
                t.box = cb;
                items.add(t);
                listBox.addView(cb);
            }

            submitButton.setEnabled(pending > 0);
            statusView.setText("学期 " + o.optString("xnxqdm") + "｜可评 " + pending + " 门／共 " + items.size() + " 门");

            if (!missingSigs.isEmpty()) {
                String firstSig = missingSigs.keySet().iterator().next();
                createTemplateDialog(firstSig, missingSigs.get(firstSig));
            }
        } catch (Exception e) {
            setStatus("解析失败: " + e.getMessage());
        }
    }

    private void handlePost(String json) {
        try {
                JSONObject o = new JSONObject(json);
                String type = o.optString("type");
                if ("log".equals(type)) {
                    setStatus(o.optString("msg"));
                } else if ("done".equals(type)) {
                    setStatus("验证码已提交，等待登录…");
                } else if ("error".equals(type)) {
                    setStatus("失败：" + o.optString("msg"));
                } else if ("tasks".equals(type)) {
                    runOnUiThread(() -> renderTasks(o));
                } else if ("progress".equals(type)) {
                    setStatus("提交中 " + o.optInt("done") + "/" + o.optInt("total") + "：" + o.optString("last"));
                } else if ("result".equals(type)) {
                    JSONArray rs = o.optJSONArray("results");
                    int ok = 0, bad = 0;
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; rs != null && i < rs.length(); i++) {
                        JSONObject r = rs.getJSONObject(i);
                        boolean good = r.optBoolean("ok");
                        if (good) ok++; else bad++;
                        sb.append(good ? "✓ " : "✗ ").append(r.optString("kcmc"))
                                .append(good ? "（" + r.optInt("wtpf") + " 分）" : "：" + r.optString("msg"))
                                .append("\n");
                    }
                    setStatus("提交完成：成功 " + ok + "，失败 " + bad);
                    appendLog(sb.toString());
                    submitButton.setEnabled(false);
                    checkTasks();
                }
            } catch (Exception e) {
                setStatus("bridge: " + json);
            }
    }

    public class Bridge {
        @JavascriptInterface
        public void post(String json) {
            runOnUiThread(() -> handlePost(json));
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
