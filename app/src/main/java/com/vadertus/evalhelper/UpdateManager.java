package com.vadertus.evalhelper;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Environment;
import android.webkit.URLUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * 应用内更新：查 GitHub 最新 Release → 下载 → 拉起安装。
 */
public class UpdateManager {

    public static final String API = "https://api.github.com/repos/VaderTus/eval-helper/releases/latest";
    /** 国内可用：jsDelivr 上的版本文件（不依赖 GitHub 直连） */
    public static final String CHANNEL = "https://cdn.jsdelivr.net/gh/VaderTus/eval-helper@main/docs/version.json";

    public static class Info {
        public int code;
        public String tag;
        public String apkUrl;
        public String notes;
    }

    public static Info check() {
        Info viaApi = checkApi();
        if (viaApi != null && viaApi.code > 0) return viaApi;
        return checkChannel();
    }

    /** 依次尝试的下载源 */
    public static List<String> candidates(Info info) {
        List<String> urls = new ArrayList<>();
        if (info.apkUrl != null && !info.apkUrl.isEmpty()) urls.add(info.apkUrl);
        if (info.tag != null && !info.tag.isEmpty()) {
            urls.add("https://github.com/VaderTus/eval-helper/releases/download/" + info.tag + "/smuhelper.apk");
            urls.add("https://ghproxy.net/https://github.com/VaderTus/eval-helper/releases/download/" + info.tag + "/smuhelper.apk");
        }
        urls.add("https://cdn.jsdelivr.net/gh/VaderTus/eval-helper@main/docs/apk/smuhelper.apk");
        return urls;
    }

    private static Info checkChannel() {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(CHANNEL + "?t=" + (System.currentTimeMillis() / 3600000L)).openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(12000);
            conn.setRequestProperty("User-Agent", "smuhelper");
            InputStream is = conn.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            JSONObject j = new JSONObject(bos.toString("UTF-8"));
            Info info = new Info();
            info.code = j.optInt("versionCode", 0);
            info.tag = j.optString("versionName", "");
            info.apkUrl = j.optString("url", "");
            info.notes = "";
            if (info.code <= 0 || info.apkUrl.isEmpty()) return null;
            return info;
        } catch (Exception e) {
            return null;
        }
    }

    private static Info checkApi() {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(API).openConnection();
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(20000);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", "eval-helper");
            InputStream is = conn.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            JSONObject j = new JSONObject(bos.toString("UTF-8"));

            Info info = new Info();
            info.tag = j.optString("tag_name", "");
            info.notes = j.optString("body", "");
            int lastDot = info.tag.lastIndexOf('.');
            info.code = lastDot >= 0 ? Integer.parseInt(info.tag.substring(lastDot + 1).trim()) : 0;

            JSONArray assets = j.optJSONArray("assets");
            for (int i = 0; assets != null && i < assets.length(); i++) {
                JSONObject a = assets.getJSONObject(i);
                String name = a.optString("name", "");
                if (name.endsWith(".apk")) {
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

    /** 用系统下载管理器下载，返回 downloadId */
    public static long download(Activity a, String url) {
        DownloadManager dm = (DownloadManager) a.getSystemService(Context.DOWNLOAD_SERVICE);
        if (dm == null) return -1;
        DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
        req.setTitle("eval-helper.apk");
        req.setDescription("评课助手新版本");
        req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        req.setDestinationInExternalFilesDir(a, Environment.DIRECTORY_DOWNLOADS, "eval-helper.apk");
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



