package com.vadertus.evalhelper;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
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
import android.widget.ImageView;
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

    private int primary, onPrimary, bgColor, cardColor, lineColor, textColor, subColor;

    private void applyThemeColors() {
        primary = Themes.primary();
        onPrimary = Themes.onPrimary();
        bgColor = Themes.bg();
        cardColor = Themes.card();
        lineColor = Themes.line();
        textColor = Themes.text();
        subColor = Themes.sub();
    }
    private WebView webView;
    private FrameLayout content;
    private SharedPreferences prefs;

    private boolean loginRequested = false;
    private boolean injected = false;
    private boolean loggedIn = false;
    private LinearLayout ktpjBox;
    private TextView ktpjStatus;
    private boolean autoLogging = false;
    private long lastLoginAttempt = 0;
    private static java.lang.ref.WeakReference<MainActivity> CURRENT;

    public static void requestAutoLogin() {
        MainActivity a = CURRENT != null ? CURRENT.get() : null;
        if (a != null) a.runOnUiThread(a::attemptAutoLogin);
    }

    private void attemptAutoLogin() {
        if (loggedIn || autoLogging) return;
        if (System.currentTimeMillis() - lastLoginAttempt < 30 * 60 * 1000L) return;
        lastLoginAttempt = System.currentTimeMillis();
        autoLogging = true;
        startLogin();
    }

    private final List<TaskItem> items = new ArrayList<>();
    private int currentTab = 0;

    static class TaskItem {
        String kcmc, kcbh, kcrwdm, wjdm, xnxqdm, jksj, status, sig;
        JSONArray meta;
        CheckBox box;
    }

    @Override
    protected void onResume() {
        super.onResume();
        CURRENT = new java.lang.ref.WeakReference<>(this);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        applyThemeColors();

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(bgColor);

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

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(bgColor);

        content = new FrameLayout(this);
        shell.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackgroundColor(cardColor);
        nav.setPadding(0, dp(6), 0, dp(6));
        String[] tabs = {"今日", "课表", "评课", "设置"};
        int[] icons = {R.drawable.ic_today, R.drawable.ic_calendar, R.drawable.ic_edit, R.drawable.ic_settings};
        for (int i = 0; i < tabs.length; i++) {
            final int idx = i;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(0, dp(8), 0, dp(6));

            ImageView iv = new ImageView(this);
            iv.setImageResource(icons[i]);
            iv.setColorFilter(i == 0 ? primary : subColor);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(22), dp(22));
            iv.setLayoutParams(ilp);
            item.addView(iv);

            TextView t = new TextView(this);
            t.setText(tabs[i]);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            t.setTextColor(i == 0 ? primary : subColor);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(3), 0, 0);
            item.addView(t, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            navIcons.add(iv);
            navLabels.add(t);

            item.setOnClickListener(v -> { if (idx != currentTab) switchTab(idx); });
            nav.addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        shell.addView(nav, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        this.nav = nav;

        root.addView(shell, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(root);
        switchTab(0);
        webView.loadUrl(HOME_URL);
    }

    private LinearLayout nav;
    private final java.util.List<ImageView> navIcons = new java.util.ArrayList<>();
    private final java.util.List<TextView> navLabels = new java.util.ArrayList<>();

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable round(int color, int radius, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        if (strokeColor != 0) g.setStroke(dp(1), strokeColor);
        return g;
    }

    private TextView title(String text, int size, int color) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        t.setTextColor(color);
        t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(cardColor, 16, lineColor));
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(16), dp(8), dp(16), dp(8));
        c.setLayoutParams(lp);
        return c;
    }

    private TextView primaryButton(String text, View.OnClickListener l) {
        TextView b = new TextView(this);
        b.setText(text);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTextColor(primary);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(12), dp(12), dp(12), dp(12));
        b.setBackground(round(Themes.mix(cardColor, primary, 0.12f), 12, 0));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        b.setLayoutParams(lp);
        return b;
    }

    private void switchTab(int idx) {
        currentTab = idx;
        if (nav != null) nav.setBackgroundColor(cardColor);
        if (content != null) content.setBackgroundColor(bgColor);
        for (int i = 0; i < navLabels.size(); i++) {
            navLabels.get(i).setTextColor(i == idx ? primary : subColor);
            navIcons.get(i).setColorFilter(i == idx ? primary : subColor);
        }
        content.removeAllViews();
        if (idx == 0) buildTodayTab();
        else if (idx == 1) buildTimetableTab();
        else if (idx == 2) buildEvalTab();
        else buildSettingsTab();
    }

    // ---------------- 评教 ----------------

    private TextView statusView;
    private LinearLayout listBox;
    private TextView submitButton;

    private void buildEvalTab() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        ScrollView sc = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(12), 0, dp(12));

        box.addView(buildTemplateCard());
        box.addView(buildTimerCard());
        box.addView(buildCheckCard());
        box.addView(buildKtpjCard());
        box.addView(buildKcpjCard());

        sc.addView(box);
        root.addView(sc, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setPadding(dp(20), dp(8), dp(20), dp(10));
        footer.setBackgroundColor(bgColor);
        submitButton = primaryButton("一键评完所选", v -> confirmSubmit());
        submitButton.setEnabled(false);
        footer.addView(submitButton);
        root.addView(footer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        content.addView(root);
        renderList();
    }

    private void renderList() {
        if (listBox == null) return;
        listBox.removeAllViews();
        if (items.isEmpty()) {
            TextView t = new TextView(this);
            t.setText("点「检查待评」加载");
            t.setTextColor(subColor);
            listBox.addView(t);
            return;
        }

        List<TaskItem> pending = new ArrayList<>(), notyet = new ArrayList<>(), done = new ArrayList<>();
        for (TaskItem it : items) {
            if ("pending".equals(it.status)) pending.add(it);
            else if ("done".equals(it.status)) done.add(it);
            else notyet.add(it);
        }

        TextView ph = new TextView(this);
        ph.setText("待评 " + pending.size());
        ph.setTextColor(textColor);
        ph.setTypeface(Typeface.DEFAULT_BOLD);
        ph.setPadding(0, dp(6), 0, dp(2));
        listBox.addView(ph);
        for (TaskItem it : pending) listBox.addView(rowOf(it));

        if (!notyet.isEmpty()) listBox.addView(groupToggle("未结课 " + notyet.size(), notyet));
        if (!done.isEmpty()) listBox.addView(groupToggle("已评 " + done.size(), done));
    }

    private LinearLayout groupToggle(String label, List<TaskItem> list) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        TextView head = new TextView(this);
        head.setText("▸ " + label);
        head.setTextColor(subColor);
        head.setPadding(0, dp(10), 0, dp(2));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setVisibility(android.view.View.GONE);
        for (TaskItem it : list) box.addView(rowOf(it));
        head.setOnClickListener(v -> {
            boolean open = box.getVisibility() == android.view.View.VISIBLE;
            box.setVisibility(open ? android.view.View.GONE : android.view.View.VISIBLE);
            head.setText((open ? "▸ " : "▾ ") + label);
        });
        wrap.addView(head);
        wrap.addView(box);
        return wrap;
    }

    private LinearLayout rowOf(TaskItem it) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(4), 0, dp(4));
        TextView name = new TextView(this);
        name.setText(it.kcmc);
        name.setTextColor(textColor);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        row.addView(name);
        TextView sub = new TextView(this);
        sub.setText(it.jksj);
        sub.setTextColor(subColor);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        row.addView(sub);
        if ("pending".equals(it.status)) {
            CheckBox cb = new CheckBox(this);
            cb.setText("评这门");
            boolean hasTpl = it.sig == null || it.sig.isEmpty() || findTemplate(it.sig) != null;
            cb.setChecked(hasTpl);
            cb.setTextColor(textColor);
            it.box = cb;
            row.addView(cb);
        }
        return row;
    }

    private LinearLayout buildTemplateCard() {
        LinearLayout c = card();
        c.addView(title("模板", 16, textColor));

        final TextView exist = new TextView(this);
        exist.setText("已有模板  ▸");
        exist.setTextColor(textColor);
        exist.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        exist.setPadding(0, dp(10), 0, dp(6));
        c.addView(exist);

        final LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setVisibility(android.view.View.GONE);
        JSONArray arr = loadTemplates();
        if (arr.length() == 0) {
            TextView t = new TextView(this);
            t.setText("还没有模板，点下面「新建模板」");
            t.setTextColor(subColor);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            body.addView(t);
        }
        for (int i = 0; i < arr.length(); i++) {
            final int ti = i;
            JSONObject tpl = arr.optJSONObject(i);
            if (tpl == null) continue;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(7), 0, dp(7));

            TextView name = new TextView(this);
            name.setText(tpl.optString("name", "模板"));
            name.setTextColor(textColor);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(name);

            TextView edit = new TextView(this);
            edit.setText("修改");
            edit.setTextColor(primary);
            edit.setPadding(dp(10), dp(2), dp(10), dp(2));
            edit.setOnClickListener(v -> editTemplateDialog(ti));
            row.addView(edit);

            final String sigStr = tpl.optString("sig");
            TextView del = new TextView(this);
            del.setText("删除");
            del.setTextColor(0xFFB3261E);
            del.setPadding(dp(4), dp(2), dp(4), dp(2));
            del.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("删除模板")
                    .setMessage("确定删除这个模板吗？")
                    .setPositiveButton("删除", (d, w) -> {
                        JSONArray all = loadTemplates();
                        JSONArray kept = new JSONArray();
                        for (int k = 0; k < all.length(); k++) {
                            JSONObject o = all.optJSONObject(k);
                            if (o != null && !sigStr.equals(o.optString("sig"))) kept.put(o);
                        }
                        saveTemplates(kept);
                        switchTab(2);
                    })
                    .setNegativeButton("取消", null)
                    .show());
            row.addView(del);
            body.addView(row);
        }
        exist.setOnClickListener(v -> {
            boolean open = body.getVisibility() == android.view.View.VISIBLE;
            body.setVisibility(open ? android.view.View.GONE : android.view.View.VISIBLE);
            exist.setText(open ? "已有模板  ▸" : "已有模板  ▾");
        });
        c.addView(body);

        TextView add = new TextView(this);
        add.setText("新建模板  +");
        add.setTextColor(primary);
        add.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        add.setPadding(0, dp(10), 0, 0);
        add.setOnClickListener(v -> newTemplateDialog());
        c.addView(add);
        return c;
    }

    private LinearLayout buildTimerCard() {
        LinearLayout c = card();
        c.addView(title("定时", 16, textColor));

        final boolean on = prefs.getBoolean("schedule", false);
        final TextView st = new TextView(this);
        st.setText(on ? "每天 12:30 / 18:00 / 23:00 / 次日 10:00 自动评课" : "未开启");
        st.setTextColor(subColor);
        st.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        st.setPadding(0, dp(6), 0, dp(6));
        c.addView(st);

        final TextView btn = primaryButton(on ? "停止定时" : "开启定时", v -> { });
        btn.setOnClickListener(v -> {
            boolean now = prefs.getBoolean("schedule", false);
            if (now) {
                disableSchedule();
                switchTab(2);
            } else {
                if (!loggedIn) {
                    Toast.makeText(this, "请先登录，再开启定时", Toast.LENGTH_LONG).show();
                    return;
                }
                setStatus("自检中…");
                new Thread(() -> {
                    final boolean alive = JwEngine.sessionAlive();
                    runOnUiThread(() -> {
                        if (!alive) {
                            Toast.makeText(this, "自检失败：登录已失效，请重新登录", Toast.LENGTH_LONG).show();
                            return;
                        }
                        enableSchedule();
                        switchTab(2);
                    });
                }).start();
            }
        });
        c.addView(btn);
        return c;
    }

    private LinearLayout buildCheckCard() {
        LinearLayout c = card();
        c.addView(title("检查待评", 16, textColor));
        statusView = new TextView(this);
        statusView.setText(loggedIn ? "已登录：" + prefs.getString("acc", "") : "未登录");
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        statusView.setTextColor(subColor);
        statusView.setPadding(0, dp(6), 0, dp(6));
        c.addView(statusView);
        c.addView(primaryButton("检查待评", v -> { checkTasks(); loadKtpj(); }));
        return c;
    }

    private LinearLayout buildKtpjCard() {
        LinearLayout c = card();
        c.addView(title("随堂评", 16, textColor));
        ktpjStatus = new TextView(this);
        ktpjStatus.setText("点「检查」查看近 4 天的随堂评任务");
        ktpjStatus.setTextColor(subColor);
        ktpjStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        ktpjStatus.setPadding(0, dp(6), 0, dp(6));
        c.addView(ktpjStatus);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView check = primaryButton("检查", v -> loadKtpj());
        TextView one = primaryButton("一键评随堂", v -> runKtpj());
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp1.rightMargin = dp(8);
        row.addView(check, lp1);
        row.addView(one, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        c.addView(row);

        ktpjBox = new LinearLayout(this);
        ktpjBox.setOrientation(LinearLayout.VERTICAL);
        c.addView(ktpjBox);
        return c;
    }

    public void loadKtpj() {
        if (ktpjBox == null) return;
        ktpjBox.removeAllViews();
        TextView t = new TextView(this);
        t.setText("检查中…");
        t.setTextColor(subColor);
        ktpjBox.addView(t);
        new Thread(() -> {
            JSONArray rows = JwEngine.fetchKtpjRange(3);
            final List<String> pending = new ArrayList<>(), done = new ArrayList<>(), notyet = new ArrayList<>();
            java.util.Set<String> seen = new java.util.HashSet<>();
            String now = JwEngine.nowStamp();
            for (int i = 0; i < rows.length(); i++) {
                JSONObject r = rows.optJSONObject(i);
                if (r == null) continue;
                String key = r.optString("ktpj") + "|" + r.optString("teadm");
                if (!seen.add(key)) continue;
                String label = r.optString("kcmc") + " · " + r.optString("teaxm")
                        + " · " + r.optString("jksj").replace("T", " ");
                if (!r.optString("pjdm").isEmpty()) done.add(label);
                else if (r.optString("jksj").compareTo(now) > 0) notyet.add(label);
                else pending.add(label);
            }
            runOnUiThread(() -> renderKtpj(pending, done, notyet));
        }).start();
    }

    private void renderKtpj(List<String> pending, List<String> done, List<String> notyet) {
        if (ktpjBox == null) return;
        ktpjBox.removeAllViews();
        if (ktpjStatus != null) {
            ktpjStatus.setText("待评 " + pending.size() + " · 已评 " + done.size() + " · 未到 " + notyet.size());
        }
        TextView ph = new TextView(this);
        ph.setText("待评 " + pending.size());
        ph.setTextColor(textColor);
        ph.setTypeface(Typeface.DEFAULT_BOLD);
        ph.setPadding(0, dp(6), 0, dp(2));
        ktpjBox.addView(ph);
        if (pending.isEmpty()) {
            TextView t = new TextView(this);
            t.setText("近 4 天没有待评的随堂评");
            t.setTextColor(subColor);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            ktpjBox.addView(t);
        }
        for (String s : pending) ktpjBox.addView(simpleRow(s));
        if (!done.isEmpty()) ktpjBox.addView(stringGroup("已评 " + done.size(), done));
        if (!notyet.isEmpty()) ktpjBox.addView(stringGroup("未到时间 " + notyet.size(), notyet));
    }

    private TextView simpleRow(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(textColor);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        t.setPadding(0, dp(4), 0, dp(4));
        return t;
    }

    private LinearLayout stringGroup(String label, List<String> list) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        TextView head = new TextView(this);
        head.setText("▸ " + label);
        head.setTextColor(subColor);
        head.setPadding(0, dp(10), 0, dp(2));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setVisibility(android.view.View.GONE);
        for (String s : list) box.addView(simpleRow(s));
        head.setOnClickListener(v -> {
            boolean open = box.getVisibility() == android.view.View.VISIBLE;
            box.setVisibility(open ? android.view.View.GONE : android.view.View.VISIBLE);
            head.setText((open ? "▸ " : "▾ ") + label);
        });
        wrap.addView(head);
        wrap.addView(box);
        return wrap;
    }
    private void renderList() {
        if (listBox == null) return;
        listBox.removeAllViews();
        if (items.isEmpty()) {
            TextView t = new TextView(this);
            t.setText("点「检查待评」加载");
            t.setTextColor(subColor);
            listBox.addView(t);
            return;
        }

        List<TaskItem> pending = new ArrayList<>(), notyet = new ArrayList<>(), done = new ArrayList<>();
        for (TaskItem it : items) {
            if ("pending".equals(it.status)) pending.add(it);
            else if ("done".equals(it.status)) done.add(it);
            else notyet.add(it);
        }

        TextView ph = new TextView(this);
        ph.setText("待评 " + pending.size());
        ph.setTextColor(textColor);
        ph.setTypeface(Typeface.DEFAULT_BOLD);
        ph.setPadding(0, dp(6), 0, dp(2));
        listBox.addView(ph);
        for (TaskItem it : pending) listBox.addView(rowOf(it));

        if (!notyet.isEmpty()) listBox.addView(groupToggle("未结课 " + notyet.size(), notyet));
        if (!done.isEmpty()) listBox.addView(groupToggle("已评 " + done.size(), done));
    }

    private LinearLayout groupToggle(String label, List<TaskItem> list) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        TextView head = new TextView(this);
        head.setText("▸ " + label);
        head.setTextColor(subColor);
        head.setPadding(0, dp(10), 0, dp(2));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setVisibility(android.view.View.GONE);
        for (TaskItem it : list) box.addView(rowOf(it));
        head.setOnClickListener(v -> {
            boolean open = box.getVisibility() == android.view.View.VISIBLE;
            box.setVisibility(open ? android.view.View.GONE : android.view.View.VISIBLE);
            head.setText((open ? "▸ " : "▾ ") + label);
        });
        wrap.addView(head);
        wrap.addView(box);
        return wrap;
    }

    private LinearLayout rowOf(TaskItem it) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(4), 0, dp(4));
        TextView name = new TextView(this);
        name.setText(it.kcmc);
        name.setTextColor(textColor);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        row.addView(name);
        TextView sub = new TextView(this);
        sub.setText(it.jksj);
        sub.setTextColor(subColor);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        row.addView(sub);
        if ("pending".equals(it.status)) {
            CheckBox cb = new CheckBox(this);
            cb.setText("评这门");
            boolean hasTpl = it.sig == null || it.sig.isEmpty() || findTemplate(it.sig) != null;
            cb.setChecked(hasTpl);
            cb.setTextColor(textColor);
            it.box = cb;
            row.addView(cb);
        }
        return row;
    }

    private LinearLayout buildTemplateCard() {
        LinearLayout c = card();
        c.addView(title("模板", 16, textColor));

        final TextView exist = new TextView(this);
        exist.setText("已有模板  ▸");
        exist.setTextColor(textColor);
        exist.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        exist.setPadding(0, dp(10), 0, dp(6));
        c.addView(exist);

        final LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setVisibility(android.view.View.GONE);
        JSONArray arr = loadTemplates();
        if (arr.length() == 0) {
            TextView t = new TextView(this);
            t.setText("还没有模板，点下面「新建模板」");
            t.setTextColor(subColor);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            body.addView(t);
        }
        for (int i = 0; i < arr.length(); i++) {
            final int ti = i;
            JSONObject tpl = arr.optJSONObject(i);
            if (tpl == null) continue;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(7), 0, dp(7));

            TextView name = new TextView(this);
            name.setText(tpl.optString("name", "模板"));
            name.setTextColor(textColor);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(name);

            TextView edit = new TextView(this);
            edit.setText("修改");
            edit.setTextColor(primary);
            edit.setPadding(dp(10), dp(2), dp(10), dp(2));
            edit.setOnClickListener(v -> editTemplateDialog(ti));
            row.addView(edit);

            final String sigStr = tpl.optString("sig");
            TextView del = new TextView(this);
            del.setText("删除");
            del.setTextColor(0xFFB3261E);
            del.setPadding(dp(4), dp(2), dp(4), dp(2));
            del.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("删除模板")
                    .setMessage("确定删除这个模板吗？")
                    .setPositiveButton("删除", (d, w) -> {
                        JSONArray all = loadTemplates();
                        JSONArray kept = new JSONArray();
                        for (int k = 0; k < all.length(); k++) {
                            JSONObject o = all.optJSONObject(k);
                            if (o != null && !sigStr.equals(o.optString("sig"))) kept.put(o);
                        }
                        saveTemplates(kept);
                        switchTab(2);
                    })
                    .setNegativeButton("取消", null)
                    .show());
            row.addView(del);
            body.addView(row);
        }
        exist.setOnClickListener(v -> {
            boolean open = body.getVisibility() == android.view.View.VISIBLE;
            body.setVisibility(open ? android.view.View.GONE : android.view.View.VISIBLE);
            exist.setText(open ? "已有模板  ▸" : "已有模板  ▾");
        });
        c.addView(body);

        TextView add = new TextView(this);
        add.setText("新建模板  +");
        add.setTextColor(primary);
        add.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        add.setPadding(0, dp(10), 0, 0);
        add.setOnClickListener(v -> newTemplateDialog());
        c.addView(add);
        return c;
    }

    private LinearLayout buildTimerCard() {
        LinearLayout c = card();
        c.addView(title("定时", 16, textColor));

        final boolean on = prefs.getBoolean("schedule", false);
        final TextView st = new TextView(this);
        st.setText(on ? "每天 12:30 / 18:00 / 23:00 / 次日 10:00 自动评课" : "未开启");
        st.setTextColor(subColor);
        st.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        st.setPadding(0, dp(6), 0, dp(6));
        c.addView(st);

        final TextView btn = primaryButton(on ? "停止定时" : "开启定时", v -> { });
        btn.setOnClickListener(v -> {
            boolean now = prefs.getBoolean("schedule", false);
            if (now) {
                disableSchedule();
                switchTab(2);
            } else {
                if (!loggedIn) {
                    Toast.makeText(this, "请先登录，再开启定时", Toast.LENGTH_LONG).show();
                    return;
                }
                setStatus("自检中…");
                new Thread(() -> {
                    final boolean alive = JwEngine.sessionAlive();
                    runOnUiThread(() -> {
                        if (!alive) {
                            Toast.makeText(this, "自检失败：登录已失效，请重新登录", Toast.LENGTH_LONG).show();
                            return;
                        }
                        enableSchedule();
                        switchTab(2);
                    });
                }).start();
            }
        });
        c.addView(btn);
        return c;
    }

    private LinearLayout buildCheckCard() {
        LinearLayout c = card();
        c.addView(title("检查待评", 16, textColor));
        statusView = new TextView(this);
        statusView.setText(loggedIn ? "已登录：" + prefs.getString("acc", "") : "未登录");
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        statusView.setTextColor(subColor);
        statusView.setPadding(0, dp(6), 0, dp(6));
        c.addView(statusView);
        c.addView(primaryButton("检查待评", v -> { checkTasks(); loadKtpj(); }));
        return c;
    }

    private LinearLayout buildKtpjCard() {
        LinearLayout c = card();
        c.addView(title("随堂评", 16, textColor));
        TextView t = new TextView(this);
        t.setText("今日待评的随堂评价，点下面按钮自动提交");
        t.setTextColor(subColor);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        t.setPadding(0, dp(6), 0, dp(6));
        c.addView(t);
        c.addView(primaryButton("一键评随堂", v -> runKtpj()));
        return c;
    }

    public void runKtpj() {
        if (!loggedIn) {
            Toast.makeText(this, "请先登录", Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(this, "正在提交随堂评（近 4 天）…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            final String msg = JwEngine.runKtpjAuto(3);
            runOnUiThread(() -> Toast.makeText(this, msg, Toast.LENGTH_LONG).show());
        }).start();
    }
    private LinearLayout buildKcpjCard() {
        LinearLayout c = card();
        c.addView(title("课程评价", 16, textColor));
        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        c.addView(listBox);
        return c;
    }
    private void buildTodayTab() {
        FrameLayout f = new FrameLayout(this);
        content.addView(f);
        TodayTab tt = new TodayTab(this, f, primary, onPrimary, subColor, textColor, cardColor, lineColor);
        tt.load(false);
    }

    private LinearLayout buildTemplateCardCompact() {
        LinearLayout c = card();
        c.addView(title("模板", 16, textColor));
        TextView hint = new TextView(this);
        hint.setText("题数、题型一致的表单会共用同一套模板");
        hint.setTextColor(subColor);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        hint.setPadding(0, dp(4), 0, dp(4));
        c.addView(hint);
        c.addView(primaryButton("新建模板", v -> newTemplateDialog()));

        JSONArray arr = loadTemplates();
        if (arr.length() == 0) {
            TextView t = new TextView(this);
            t.setText("还没有模板");
            t.setTextColor(subColor);
            t.setPadding(0, dp(6), 0, 0);
            c.addView(t);
            return c;
        }
        for (int i = 0; i < arr.length(); i++) {
            final int ti = i;
            JSONObject tpl = arr.optJSONObject(i);
            if (tpl == null) continue;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(8), 0, 0);

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView name = title(tpl.optString("name", "模板"), 13, textColor);
            TextView sig = new TextView(this);
            sig.setText(tpl.optString("sig"));
            sig.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            sig.setTextColor(subColor);
            col.addView(name);
            col.addView(sig);
            row.addView(col);

            TextView edit = new TextView(this);
            edit.setText("编辑");
            edit.setTextColor(primary);
            edit.setPadding(dp(10), dp(4), dp(10), dp(4));
            edit.setOnClickListener(v -> editTemplateDialog(ti));
            row.addView(edit);

            TextView del = new TextView(this);
            del.setText("删除");
            del.setTextColor(0xFFB3261E);
            del.setPadding(dp(4), dp(4), dp(4), dp(4));
            final String sigStr = tpl.optString("sig");
            del.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("删除模板")
                    .setMessage("确定删除这个模板吗？")
                    .setPositiveButton("删除", (d, w) -> {
                        JSONArray all = loadTemplates();
                        JSONArray kept = new JSONArray();
                        for (int k = 0; k < all.length(); k++) {
                            JSONObject o = all.optJSONObject(k);
                            if (o != null && !sigStr.equals(o.optString("sig"))) kept.put(o);
                        }
                        saveTemplates(kept);
                        switchTab(2);
                    })
                    .setNegativeButton("取消", null)
                    .show());
            row.addView(del);

            c.addView(row);
        }
        return c;
    }

    private void buildTimetableTab() {
        FrameLayout f = new FrameLayout(this);
        content.addView(f);
        TimetableTab tt = new TimetableTab(this, f, primary, subColor, textColor, cardColor, lineColor);
        tt.load();
    }

    private void buildExamTab() {
        FrameLayout f = new FrameLayout(this);
        content.addView(f);
        ExamTab.build(this, f, primary, subColor, textColor, cardColor, lineColor);
    }

    private void buildTemplateTab() {
        ScrollView sc = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(12), 0, dp(12));

        LinearLayout c = card();
        c.addView(title("模板", 18, textColor));
        TextView hint = new TextView(this);
        hint.setText("模板按表单结构匹配：题数、题型一致就共用一套答案。");
        hint.setTextColor(subColor);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        hint.setPadding(0, dp(6), 0, dp(6));
        c.addView(hint);
        c.addView(primaryButton("新建模板", v -> newTemplateDialog()));

        JSONArray arr = loadTemplates();
        if (arr.length() == 0) {
            TextView t = new TextView(this);
            t.setText("还没有模板。检查待评时遇到新结构会提示创建。");
            t.setTextColor(subColor);
            c.addView(t);
        } else {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject tpl = arr.optJSONObject(i);
                if (tpl == null) continue;
                final String sig = tpl.optString("sig");
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, dp(10), 0, dp(10));

                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView name = title(tpl.optString("name", "模板"), 14, textColor);
                TextView sub = new TextView(this);
                sub.setText(sig);
                sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                sub.setTextColor(subColor);
                col.addView(name);
                col.addView(sub);
                row.addView(col);

                TextView del = new TextView(this);
                del.setText("编辑");
                del.setTextColor(primary);
                del.setPadding(dp(12), dp(6), dp(4), dp(6));
                final int ti = i;
                del.setOnClickListener(v -> editTemplateDialog(ti));
                row.addView(del);

                TextView del2 = new TextView(this);
                del2.setText("删除");
                del2.setTextColor(0xFFB3261E);
                del2.setPadding(dp(12), dp(6), dp(4), dp(6));
                del2.setOnClickListener(v -> {
                    new AlertDialog.Builder(this)
                            .setTitle("删除模板")
                            .setMessage("确定删除这个模板吗？")
                            .setPositiveButton("删除", (d, w) -> {
                                JSONArray all = loadTemplates();
                                JSONArray kept = new JSONArray();
                                for (int k = 0; k < all.length(); k++) {
                                    JSONObject o = all.optJSONObject(k);
                                    if (o != null && !sig.equals(o.optString("sig"))) kept.put(o);
                                }
                                saveTemplates(kept);
                                switchTab(2);
                            })
                            .setNegativeButton("取消", null)
                            .show();
                });
                row.addView(del2);
                c.addView(row);

                View line = new View(this);
                line.setBackgroundColor(lineColor);
                c.addView(line, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
            }
        }
        box.addView(c);
        sc.addView(box);
        content.addView(sc);
    }

    // ---------------- 设置 ----------------

    private void buildSettingsTab() {
        ScrollView sc = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(12), 0, dp(12));

        LinearLayout c1 = card();
        c1.addView(title("账号", 16, textColor));
        TextView acc = new TextView(this);
        acc.setText("学号：" + prefs.getString("acc", "（未设置）"));
        acc.setTextColor(subColor);
        acc.setPadding(0, dp(6), 0, dp(6));
        c1.addView(acc);
        c1.addView(primaryButton(loggedIn ? "退出登录" : "登录教务系统",
                v -> { if (loggedIn) doLogout(); else startLogin(); }));
        c1.addView(primaryButton("修改账号密码", v -> showSettings()));
        box.addView(c1);

        LinearLayout c2 = card();
        c2.addView(title("后台引擎", 16, textColor));
        TextView engHint = new TextView(this);
        engHint.setText("纯 HTTP 引擎，不依赖页面。自检只读，不会提交任何东西。");
        engHint.setTextColor(subColor);
        engHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        engHint.setPadding(0, dp(6), 0, dp(6));
        c2.addView(engHint);
        c2.addView(primaryButton("后台引擎自检", v -> runSelfCheck()));
        box.addView(c2);





        LinearLayout c4 = card();
        c4.addView(title("版本", 16, textColor));
        TextView ver = new TextView(this);
        ver.setText("当前版本 v" + currentVersionName() + "（" + UpdateManager.currentVersionCode(this) + "）");
        ver.setTextColor(subColor);
        ver.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        ver.setPadding(0, dp(6), 0, dp(6));
        c4.addView(ver);
        c4.addView(primaryButton("检查更新", v -> checkUpdate()));
        box.addView(c4);

        LinearLayout c5 = card();
        c5.addView(title("关于", 16, textColor));
        TextView about = new TextView(this);
        about.setText("评课助手 · 开源项目\nhttps://github.com/VaderTus/eval-helper");
        about.setTextColor(subColor);
        about.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        about.setPadding(0, dp(6), 0, 0);
        c5.addView(about);
        box.addView(c5);

        sc.addView(box);
        content.addView(sc);
    }

    // ---------------- 逻辑 ----------------

    private void setStatus(String t) {
        runOnUiThread(() -> { if (statusView != null) statusView.setText(t); });
    }

    private void setLoggedIn(boolean v) {
        runOnUiThread(() -> {
            loggedIn = v;
            autoLogging = false;
            if (statusView != null) statusView.setText(v ? "已登录：" + prefs.getString("acc", "") : "未登录");
            if (currentTab == 0 || currentTab == 3) switchTab(currentTab);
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
        switchTab(0);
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

    private JSONArray loadTemplates() {
        try { return new JSONArray(prefs.getString("templates", "[]")); }
        catch (Exception e) { return new JSONArray(); }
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

    private void enableSchedule() {
        if (android.os.Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 2001);
        }
        Scheduler.schedule(this);
        android.content.Intent svc = new android.content.Intent(this, EvalService.class);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            startForegroundService(svc);
        } else {
            startService(svc);
        }
        prefs.edit().putBoolean("schedule", true).apply();
        Toast.makeText(this, "已开启定时：12:30 / 18:00 / 23:00 / 次日 10:00", Toast.LENGTH_LONG).show();
    }

    private void runNow() {
        android.content.Intent svc = new android.content.Intent(this, EvalService.class);
        svc.setAction(EvalService.ACTION_RUN);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            startForegroundService(svc);
        } else {
            startService(svc);
        }
        Toast.makeText(this, "已在后台执行一次，稍后看通知", Toast.LENGTH_LONG).show();
    }

    private void disableSchedule() {
        Scheduler.cancel(this);
        stopService(new android.content.Intent(this, EvalService.class));
        prefs.edit().putBoolean("schedule", false).apply();
        Toast.makeText(this, "已停止定时", Toast.LENGTH_SHORT).show();
    }

    private String currentVersionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "?";
        }
    }

    private void checkUpdate() {
        setStatus("检查更新…");
        new Thread(() -> {
            final UpdateManager.Info info = UpdateManager.check();
            runOnUiThread(() -> {
                if (info == null) {
                    Toast.makeText(this, "检查失败：GitHub 连不上", Toast.LENGTH_LONG).show();
                    return;
                }
                int cur = UpdateManager.currentVersionCode(this);
                if (info.code <= cur) {
                    Toast.makeText(this, "已是最新版本 " + info.tag, Toast.LENGTH_SHORT).show();
                    return;
                }
                new AlertDialog.Builder(this)
                        .setTitle("发现新版本 " + info.tag)
                        .setMessage("当前 " + cur + "，新版 " + info.code + "。\n下载完会弹出安装界面。")
                        .setPositiveButton("下载更新", (d, w) -> doUpdate(info))
                        .setNegativeButton("取消", null)
                        .show();
            });
        }).start();
    }

    private void doUpdate(UpdateManager.Info info) {
        long id = UpdateManager.download(this, info.apkUrl);
        if (id < 0) {
            Toast.makeText(this, "下载失败", Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, "开始下载…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            boolean ok = UpdateManager.waitAndInstall(this, id, 10 * 60 * 1000L);
            if (!ok) {
                runOnUiThread(() -> Toast.makeText(this, "下载失败或超时", Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void runSelfCheck() {
        setStatus("自检中…");
        new Thread(() -> {
            final String r = JwEngine.selfCheck();
            runOnUiThread(() -> new AlertDialog.Builder(this)
                    .setTitle("后台引擎自检")
                    .setMessage(r)
                    .setPositiveButton("好", null)
                    .show());
        }).start();
    }

    private void newTemplateDialog() {
        String[] items = {
                "课程评价模板（12 星 + 3 单选 + 2 主观）",
                "随堂评价模板（4 星 + 1 判断）"
        };
        new AlertDialog.Builder(this)
                .setTitle("新建模板")
                .setItems(items, (d, which) -> {
                    if (which == 0) createBaseKcpj();
                    else createBaseKtpj();
                })
                .show();
    }

    private JSONObject jsonObj(String... kv) {
        JSONObject o = new JSONObject();
        try {
            for (int i = 0; i + 1 < kv.length; i += 2) o.put(kv[i], kv[i + 1]);
        } catch (Exception e) { }
        return o;
    }

    private JSONArray strArray(String... vals) {
        JSONArray a = new JSONArray();
        for (String v : vals) a.put(v);
        return a;
    }

    private void createBaseKcpj() {
        try {
            JSONArray meta = new JSONArray();
            JSONArray answers = new JSONArray();
            for (int i = 0; i < 12; i++) {
                JSONObject m = jsonObj("t", "5", "text", "星级题 " + (i + 1));
                meta.put(m);
                JSONObject a = jsonObj("type", "star");
                a.put("score", 5);
                answers.put(a);
            }
            meta.put(jsonObj("t", "1", "text", "你担任的职务？"));
            meta.getJSONObject(12).put("opts", strArray("教学信息员", "班团干部", "无职务"));
            answers.put(jsonObj("type", "radio", "match", "无职务"));

            meta.put(jsonObj("t", "1", "text", "本学期你是否达到课程学习要求？"));
            meta.getJSONObject(13).put("opts", strArray("按要求完成了学习", "基本达到要求", "没达到课程学习要求"));
            answers.put(jsonObj("type", "radio", "match", "按要求完成了学习"));

            meta.put(jsonObj("t", "1", "text", "本学期自主学习的比例有多少？"));
            meta.getJSONObject(14).put("opts", strArray("课程学时10%以内", "课程学时30%以内",
                    "课程学时50%以内", "课程学时70%以内", "课程学时70%以上", "没有释放学时用于自主学习"));
            answers.put(jsonObj("type", "radio", "match", "课程学时30%以内"));

            meta.put(jsonObj("t", "3", "text", "对本课程的其他意见或建议？"));
            answers.put(jsonObj("type", "textarea", "text", "无"));
            meta.put(jsonObj("t", "3", "text", "授课教师中比较优秀的有哪几位？"));
            answers.put(jsonObj("type", "textarea", "text", "无"));

            saveBaseTemplate("课程评价 · 12星3单选2主观",
                    "5,5,5,5,5,5,5,5,5,5,5,5,1,1,1,3,3", meta, answers);
        } catch (Exception e) {
            Toast.makeText(this, "创建失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void createBaseKtpj() {
        try {
            JSONArray meta = new JSONArray();
            JSONArray answers = new JSONArray();
            int[] stars = {5, 5, 4, 4};
            for (int i = 0; i < 4; i++) {
                meta.put(jsonObj("t", "5", "text", "星级题 " + (i + 1)));
                JSONObject a = jsonObj("type", "star");
                a.put("score", stars[i]);
                answers.put(a);
            }
            meta.put(jsonObj("t", "1", "text", "判断题（选否）"));
            meta.getJSONObject(4).put("opts", strArray("是", "否"));
            answers.put(jsonObj("type", "radio", "match", "否"));
            saveBaseTemplate("随堂评价 · 4星 + 判断否", "5,5,5,5,1", meta, answers);
        } catch (Exception e) {
            Toast.makeText(this, "创建失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void saveBaseTemplate(String name, String sig, JSONArray meta, JSONArray answers) {
        try {
            JSONArray all = loadTemplates();
            for (int i = 0; i < all.length(); i++) {
                JSONObject t = all.optJSONObject(i);
                if (t != null && sig.equals(t.optString("sig"))) {
                    Toast.makeText(this, "同结构的模板已存在，无需重复创建", Toast.LENGTH_LONG).show();
                    return;
                }
            }
            JSONObject tpl = new JSONObject();
            tpl.put("sig", sig);
            tpl.put("name", name);
            tpl.put("answers", answers);
            tpl.put("meta", meta);
            all.put(tpl);
            saveTemplates(all);
            Toast.makeText(this, "模板已创建", Toast.LENGTH_SHORT).show();
            switchTab(2);
        } catch (Exception e) {
            Toast.makeText(this, "保存失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void editTemplateDialog(int index) {
        final JSONArray all = loadTemplates();
        final JSONObject tpl = all.optJSONObject(index);
        if (tpl == null) return;
        final JSONArray answers = tpl.optJSONArray("answers");
        final JSONArray meta = tpl.optJSONArray("meta");

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(12), dp(20), dp(8));

        EditText nameEdit = new EditText(this);
        nameEdit.setText(tpl.optString("name", "模板"));
        box.addView(nameEdit);

        final List<View> controls = new ArrayList<>();

        for (int i = 0; answers != null && i < answers.length(); i++) {
            JSONObject a = answers.optJSONObject(i);
            String type = a != null ? a.optString("type") : "star";
            String qtext = "";
            JSONArray opts = null;
            if (meta != null && i < meta.length()) {
                JSONObject m = meta.optJSONObject(i);
                if (m != null) {
                    qtext = m.optString("text");
                    opts = m.optJSONArray("opts");
                }
            }
            TextView label = new TextView(this);
            label.setText("第 " + (i + 1) + " 题" + (qtext.isEmpty() ? "" : "：" + qtext));
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            label.setPadding(0, dp(10), 0, 0);
            box.addView(label);

            if ("star".equals(type)) {
                Spinner sp = new Spinner(this);
                sp.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                        new String[]{"1 星", "2 星", "3 星", "4 星", "5 星"}));
                int sc = a != null ? a.optInt("score", 5) : 5;
                sp.setSelection(Math.max(0, Math.min(4, sc - 1)));
                controls.add(sp);
                box.addView(sp);
            } else if ("radio".equals(type)) {
                String want = a != null ? a.optString("match") : "";
                if (opts != null && opts.length() > 0) {
                    String[] arr = new String[opts.length()];
                    int sel = 0;
                    for (int k = 0; k < opts.length(); k++) {
                        arr[k] = opts.optString(k);
                        if (arr[k].equals(want)) sel = k;
                    }
                    Spinner sp = new Spinner(this);
                    sp.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, arr));
                    sp.setSelection(sel);
                    controls.add(sp);
                    box.addView(sp);
                } else {
                    EditText et = new EditText(this);
                    et.setText(want);
                    controls.add(et);
                    box.addView(et);
                }
            } else {
                EditText et = new EditText(this);
                et.setText(a != null ? a.optString("text", "无") : "无");
                controls.add(et);
                box.addView(et);
            }
        }

        ScrollView sc = new ScrollView(this);
        sc.addView(box);

        new AlertDialog.Builder(this)
                .setTitle("编辑模板")
                .setView(sc)
                .setPositiveButton("保存", (d, w) -> {
                    try {
                        JSONArray newAnswers = new JSONArray();
                        for (int i = 0; answers != null && i < answers.length(); i++) {
                            JSONObject old = answers.optJSONObject(i);
                            String type = old != null ? old.optString("type") : "star";
                            JSONObject a = new JSONObject();
                            a.put("type", type);
                            View ctl = controls.get(i);
                            if ("star".equals(type) && ctl instanceof Spinner) {
                                a.put("score", ((Spinner) ctl).getSelectedItemPosition() + 1);
                            } else if ("radio".equals(type)) {
                                if (ctl instanceof Spinner) {
                                    int sel = ((Spinner) ctl).getSelectedItemPosition();
                                    JSONArray opts = null;
                                    if (meta != null && i < meta.length()) {
                                        JSONObject m = meta.optJSONObject(i);
                                        if (m != null) opts = m.optJSONArray("opts");
                                    }
                                    a.put("index", sel);
                                    a.put("match", opts != null ? opts.optString(sel) : "");
                                } else if (ctl instanceof EditText) {
                                    a.put("match", ((EditText) ctl).getText().toString());
                                }
                            } else {
                                a.put("text", ctl instanceof EditText
                                        ? ((EditText) ctl).getText().toString() : "无");
                            }
                            newAnswers.put(a);
                        }
                        tpl.put("name", nameEdit.getText().toString());
                        tpl.put("answers", newAnswers);
                        all.put(index, tpl);
                        saveTemplates(all);
                        Toast.makeText(this, "模板已更新", Toast.LENGTH_SHORT).show();
                        switchTab(2);
                    } catch (Exception e) {
                        Toast.makeText(this, "保存失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void createTemplateDialog(String sig, JSONArray meta) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(12), dp(20), dp(8));

        TextView head = new TextView(this);
        head.setText("新表单结构（" + (meta != null ? meta.length() : 0) + " 题）。星级固定 5 星、主观填「无」，请选择单选题答案：");
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        box.addView(head);

        List<Spinner> spinners = new ArrayList<>();

        for (int i = 0; meta != null && i < meta.length(); i++) {
            JSONObject q = meta.optJSONObject(i);
            if (q == null || !"1".equals(q.optString("t"))) continue;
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
            sp.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, arr));
            box.addView(sp);
            spinners.add(sp);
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
                        tpl.put("name", "模板 " + sig.split(",").length + " 题");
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
                        if (meta != null) tpl.put("meta", meta);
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

    private void confirmSubmit() {
        JSONArray tasks = new JSONArray();
        StringBuilder missing = new StringBuilder();
        for (TaskItem t : items) {
            if (t.box == null || !t.box.isChecked() || !"pending".equals(t.status)) continue;
            JSONObject tpl = findTemplate(t.sig);
            if (tpl == null) { missing.append(t.kcmc).append(" "); continue; }
            try {
                JSONObject o = new JSONObject();
                o.put("kcmc", t.kcmc);
                o.put("kcrwdm", t.kcrwdm);
                o.put("wjdm", t.wjdm);
                o.put("xnxqdm", t.xnxqdm);
                o.put("answers", tpl.optJSONArray("answers"));
                tasks.put(o);
            } catch (Exception e) { }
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

        TextView h1 = new TextView(this);
        h1.setText("学号");
        box.addView(h1);
        EditText eAcc = new EditText(this);
        eAcc.setText(prefs.getString("acc", ""));
        box.addView(eAcc);

        TextView h2 = new TextView(this);
        h2.setText("密码");
        box.addView(h2);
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

    private void renderTasks(JSONObject o) {
        try {
            JSONArray arr = o.optJSONArray("items");
            items.clear();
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
                items.add(t);
                if ("pending".equals(t.status) && !t.sig.isEmpty() && findTemplate(t.sig) == null && t.meta != null) {
                    missingSigs.put(t.sig, t.meta);
                }
            }
            int pending = 0;
            for (TaskItem t : items) if ("pending".equals(t.status)) pending++;
            if (currentTab == 0) switchTab(0);
            if (statusView != null) statusView.setText("学期 " + o.optString("xnxqdm") + "｜可评 " + pending + " 门／共 " + items.size() + " 门");
            if (!missingSigs.isEmpty()) {
                String first = missingSigs.keySet().iterator().next();
                createTemplateDialog(first, missingSigs.get(first));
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
                renderTasks(o);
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
                if (currentTab == 0) switchTab(0);
                Toast.makeText(this, sb.toString(), Toast.LENGTH_LONG).show();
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
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applyThemeColors();
        switchTab(currentTab);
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




























