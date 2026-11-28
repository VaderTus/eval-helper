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
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 考试页：从整学期课表里筛考试行，按日期排序，附带网考号。
 */
public class ExamTab {

    public static void build(Activity act, FrameLayout host, int primary, int sub,
                             int textColor, int cardColor, int lineColor) {
        host.removeAllViews();
        TextView loading = new TextView(act);
        loading.setText("正在加载考试安排…");
        loading.setTextColor(sub);
        loading.setGravity(Gravity.CENTER);
        loading.setPadding(0, 60, 0, 0);
        host.addView(loading);

        new Thread(() -> {
            List<JSONObject> exams = new ArrayList<>();
            JSONObject numbers = JwEngine.examNumbers();
            try {
                JSONArray term = JwEngine.fetchTerm();
                long monday = JwEngine.firstMondayMillis();
                for (int i = 0; i < term.length(); i++) {
                    JSONObject r = term.optJSONObject(i);
                    if (r == null) continue;
                    String type = r.optString("jxhjmc");
                    if (!type.contains("考试") && !r.optString("khfsmc").contains("考试")) continue;
                    r.put("_date", dateOf(r, monday));
                    exams.add(r);
                }
            } catch (Exception e) { }

            Collections.sort(exams, new Comparator<JSONObject>() {
                @Override
                public int compare(JSONObject a, JSONObject b) {
                    return a.optString("_date").compareTo(b.optString("_date"));
                }
            });

            act.runOnUiThread(() -> render(act, host, exams, numbers, primary, sub, textColor, cardColor, lineColor));
        }).start();
    }

    private static String dateOf(JSONObject r, long monday) {
        try {
            int zc = 0;
            String z = r.optString("zc");
            if (!z.isEmpty()) zc = Integer.parseInt(z.split(",")[0].trim());
            int xq = r.optInt("xq", 1);
            if (monday == 0 || zc <= 0) return "";
            long t = monday + (zc - 1) * 7L * 24 * 3600 * 1000 + (xq - 1) * 24L * 3600 * 1000;
            return new SimpleDateFormat("yyyy-MM-dd").format(new java.util.Date(t));
        } catch (Exception e) {
            return "";
        }
    }

    private static void render(Activity act, FrameLayout host, List<JSONObject> exams, JSONObject numbers,
                               int primary, int sub, int textColor, int cardColor, int lineColor) {
        host.removeAllViews();
        ScrollView sc = new ScrollView(act);
        LinearLayout page = new LinearLayout(act);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(act, 12), dp(act, 12), dp(act, 12), dp(act, 12));

        TextView head = new TextView(act);
        head.setText("考试安排 · 共 " + exams.size() + " 场");
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        head.setTextColor(textColor);
        head.setTypeface(null, Typeface.BOLD);
        page.addView(head);

        if (exams.isEmpty()) {
            TextView t = new TextView(act);
            t.setText("没有考试安排");
            t.setTextColor(sub);
            t.setPadding(0, 20, 0, 0);
            page.addView(t);
        }

        for (JSONObject r : exams) {
            LinearLayout card = new LinearLayout(act);
            card.setOrientation(LinearLayout.VERTICAL);
            GradientDrawable g = new GradientDrawable();
            g.setColor(cardColor);
            g.setCornerRadius(dp(act, 14));
            g.setStroke(dp(act, 1), lineColor);
            card.setBackground(g);
            card.setPadding(dp(act, 14), dp(act, 12), dp(act, 14), dp(act, 12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(act, 10);
            card.setLayoutParams(lp);

            String date = r.optString("_date");
            String weekday = "";
            try {
                java.util.Calendar c = java.util.Calendar.getInstance();
                c.setTime(new SimpleDateFormat("yyyy-MM-dd").parse(date));
                String[] wd = {"日", "一", "二", "三", "四", "五", "六"};
                weekday = "周" + wd[c.get(java.util.Calendar.DAY_OF_WEEK) - 1];
            } catch (Exception e) { }

            TextView title = new TextView(act);
            String kcmc = r.optString("kcmc");
            String no = numbers.optString(kcmc);
            title.setText(kcmc + (no.isEmpty() ? "" : "  [网考号：" + no + "]"));
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            title.setTextColor(textColor);
            title.setTypeface(null, Typeface.BOLD);
            card.addView(title);

            TextView when = new TextView(act);
            when.setText(date + " " + weekday + " · " + r.optString("qssj") + "-" + r.optString("jssj"));
            when.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            when.setTextColor(sub);
            when.setPadding(0, dp(act, 4), 0, 0);
            card.addView(when);

            TextView where = new TextView(act);
            where.setText("地点：" + (r.optString("jxcdmc").isEmpty() ? "待定" : r.optString("jxcdmc")));
            where.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            where.setTextColor(sub);
            card.addView(where);

            page.addView(card);
        }

        sc.addView(page);
        host.addView(sc);
    }

    private static int dp(Activity a, int v) {
        return (int) (v * a.getResources().getDisplayMetrics().density);
    }
}
