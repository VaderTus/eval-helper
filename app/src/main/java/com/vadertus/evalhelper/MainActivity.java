package com.vadertus.evalhelper;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {

    private static final String LOGIN_URL = "https://zhjw.smu.edu.cn/";
    private static final String PREFS = "eval_helper";

    private WebView webView;
    private TextView status;
    private SharedPreferences prefs;
    private boolean loginRequested = false;
    private boolean injected = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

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
                } else if (loginRequested && url.contains("welcome.page")) {
                    loginRequested = false;
                    injected = false;
                    setStatus("登录成功");
                }
            }
        });

        root.addView(webView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        status = new TextView(this);
        status.setText("就绪");
        status.setTextSize(12);
        status.setPadding(24, 12, 24, 12);
        status.setBackgroundColor(Color.parseColor("#F2F2F2"));
        root.addView(status, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER);

        Button btnConfig = new Button(this);
        btnConfig.setText("设置账号");
        btnConfig.setOnClickListener(v -> showSettings());

        Button btnLogin = new Button(this);
        btnLogin.setText("一键登录");
        btnLogin.setOnClickListener(v -> startLogin());

        bar.addView(btnConfig, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bar.addView(btnLogin, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(bar);

        setContentView(root);
        webView.loadUrl(LOGIN_URL);
    }

    private void setStatus(String text) {
        runOnUiThread(() -> status.setText(text));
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
        setStatus("正在加载登录页…");
        webView.loadUrl(LOGIN_URL);
    }

    private void injectLoginScript() {
        String acc = prefs.getString("acc", "");
        String pwd = prefs.getString("pwd", "");
        String script;
        try {
            script = "window.__ACC__=" + JSONObject.quote(acc)
                    + ";window.__PWD__=" + JSONObject.quote(pwd) + ";"
                    + readAsset("run_login.js");
        } catch (Exception e) {
            setStatus("读取脚本失败: " + e.getMessage());
            return;
        }
        setStatus("正在自动登录…");
        webView.evaluateJavascript(script, null);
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
        box.setPadding(48, 32, 48, 16);

        EditText eAcc = new EditText(this);
        eAcc.setHint("学号");
        eAcc.setText(prefs.getString("acc", ""));
        eAcc.setInputType(InputType.TYPE_CLASS_TEXT);

        EditText ePwd = new EditText(this);
        ePwd.setHint("密码");
        ePwd.setText(prefs.getString("pwd", ""));
        ePwd.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        box.addView(eAcc);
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

    public class Bridge {
        @JavascriptInterface
        public void post(String json) {
            try {
                JSONObject o = new JSONObject(json);
                String type = o.optString("type");
                if ("log".equals(type)) {
                    setStatus(o.optString("msg"));
                } else if ("done".equals(type)) {
                    setStatus("验证码已提交，等待登录…");
                } else if ("error".equals(type)) {
                    setStatus("失败: " + o.optString("msg"));
                }
            } catch (Exception e) {
                setStatus("bridge: " + json);
            }
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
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

