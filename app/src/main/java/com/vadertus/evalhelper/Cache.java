package com.vadertus.evalhelper;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 本地缓存：课表 / 考试 / 网考号。带 sig，变了才覆盖。
 */
public class Cache {

    private static final String PREFS = "cache";

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String get(Context c, String key) {
        return sp(c).getString(key, null);
    }

    public static void put(Context c, String key, String value) {
        sp(c).edit().putString(key, value).apply();
    }

    public static JSONArray getArray(Context c, String key) {
        try {
            String s = get(c, key);
            return s == null ? new JSONArray() : new JSONArray(s);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public static JSONObject getObject(Context c, String key) {
        try {
            String s = get(c, key);
            return s == null ? new JSONObject() : new JSONObject(s);
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    /** 整学期课表：缓存优先，刷新后若 sig 变了就覆盖 */
    public static JSONArray term(Context c, boolean forceRefresh) {
        JSONArray cached = getArray(c, "term");
        if (!forceRefresh && cached.length() > 0) {
            // 后台刷新
            new Thread(() -> refreshTerm(c)).start();
            return cached;
        }
        return refreshTerm(c);
    }

    private static JSONArray refreshTerm(Context c) {
        try {
            JSONArray fresh = JwEngine.fetchTerm();
            if (fresh.length() > 0) {
                String sig = c.getSharedPreferences("eval_helper", Context.MODE_PRIVATE)
                        .getString("acc", "") + "|" + JwEngine.semesterCode() + "|" + fresh.length();
                String old = get(c, "termSig");
                if (!sig.equals(old) || getArray(c, "term").length() == 0) {
                    put(c, "term", fresh.toString());
                    put(c, "termSig", sig);
                }
                return fresh;
            }
        } catch (Exception e) { }
        return getArray(c, "term");
    }

    public static JSONObject examNumbers(Context c) {
        long ts = sp(c).getLong("numbersTs", 0);
        String s = get(c, "numbers");
        if (s != null && System.currentTimeMillis() - ts < 24L * 3600 * 1000) {
            try { return new JSONObject(s); } catch (Exception e) { }
        }
        JSONObject n = JwEngine.examNumbers();
        put(c, "numbers", n.toString());
        sp(c).edit().putLong("numbersTs", System.currentTimeMillis()).apply();
        return n;
    }

    public static JSONArray week(Context c, int week) {
        try {
            JSONArray fresh = JwEngine.fetchWeek(week);
            if (fresh.length() > 0) {
                put(c, "week_" + week, fresh.toString());
            }
            return fresh;
        } catch (Exception e) {
            return getArray(c, "week_" + week);
        }
    }
}

