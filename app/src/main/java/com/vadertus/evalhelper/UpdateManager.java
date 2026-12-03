package com.vadertus.evalhelper;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Environment;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * 应用内更新：多源探测 + 多源下载。
 * 国内网络下 jsDelivr 主域常被污染，这里依次尝试多个入口。
 */
public class UpdateManager {

    public static final String API = "https://api.github.com/repos/VaderTus/eval-helper/releases/latest";

    /** jsDelivr 各入口（gh 前缀指向仓库 docs 目录） */
    private static final String[] JSD = {
            "https://jsd.onmicrosoft.cn/gh/VaderTus/eval-helper@main/docs",
            "https://jsd.cdn.zzko.cn/gh/VaderTus/eval-helper@main/docs",
            "https://fastly.jsdelivr.net/gh/VaderTus/eval-helper@main/docs",
            "https://testingcf.jsdelivr.net/gh/VaderTus/eval-helper@main/docs",
            "https://gcore.jsdelivr.net/gh/VaderTus/eval-helper@main/docs",
            "https://cdn.jsdelivr.net/gh/VaderTus/eval-helper@main/docs"
    };

    /** GitHub 代理镜像（前面拼上完整 github 地址） */
    private static final String[] GH_MIRRORS = {
            "https://ghfast.top/",
            "https://gh-proxy.com/",
            "https://ghproxy.net/"
    };

    public static class Info {
        public int code;
        public String tag;
        public String apkUrl;
        public String notes;
    }

    private static String fetch(String url, int connectMs, int readMs) {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(connectMs);
            conn.setReadTimeout(readMs);
            conn.setRequestProperty("User-Agent", "smuhelper");
            InputStream is = conn.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toString("UTF-8");
        } catch (Exception e) {
            return null;
        }
    }

    public static Info check() {
        String stamp = String.valueOf(System.currentTimeMillis() / 600000L);
        for (String host : JSD) {
            String txt = fetch(host + "/version.json?t=" + stamp, 6000, 10000);
            if (txt == null) continue;
            try {
                JSONObject j = new JSONObject(txt);
                int code = j.optInt("versionCode", 0);
                if (code <= 0) continue;
                Info info = new Info();
                info.code = code;
                info.tag = j.optString("versionName", "");
                info.apkUrl = host + "/apk/smuhelper.apk?v=" + code;
                info.notes = "";
                return info;
            } catch (Exception e) { }
        }
        return checkApi();
    }

    private static Info checkApi() {
        String txt = fetch(API, 8000, 15000);
        if (txt == null) return null;
        try {
            JSONObject j = new JSONObject(txt);
            Info info = new Info();
            info.tag = j.optString("tag_name", "");
            info.notes = j.optString("body", "");
            int lastDot = info.tag.lastIndexOf('.');
            info.code = lastDot >= 0 ? Integer.parseInt(info.tag.substring(lastDot + 1).trim()) : 0;
            JSONArray assets = j.optJSONArray("assets");
            for (int i = 0; assets != null && i < assets.length(); i++) {
                JSONObject a = assets.getJSONObject(i);
                if (a.optString("name", "").endsWith(".apk")) {
                    info.apkUrl = a.optString("browser_download_url", "");
                    break;
                }
            }
            if (info.apkUrl == null || info.apkUrl.isEmpty()) return null;
            return info;
        } catch (Exception e) {
            return null;
        }
    }

    public static int currentVersionCode(Context ctx) {
        try {
            return ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionCode;
        } catch (Exception e) {
            return 0;
        }
    }

    /** 依次尝试的下载地址：jsDelivr 多入口 → GitHub 直连 → GitHub 镜像 */
    public static List<String> candidates(Info info) {
        List<String> urls = new ArrayList<>();
        for (String host : JSD) {
            urls.add(host + "/apk/smuhelper.apk?v=" + info.code);
        }
        if (info.apkUrl != null && !info.apkUrl.isEmpty()) urls.add(info.apkUrl);
        if (info.tag != null && !info.tag.isEmpty()) {
            String tag = info.tag.startsWith("v") ? info.tag : "v" + info.tag;
            String gh = "https://github.com/VaderTus/eval-helper/releases/download/" + tag + "/smuhelper.apk";
            if (!urls.contains(gh)) urls.add(gh);
            for (String m : GH_MIRRORS) urls.add(m + gh);
        }
        return urls;
    }

    /** 用系统下载管理器下载，返回 downloadId */
    public static long download(Activity a, String url) {
        DownloadManager dm = (DownloadManager) a.getSystemService(Context.DOWNLOAD_SERVICE);
        if (dm == null) return -1;
        DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
        req.setTitle("smuhelper.apk");
        req.setDescription("SMUhelper 新版本");
        req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        req.setDestinationInExternalFilesDir(a, Environment.DIRECTORY_DOWNLOADS, "smuhelper.apk");
        req.setMimeType("application/vnd.android.package-archive");
        try {
            return dm.enqueue(req);
        } catch (Exception e) {
            return -1;
        }
    }

    /** 等下载完成并拉起安装（在后台线程调用） */
    public static boolean waitAndInstall(Activity a, long id, long timeoutMs) {
        DownloadManager dm = (DownloadManager) a.getSystemService(Context.DOWNLOAD_SERVICE);
        if (dm == null) return false;
        long start = System.currentTimeMillis();
        while (System.currentTimeMillis() - start < timeoutMs) {
            DownloadManager.Query q = new DownloadManager.Query().setFilterById(id);
            try (android.database.Cursor c = dm.query(q)) {
                if (c != null && c.moveToFirst()) {
                    int status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                    if (status == DownloadManager.STATUS_SUCCESSFUL) {
                        Uri uri = dm.getUriForDownloadedFile(id);
                        if (uri == null) return false;
                        Intent i = new Intent(Intent.ACTION_VIEW);
                        i.setDataAndType(uri, "application/vnd.android.package-archive");
                        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                        a.startActivity(i);
                        return true;
                    } else if (status == DownloadManager.STATUS_FAILED) {
                        return false;
                    }
                }
            } catch (Exception e) {
                return false;
            }
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                return false;
            }
        }
        return false;
    }
}


