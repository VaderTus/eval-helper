package com.vadertus.evalhelper;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 课表页：表头固定，网格横向是“三张连着的纸”，纵向可滚。
 */
public class TimetableTab {

    private static final int SECTIONS = 14;
    private static final String[] DAYS = {"一", "二", "三", "四", "五", "六", "日"};
    private static final int MIN_WEEK = 1, MAX_WEEK = 20;
    private static final int TIME_COL = 34;

    private final Activity act;
    private final FrameLayout host;
    private final int primary, sub, textColor, cardColor, lineColor;

    private int week;
    private TextView titleView;
    private HorizontalScrollView headerStrip;
    private WeekStrip gridStrip;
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
        this.week = Math.max(MIN_WEEK, Math.min(MAX_WEEK, JwEngine.currentWeek()));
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
        render();

        new Thread(() -> {
            boolean changed = false;
            for (int w = week - 1; w <= week + 1; w++) {
                if (w < MIN_WEEK || w > MAX_WEEK) continue;
                JSONArray cached = Cache.getArray(act, "week_" + w);
                try {
                    JSONArray fresh = JwEngine.fetchWeek(w);
                    if (fresh.length() > 0 && (cached.length() == 0 || !fresh.toString().equals(cached.toString()))) {
                        Cache.put(act, "week_" + w, fresh.toString());
                        if (w == week) changed = true;
                    }
                } catch (Exception e) { }
            }
            final boolean c = changed;
            act.runOnUiThread(() -> {
                loading = false;
                if (c && gridStrip != null) {
                    gridStrip.setWeeks(week, MIN_WEEK, MAX_WEEK);
                }
            });
        }).start();
    }

    private void render() {
        host.removeAllViews();

        LinearLayout page = new LinearLayout(act);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(10), dp(10), dp(10), 0);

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
        prev.setOnClickListener(v -> moveWeek(-1));

        titleView = new TextView(act);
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
        next.setOnClickListener(v -> moveWeek(1));

        head.addView(prev);
        head.addView(titleView);
        head.addView(next);
        page.addView(head);

        // 表头（月份 + 星期 + 日期），跟着网格横向移动
        headerStrip = new HorizontalScrollView(act);
        headerStrip.setHorizontalScrollBarEnabled(false);
        headerStrip.setOverScrollMode(View.OVER_SCROLL_NEVER);
        headerStrip.setEnabled(false);
        headerStrip.setPadding(0, dp(7), 0, dp(3));
        page.addView(headerStrip, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 网格
        gridStrip = new WeekStrip(act);
        gridStrip.setBuilder(this::buildGrid);
        gridStrip.setOnWeekChanged(w -> {
            week = w;
            if (titleView != null) titleView.setText("第 " + w + " 周");
            buildHeaderStrip();
        });
        gridStrip.setOnOffset(dx -> {
            if (headerStrip != null && gridStrip != null) {
                headerStrip.scrollTo(gridStrip.getScrollX(), 0);
            }
        });

        ScrollView vscroll = new ScrollView(act);
        vscroll.addView(gridStrip);
        page.addView(vscroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView foot = new TextView(act);
        foot.setText("左右拖动切周");
        foot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        foot.setTextColor(sub);
        foot.setPadding(0, dp(6), 0, dp(8));
        foot.setGravity(Gravity.CENTER);
        page.addView(foot);

        host.addView(page);

        gridStrip.post(() -> {
            gridStrip.setWeeks(week, MIN_WEEK, MAX_WEEK);
            buildHeaderStrip();
        });
    }

    private void buildHeaderStrip() {
        if (headerStrip == null) return;
        int w = gridStrip != null && gridStrip.getWidth() > 0 ? gridStrip.getWidth() : act.getResources().getDisplayMetrics().widthPixels - dp(20);
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = -1; i <= 1; i++) {
            View h = buildHeader(week + i);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, ViewGroup.LayoutParams.WRAP_CONTENT);
            h.setLayoutParams(lp);
            row.addView(h);
        }
        headerStrip.removeAllViews();
        headerStrip.addView(row);
        headerStrip.post(() -> {
            if (headerStrip != null && gridStrip != null) {
                headerStrip.scrollTo(gridStrip.getScrollX(), 0);
            }
        });
    }

    private View buildHeader(int w) {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);

        long monday = JwEngine.firstMondayMillis();
        int month = 0;
        int[] days = new int[7];
        if (monday > 0) {
            java.util.Calendar c = java.util.Calendar.getInstance();
            c.setTimeInMillis(monday + (long) (w - 1) * 7 * 86400000L);
            month = c.get(java.util.Calendar.MONTH) + 1;
            for (int i = 0; i < 7; i++) {
                java.util.Calendar d = java.util.Calendar.getInstance();
                d.setTimeInMillis(monday + ((long) (w - 1) * 7 + i) * 86400000L);
                days[i] = d.get(java.util.Calendar.DAY_OF_MONTH);
            }
        }

        LinearLayout dayRow = new LinearLayout(act);
        dayRow.setOrientation(LinearLayout.HORIZONTAL);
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
        box.addView(dayRow);

        LinearLayout dateRow = new LinearLayout(act);
        dateRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView sp = new TextView(act);
        sp.setLayoutParams(new LinearLayout.LayoutParams(dp(TIME_COL), ViewGroup.LayoutParams.WRAP_CONTENT));
        dateRow.addView(sp);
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
        box.addView(dateRow);
        return box;
    }

    private View buildGrid(int w) {
        int cellH = dp(64);
        JSONArray rows = Cache.getArray(act, "week_" + w);

        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout leftCol = new LinearLayout(act);
        leftCol.setOrientation(LinearLayout.VERTICAL);
        leftCol.setLayoutParams(new LinearLayout.LayoutParams(dp(TIME_COL), ViewGroup.LayoutParams.WRAP_CONTENT));
        for (int s = 1; s <= SECTIONS; s++) {
            TextView t = new TextView(act);
            t.setText(s + "\n" + Periods.start(s) + "\n" + Periods.end(s));
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8);
            t.setTextColor(sub);
            t.setGravity(Gravity.CENTER);
            t.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, cellH));
            leftCol.addView(t);
        }
        row.addView(leftCol);

        LinearLayout daysBox = new LinearLayout(act);
        daysBox.setOrientation(LinearLayout.HORIZONTAL);
        daysBox.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        for (int col = 0; col < 7; col++) {
            FrameLayout column = new FrameLayout(act);
            column.setLayoutParams(new LinearLayout.LayoutParams(0, cellH * SECTIONS, 1f));
            daysBox.addView(column);
        }
        row.addView(daysBox);

        for (int i = 0; i < rows.length(); i++) {
            JSONObject r = rows.optJSONObject(i);
            if (r == null) continue;
            int day = r.optInt("xq", 0);
            if (day < 1 || day > 7) continue;
            int st = JwEngine.startSection(r);
            int en = JwEngine.endSection(r);
            if (st < 1) st = 1;
            if (en > SECTIONS) en = SECTIONS;
            if (st > en) continue;

            FrameLayout column = (FrameLayout) daysBox.getChildAt(day - 1);
            TextView block = new TextView(act);
            String room = r.optString("jxcdmc");
            String name = r.optString("kcmc");
            if (name.length() > 8) name = name.substring(0, 8);
            block.setText(name + "\n@" + (room.isEmpty() ? "不用场地" : room));
            block.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            block.setPadding(dp(3), dp(3), dp(3), dp(3));
            block.setGravity(Gravity.CENTER);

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
        return row;
    }

    private void moveWeek(int dir) {
        if (gridStrip == null) return;
        gridStrip.setWeeks(week + dir, MIN_WEEK, MAX_WEEK);
        week = gridStrip.getWeek();
        if (titleView != null) titleView.setText("第 " + week + " 周");
        buildHeaderStrip();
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
        g.setColor(Themes.dialogBg(base));
        g.setCornerRadius(dp(20));
        box.setBackground(g);
        box.setPadding(dp(20), dp(18), dp(20), dp(20));

        TextView t = new TextView(act);
        t.setText(kcmc);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        t.setTextColor(ink);
        t.setTypeface(null, Typeface.BOLD);
        box.addView(t);

        TextView line = new TextView(act);
        line.setText("第 " + st + "-" + en + " 节 · " + Periods.start(st) + "-" + Periods.end(en));
        line.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        line.setTextColor(Themes.mix(ink, Themes.blockBg(base), 0.35f));
        line.setPadding(0, dp(4), 0, dp(12));
        box.addView(line);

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


