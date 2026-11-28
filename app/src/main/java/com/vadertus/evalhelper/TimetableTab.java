package com.vadertus.evalhelper;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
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

/**
 * 课表页：左侧节次+时间 + 7 天网格；左右拖动切周（跟手、连续）。
 */
public class TimetableTab {

    private static final int TOTAL_SECTIONS = 14;
    private static final String[] DAYS = {"一", "二", "三", "四", "五", "六", "日"};
    private static final int MAX_WEEK = 20;
    private static final int TIME_COL = 34;

    private final Activity act;
    private final FrameLayout host;
    private final int primary, sub, textColor, cardColor, lineColor;

    private int week;
    private JSONArray rows = new JSONArray();
    private WeekPager pager;
    private boolean loading = false;

    public TimetableTab(Activity act, FrameLayout host, int primary, int sub, int textColor,
                        int cardColor, int lineColor) {
        this.act = act;
        this.host = host;
        this.primary = primary;
        this.sub = sub;
        this.textColor = textColor;
        this.cardColor = cardColor;
        this.lineColor = lineColor;
        this.week = Math.max(1, Math.min(MAX_WEEK, JwEngine.currentWeek()));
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

    public void load() {
        if (loading) return;
        loading = true;

        JSONArray cached = Cache.getArray(act, "week_" + week);
        if (cached.length() > 0) {
            rows = cached;
            render(0);
        }

        new Thread(() -> {
            JSONArray fresh = null;
            try {
                fresh = JwEngine.fetchWeek(week);
            } catch (Exception e) { }
            final JSONArray f = fresh;
            act.runOnUiThread(() -> {
                loading = false;
                if (f != null && f.length() > 0) {
                    if (cached.length() == 0 || !f.toString().equals(cached.toString())) {
                        rows = f;
                        Cache.put(act, "week_" + week, f.toString());
                        render(0);
                    }
                } else if (cached.length() == 0) {
                    render(0);
                }
            });
        }).start();
    }

    public void render(int fromDir) {
        host.removeAllViews();

        pager = new WeekPager(act);
        pager.setEdges(week <= 1, week >= MAX_WEEK);
        pager.setListener(new WeekPager.Listener() {
            @Override
            public void onSwipe(int dir) {
                goWeek(dir);
            }

            @Override
            public void onDrag(float dx) { }
        });

        LinearLayout page = new LinearLayout(act);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(10), dp(10), dp(10), dp(0));

        // 周标题
        LinearLayout head = new LinearLayout(act);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(6), dp(6), dp(6), dp(6));
        head.setBackground(round(cardColor, 14));

        TextView prev = new TextView(act);
        prev.setText("‹");
        prev.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        prev.setTextColor(primary);
        prev.setPadding(dp(10), 0, dp(14), 0);
        prev.setOnClickListener(v -> goWeek(-1));

        TextView titleView = new TextView(act);
        titleView.setText("第 " + week + " 周");
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        titleView.setTextColor(textColor);
        titleView.setTypeface(null, Typeface.BOLD);
        titleView.setGravity(Gravity.CENTER);
        titleView.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView next = new TextView(act);
        next.setText("›");
        next.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        next.setTextColor(primary);
        next.setPadding(dp(14), 0, dp(10), 0);
        next.setOnClickListener(v -> goWeek(1));

        head.addView(prev);
        head.addView(titleView);
        head.addView(next);
        page.addView(head);

        // 月份 + 星期 + 日期
        long monday = JwEngine.firstMondayMillis();
        int month = 0;
        int[] days = new int[7];
        if (monday > 0) {
            java.util.Calendar c = java.util.Calendar.getInstance();
            c.setTimeInMillis(monday + (long) (week - 1) * 7 * 86400000L);
            month = c.get(java.util.Calendar.MONTH) + 1;
            for (int i = 0; i < 7; i++) {
                java.util.Calendar d = java.util.Calendar.getInstance();
                d.setTimeInMillis(monday + ((long) (week - 1) * 7 + i) * 86400000L);
                days[i] = d.get(java.util.Calendar.DAY_OF_MONTH);
            }
        }

        LinearLayout dayRow = new LinearLayout(act);
        dayRow.setOrientation(LinearLayout.HORIZONTAL);
        dayRow.setPadding(0, dp(8), 0, dp(1));
        TextView monthCell = new TextView(act);
        monthCell.setText(month > 0 ? (month + "\n月") : "");
        monthCell.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
        monthCell.setTextColor(sub);
        monthCell.setGravity(Gravity.CENTER);
        monthCell.setLayoutParams(new LinearLayout.LayoutParams(dp(TIME_COL), ViewGroup.LayoutParams.WRAP_CONTENT));
        dayRow.addView(monthCell);
        for (String d : DAYS) {
            TextView t = new TextView(act);
            t.setText(d);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            t.setTextColor(sub);
            t.setGravity(Gravity.CENTER);
            dayRow.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        page.addView(dayRow);

        LinearLayout dateRow = new LinearLayout(act);
        dateRow.setOrientation(LinearLayout.HORIZONTAL);
        dateRow.setPadding(0, 0, 0, dp(4));
        TextView spacer2 = new TextView(act);
        spacer2.setLayoutParams(new LinearLayout.LayoutParams(dp(TIME_COL), ViewGroup.LayoutParams.WRAP_CONTENT));
        dateRow.addView(spacer2);

        int todayDom = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH);
        for (int i = 0; i < 7; i++) {
            TextView t = new TextView(act);
            t.setText(days[i] > 0 ? String.valueOf(days[i]) : "");
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            t.setGravity(Gravity.CENTER);
            if (days[i] == todayDom) {
                t.setTextColor(primary);
                t.setTypeface(null, Typeface.BOLD);
            } else {
                t.setTextColor(textColor);
            }
            dateRow.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        page.addView(dateRow);

        // 网格
        LinearLayout gridWrap = new LinearLayout(act);
        gridWrap.setOrientation(LinearLayout.HORIZONTAL);

        int cellH = dp(56);

        LinearLayout leftCol = new LinearLayout(act);
        leftCol.setOrientation(LinearLayout.VERTICAL);
        leftCol.setLayoutParams(new LinearLayout.LayoutParams(dp(TIME_COL), ViewGroup.LayoutParams.WRAP_CONTENT));
        for (int s = 1; s <= TOTAL_SECTIONS; s++) {
            TextView t = new TextView(act);
            t.setText(s + "\n" + Periods.start(s) + "\n" + Periods.end(s));
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8);
            t.setTextColor(sub);
            t.setGravity(Gravity.CENTER);
            t.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, cellH));
            leftCol.addView(t);
        }
        gridWrap.addView(leftCol);

        LinearLayout daysBox = new LinearLayout(act);
        daysBox.setOrientation(LinearLayout.HORIZONTAL);
        daysBox.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        for (int col = 0; col < 7; col++) {
            FrameLayout column = new FrameLayout(act);
            column.setLayoutParams(new LinearLayout.LayoutParams(0, cellH * TOTAL_SECTIONS, 1f));
            daysBox.addView(column);
        }
        gridWrap.addView(daysBox);

        for (int i = 0; i < rows.length(); i++) {
            JSONObject r = rows.optJSONObject(i);
            if (r == null) continue;
            int day = r.optInt("xq", 0);
            if (day < 1 || day > 7) continue;
            int st = JwEngine.startSection(r);
            int en = JwEngine.endSection(r);
            if (st < 1) st = 1;
            if (en > TOTAL_SECTIONS) en = TOTAL_SECTIONS;
            if (st > en) continue;

            FrameLayout column = (FrameLayout) daysBox.getChildAt(day - 1);
            TextView block = new TextView(act);
            String room = r.optString("jxcdmc");
            String name = r.optString("kcmc");
            if (name.length() > 8) name = name.substring(0, 8);
            block.setText(name + "\n@" + (room.isEmpty() ? "不用场地" : room));
            block.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
            block.setPadding(dp(3), dp(3), dp(3), dp(3));
            block.setGravity(Gravity.TOP);

            int base = Themes.baseOf(r.optString("kcbh") + r.optString("kcmc"));
            GradientDrawable g = new GradientDrawable();
            g.setColor(Themes.blockBg(base));
            g.setCornerRadius(dp(5));
            block.setBackground(g);
            block.setTextColor(Themes.blockInk(base));

            FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, cellH * (en - st + 1) - dp(3));
            blp.topMargin = cellH * (st - 1);
            blp.leftMargin = dp(1);
            blp.rightMargin = dp(1);
            block.setLayoutParams(blp);

            final JSONObject fr = r;
            block.setOnClickListener(v -> showDetail(fr));
            column.addView(block);
        }

        ScrollView gridScroll = new ScrollView(act);
        gridScroll.addView(gridWrap);
        page.addView(gridScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView foot = new TextView(act);
        foot.setText("左右拖动切周");
        foot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        foot.setTextColor(sub);
        foot.setPadding(0, dp(6), 0, dp(8));
        foot.setGravity(Gravity.CENTER);
        page.addView(foot);

        pager.addView(page);
        host.addView(pager);

        if (fromDir != 0) {
            pager.post(() -> {
                float w = pager.getWidth();
                page.setTranslationX(fromDir > 0 ? w : -w);
                page.animate().translationX(0f).setDuration(200)
                        .setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f))
                        .start();
            });
        }
    }

    private void goWeek(int dir) {
        if (loading) return;
        int nw = week + dir;
        if (nw < 1 || nw > MAX_WEEK) {
            render(0);
            return;
        }
        week = nw;
        render(dir);
        load();
    }

    private void showDetail(JSONObject r) {
        String kcmc = r.optString("kcmc");
        String room = r.optString("jxcdmc");
        String tea = r.optString("teaxms");
        String content = r.optString("sknrjj");
        String type = r.optString("jxhjmc");
        boolean exam = type.contains("考试") || r.optString("khfsmc").contains("考试");
        boolean self = type.contains("自主学习");
        int st = JwEngine.startSection(r), en = JwEngine.endSection(r);
        int base = Themes.baseOf(r.optString("kcbh") + kcmc);
        int ink = Themes.blockInk(base);

        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Themes.blockBg(base));
        g.setCornerRadius(dp(20));
        box.setBackground(g);
        box.setPadding(dp(20), dp(18), dp(20), dp(20));

        TextView t = new TextView(act);
        t.setText(kcmc);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        t.setTextColor(ink);
        t.setTypeface(null, Typeface.BOLD);
        box.addView(t);

        TextView metaX = new TextView(act);
        metaX.setText("第 " + st + "-" + en + " 节 · " + Periods.start(st) + "-" + Periods.end(en));
        metaX.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        metaX.setTextColor(Themes.mix(ink, Themes.blockBg(base), 0.35f));
        metaX.setPadding(0, dp(4), 0, dp(10));
        box.addView(metaX);

        String[][] kvs = {
                {"教室", room.isEmpty() ? "不用场地" : room},
                {"教师", tea.isEmpty() ? "—" : tea},
                {"环节", type + (self ? "（自主学习）" : "") + (exam ? "（考试）" : "")},
                {"内容", content.isEmpty() ? "—" : content},
        };
        for (String[] kv : kvs) {
            TextView row = new TextView(act);
            row.setText(kv[0] + "    " + kv[1]);
            row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            row.setTextColor(ink);
            row.setPadding(0, dp(5), 0, dp(5));
            box.addView(row);
        }

        AlertDialog d = new AlertDialog.Builder(act).setView(box).create();
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
        }
        d.show();
    }
}

