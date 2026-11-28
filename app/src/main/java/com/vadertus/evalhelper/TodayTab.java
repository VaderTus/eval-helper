package com.vadertus.evalhelper;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 今日页：日期/周次、最近考试倒计时、今日/明日课程、近期考试。
 */
public class TodayTab {

    private final Activity act;
    private final FrameLayout host;
    private final int primary, sub, textColor, cardColor, lineColor, onPrimary;

    public TodayTab(Activity act, FrameLayout host, int primary, int onPrimary, int sub,
                    int textColor, int cardColor, int lineColor) {
        this.act = act;
        this.host = host;
        this.primary = primary;
        this.onPrimary = onPrimary;
        this.sub = sub;
        this.textColor = textColor;
        this.cardColor = cardColor;
        this.lineColor = lineColor;
    }

    private int dp(int v) {
        return (int) (v * act.getResources().getDisplayMetrics().density);
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    public void load(boolean force) {
        host.removeAllViews();
        TextView t = new TextView(act);
        t.setText("加载中…");
        t.setTextColor(sub);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(80), 0, 0);
        host.addView(t);

        new Thread(() -> {
            JSONArray term = Cache.term(act, force);
            int week = JwEngine.currentWeek();
            JSONArray weekRows = Cache.week(act, week);
            JSONObject numbers = JwEngine.examNumbers();
            act.runOnUiThread(() -> render(term, week, weekRows, numbers));
        }).start();
    }

    private static int todayXq() {
        Calendar c = Calendar.getInstance();
        int dow = c.get(Calendar.DAY_OF_WEEK); // 1=Sun
        return (dow + 5) % 7 + 1; // Mon=1
    }

    private void render(JSONArray term, int week, JSONArray weekRows, JSONObject numbers) {
        host.removeAllViews();
        ScrollView sc = new ScrollView(act);
        LinearLayout page = new LinearLayout(act);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(14), dp(14), dp(14), dp(14));

        Calendar now = Calendar.getInstance();
        String[] wd = {"日", "一", "二", "三", "四", "五", "六"};
        String dateStr = String.format("%d月%d日 · 周%s · 第 %d 周",
                now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH),
                wd[now.get(Calendar.DAY_OF_WEEK) - 1], week);

        TextView title = new TextView(act);
        title.setText(dateStr);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTextColor(textColor);
        title.setTypeface(null, Typeface.BOLD);
        page.addView(title);

        // 最近考试倒计时
        JSONObject nearest = null;
        long nearestTime = Long.MAX_VALUE;
        long monday = JwEngine.firstMondayMillis();
        List<JSONObject> exams = new ArrayList<>();
        for (int i = 0; i < term.length(); i++) {
            JSONObject r = term.optJSONObject(i);
            if (r == null) continue;
            if (!r.optString("jxhjmc").contains("考试") && !r.optString("khfsmc").contains("考试")) continue;
            long et = examMillis(r, monday);
            if (et <= 0) continue;
            try { r.put("_examMillis", et); } catch (Exception ex) { continue; }
            if (et > System.currentTimeMillis()) {
                exams.add(r);
                if (et < nearestTime) { nearestTime = et; nearest = r; }
            }
        }
        Collections.sort(exams, new Comparator<JSONObject>() {
            @Override
            public int compare(JSONObject a, JSONObject b) {
                long x = a.optLong("_examMillis"), y = b.optLong("_examMillis");
                return Long.compare(x, y);
            }
        });

        page.addView(card(buildCountdown(nearest, nearestTime)));
        page.addView(card(buildTodayCourses(week, weekRows)));
        page.addView(card(buildTomorrow(term, week)));
        page.addView(card(buildExams(exams, numbers)));

        // 一键评随堂（占位）
        TextView btn = new TextView(act);
        btn.setText("一键评随堂");
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        btn.setTextColor(onPrimary);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(0, dp(12), 0, dp(12));
        btn.setBackground(round(primary, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        btn.setLayoutParams(lp);
        btn.setOnClickListener(v -> android.widget.Toast.makeText(act,
                "暂无随堂评任务，等有任务时这个按钮就能用", android.widget.Toast.LENGTH_LONG).show());
        page.addView(btn);

        sc.addView(page);
        host.addView(sc);
    }

    private LinearLayout card(LinearLayout content) {
        LinearLayout c = new LinearLayout(act);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(cardColor, 16));
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        c.setLayoutParams(lp);
        c.addView(content);
        return c;
    }

    private LinearLayout section(String title) {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(act);
        t.setText(title);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        t.setTextColor(textColor);
        t.setTypeface(null, Typeface.BOLD);
        box.addView(t);
        return box;
    }

    private LinearLayout buildCountdown(JSONObject nearest, long t) {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        if (nearest == null) {
            TextView a = new TextView(act);
            a.setText("最近考试");
            a.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            a.setTextColor(textColor);
            a.setTypeface(null, Typeface.BOLD);
            box.addView(a);
            TextView b = new TextView(act);
            b.setText("暂无待考");
            b.setTextColor(sub);
            box.addView(b);
            return box;
        }
        long diff = t - System.currentTimeMillis();
        long days = diff / (24 * 3600 * 1000);
        long hours = (diff / 3600000) % 24;
        TextView a = new TextView(act);
        a.setText("距 " + nearest.optString("kcmc") + " 考试还有");
        a.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        a.setTextColor(sub);
        box.addView(a);
        TextView b = new TextView(act);
        b.setText(days + " 天 " + hours + " 小时");
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        b.setTextColor(primary);
        b.setTypeface(null, Typeface.BOLD);
        box.addView(b);
        TextView c = new TextView(act);
        c.setText(fmt(t) + " · " + (nearest.optString("jxcdmc").isEmpty() ? "地点待定" : nearest.optString("jxcdmc")));
        c.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        c.setTextColor(sub);
        box.addView(c);
        return box;
    }

    private LinearLayout buildTodayCourses(int week, JSONArray weekRows) {
        LinearLayout box = section("今日课程");
        int xq = todayXq();
        List<JSONObject> list = new ArrayList<>();
        for (int i = 0; i < weekRows.length(); i++) {
            JSONObject r = weekRows.optJSONObject(i);
            if (r != null && r.optInt("xq", 0) == xq) list.add(r);
        }
        sortBySection(list);
        if (list.isEmpty()) {
            TextView t = new TextView(act);
            t.setText("今天没有课");
            t.setTextColor(sub);
            t.setPadding(0, dp(6), 0, 0);
            box.addView(t);
            return box;
        }
        for (JSONObject r : list) box.addView(courseLine(r));
        return box;
    }

    private LinearLayout buildTomorrow(JSONArray term, int week) {
        LinearLayout box = section("明日课程");
        int tomorrowXq = todayXq() % 7 + 1;
        int tomorrowWeek = week;
        Calendar now = Calendar.getInstance();
        if (now.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) tomorrowWeek = week + 1;
        JSONArray src = (tomorrowWeek == week) ? Cache.getArray(act, "week_" + week) : term;
        List<JSONObject> list = new ArrayList<>();
        for (int i = 0; i < src.length(); i++) {
            JSONObject r = src.optJSONObject(i);
            if (r == null) continue;
            if (r.optInt("xq", 0) != tomorrowXq) continue;
            if (!inWeek(r, tomorrowWeek)) continue;
            list.add(r);
        }
        sortBySection(list);
        if (list.isEmpty()) {
            TextView t = new TextView(act);
            t.setText("明天没有课");
            t.setTextColor(sub);
            t.setPadding(0, dp(6), 0, 0);
            box.addView(t);
            return box;
        }
        for (JSONObject r : list) box.addView(courseLine(r));
        return box;
    }

    private LinearLayout buildExams(List<JSONObject> exams, JSONObject numbers) {
        LinearLayout box = section("近期考试");
        if (exams.isEmpty()) {
            TextView t = new TextView(act);
            t.setText("暂无待考");
            t.setTextColor(sub);
            box.addView(t);
            return box;
        }
        int n = Math.min(3, exams.size());
        for (int i = 0; i < n; i++) {
            JSONObject r = exams.get(i);
            LinearLayout row = new LinearLayout(act);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, dp(8), 0, 0);
            TextView a = new TextView(act);
            String no = numbers.optString(r.optString("kcmc"));
            a.setText(r.optString("kcmc") + (no.isEmpty() ? "" : "  [网考号：" + no + "]"));
            a.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            a.setTextColor(textColor);
            row.addView(a);
            TextView b = new TextView(act);
            b.setText(fmt(r.optLong("_examMillis")) + " · " + (r.optString("jxcdmc").isEmpty() ? "待定" : r.optString("jxcdmc")));
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            b.setTextColor(sub);
            row.addView(b);
            box.addView(row);
        }
        return box;
    }

    private LinearLayout courseLine(JSONObject r) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(8), 0, 0);
        TextView time = new TextView(act);
        int st = JwEngine.startSection(r), en = JwEngine.endSection(r);
        time.setText(Periods.start(st) + "\n" + Periods.end(en));
        time.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        time.setTextColor(sub);
        time.setWidth(dp(52));
        row.addView(time);

        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(act);
        name.setText(r.optString("kcmc") + "  第" + st + "-" + en + "节");
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        name.setTextColor(textColor);
        col.addView(name);
        TextView where = new TextView(act);
        where.setText(r.optString("jxcdmc").isEmpty() ? "地点未定" : r.optString("jxcdmc"));
        where.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        where.setTextColor(sub);
        col.addView(where);
        row.addView(col);
        return row;
    }

    private void sortBySection(List<JSONObject> list) {
        Collections.sort(list, new Comparator<JSONObject>() {
            @Override
            public int compare(JSONObject a, JSONObject b) {
                return Integer.compare(JwEngine.startSection(a), JwEngine.startSection(b));
            }
        });
    }

    private boolean inWeek(JSONObject r, int week) {
        String z = r.optString("zc");
        if (z.isEmpty()) return true;
        try {
            for (String s : z.split(",")) {
                if (s.trim().isEmpty()) continue;
                if (Integer.parseInt(s.trim()) == week) return true;
            }
        } catch (Exception e) {
            return true;
        }
        return false;
    }

    private long examMillis(JSONObject r, long monday) {
        try {
            int zc = 0;
            String z = r.optString("zc");
            if (!z.isEmpty()) zc = Integer.parseInt(z.split(",")[0].trim());
            int xq = r.optInt("xq", 1);
            if (monday == 0 || zc <= 0) return 0;
            String q = r.optString("qssj");
            int hh = 0, mm = 0;
            if (q.length() >= 5) {
                hh = Integer.parseInt(q.substring(0, 2));
                mm = Integer.parseInt(q.substring(3, 5));
            }
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(monday);
            c.add(Calendar.DAY_OF_MONTH, (zc - 1) * 7 + (xq - 1));
            c.set(Calendar.HOUR_OF_DAY, hh);
            c.set(Calendar.MINUTE, mm);
            c.set(Calendar.SECOND, 0);
            return c.getTimeInMillis();
        } catch (Exception e) {
            return 0;
        }
    }

    private String fmt(long t) {
        return new SimpleDateFormat("M月d日 HH:mm").format(new java.util.Date(t));
    }
}

