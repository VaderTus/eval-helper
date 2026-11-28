package com.vadertus.evalhelper;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 课表页：左侧节次+时间 + 7 天网格；滑动切周带滑动动画。
 */
public class TimetableTab {

    private static final int TOTAL_SECTIONS = 14;
    private static final String[] DAYS = {"一", "二", "三", "四", "五", "六", "日"};

    private final Activity act;
    private final FrameLayout host;
    private final int primary, sub, textColor, cardColor, lineColor;
    private final Themes.Palette palette;

    private int week;
    private JSONArray rows = new JSONArray();
    private ScrollView pageScroll;
    private LinearLayout gridWrap;
    private TextView titleView;
    private boolean loading = false;
    private int slideDir = 0;

    public TimetableTab(Activity act, FrameLayout host, int primary, int sub, int textColor,
                        int cardColor, int lineColor, Themes.Palette palette) {
        this.act = act;
        this.host = host;
        this.primary = primary;
        this.sub = sub;
        this.textColor = textColor;
        this.cardColor = cardColor;
        this.lineColor = lineColor;
        this.palette = palette;
        this.week = JwEngine.currentWeek();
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
            render(true);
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
                        render(cached.length() == 0);
                    }
                } else if (cached.length() == 0) {
                    render(false);
                }
            });
        }).start();
    }

    public void render(boolean animateIn) {
        host.removeAllViews();

        LinearLayout page = new LinearLayout(act);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(10), dp(10), dp(10), dp(10));

        // 顶部周切换
        LinearLayout head = new LinearLayout(act);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(8), dp(8), dp(8), dp(8));
        head.setBackground(round(cardColor, 16));

        TextView prev = new TextView(act);
        prev.setText("‹");
        prev.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        prev.setTextColor(primary);
        prev.setPadding(dp(10), 0, dp(14), 0);
        prev.setOnClickListener(v -> goWeek(-1));

        titleView = new TextView(act);
        titleView.setText("第 " + week + " 周");
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        titleView.setTextColor(textColor);
        titleView.setTypeface(null, Typeface.BOLD);
        titleView.setGravity(Gravity.CENTER);
        titleView.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView next = new TextView(act);
        next.setText("›");
        next.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        next.setTextColor(primary);
        next.setPadding(dp(14), 0, dp(10), 0);
        next.setOnClickListener(v -> goWeek(1));

        head.addView(prev);
        head.addView(titleView);
        head.addView(next);
        page.addView(head);

        // 表头：月份 + 星期 + 日期号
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
        dayRow.setPadding(0, dp(8), 0, dp(2));
        TextView monthCell = new TextView(act);
        monthCell.setText(month > 0 ? (month + "\n月") : "");
        monthCell.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
        monthCell.setTextColor(sub);
        monthCell.setGravity(Gravity.CENTER);
        monthCell.setLayoutParams(new LinearLayout.LayoutParams(dp(42), ViewGroup.LayoutParams.WRAP_CONTENT));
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
        dateRow.setPadding(0, 0, 0, dp(2));
        TextView spacer2 = new TextView(act);
        spacer2.setLayoutParams(new LinearLayout.LayoutParams(dp(42), ViewGroup.LayoutParams.WRAP_CONTENT));
        dateRow.addView(spacer2);

        int todayDom = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH);
        for (int i = 0; i < 7; i++) {
            TextView t = new TextView(act);
            t.setText(days[i] > 0 ? String.valueOf(days[i]) : "");
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            t.setGravity(Gravity.CENTER);
            if (days[i] == todayDom) {
                t.setTextColor(Color.WHITE);
                t.setBackground(round(primary, 20));
                t.setTypeface(null, Typeface.BOLD);
            } else {
                t.setTextColor(textColor);
            }
            dateRow.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        page.addView(dateRow);

        // 网格：左列节次 + 7 天
        gridWrap = new LinearLayout(act);
        gridWrap.setOrientation(LinearLayout.HORIZONTAL);

        int cellH = dp(58);

        LinearLayout leftCol = new LinearLayout(act);
        leftCol.setOrientation(LinearLayout.VERTICAL);
        leftCol.setLayoutParams(new LinearLayout.LayoutParams(dp(42), ViewGroup.LayoutParams.WRAP_CONTENT));
        for (int s = 1; s <= TOTAL_SECTIONS; s++) {
            TextView t = new TextView(act);
            String tm = Periods.start(s);
            String te = Periods.end(s);
            t.setText(s + "\n" + tm + "\n" + te);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8);
            t.setTextColor(sub);
            t.setGravity(Gravity.CENTER);
            t.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, cellH));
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

        int count = 0;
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
            count++;

            FrameLayout column = (FrameLayout) daysBox.getChildAt(day - 1);
            TextView block = new TextView(act);
            String room = r.optString("jxcdmc");
            block.setText(shortName(r) + "\n@" + (room.isEmpty() ? "不用场地" : room));
            block.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            block.setTextColor(textColor);
            block.setPadding(dp(2), dp(2), dp(2), dp(2));
            block.setGravity(Gravity.TOP);

            int blockColor = Themes.blockColor(palette, r.optString("kcmc"));
            GradientDrawable g = new GradientDrawable();
            g.setColor(blockColor);
            g.setCornerRadius(dp(5));
            block.setBackground(g);
            block.setTextColor(Themes.isDark(blockColor) ? Color.WHITE : 0xFF151515);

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
        foot.setText("本周 " + count + " 节 · 左右滑动切周");
        foot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        foot.setTextColor(sub);
        foot.setPadding(0, dp(8), 0, 0);
        foot.setGravity(Gravity.CENTER);
        page.addView(foot);

        host.addView(page);

        if (animateIn && slideDir != 0) {
            float from = slideDir > 0 ? dp(60) : -dp(60);
            gridWrap.setTranslationX(from);
            gridWrap.setAlpha(0.3f);
            gridWrap.animate().translationX(0f).alpha(1f).setDuration(220)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(0.5f)).start();
        }

        final GestureDetector gd = new GestureDetector(act, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null || e2 == null) return false;
                float dx = e2.getX() - e1.getX();
                float dy = e2.getY() - e1.getY();
                if (Math.abs(dx) > Math.abs(dy) * 1.5f && Math.abs(dx) > dp(50)) {
                    goWeek(dx < 0 ? 1 : -1);
                    return true;
                }
                return false;
            }
        });
        gridScroll.setOnTouchListener((v, e) -> {
            gd.onTouchEvent(e);
            return false;
        });
    }

    private void goWeek(int dir) {
        if (loading) return;
        if (dir > 0 && week >= 20) return;
        if (dir < 0 && week <= 1) return;
        slideDir = dir;
        // 先滑出，再加载
        float to = dir > 0 ? -dp(60) : dp(60);
        gridWrap.animate().translationX(to).alpha(0.2f).setDuration(120).withEndAction(() -> {
            week = Math.max(1, week + dir);
            render(false);
            load();
        }).start();
    }

    private String shortName(JSONObject r) {
        String name = r.optString("kcmc");
        if (name.length() > 6) name = name.substring(0, 6);
        return name;
    }

    private int parseColor(String hex) {
        try {
            if (hex == null || hex.isEmpty()) return 0;
            String h = hex.trim();
            if (!h.startsWith("#")) h = "#" + h;
            if (h.length() == 7) return Color.parseColor(h);
        } catch (Exception e) { }
        return 0;
    }

    private void showDetail(JSONObject r) {
        String kcmc = r.optString("kcmc");
        String room = r.optString("jxcdmc", "—");
        String tea = r.optString("teaxms", "—");
        String content = r.optString("sknrjj", "—");
        String type = r.optString("jxhjmc", "—");
        String time = r.optString("qssj") + " - " + r.optString("jssj");
        boolean exam = type.contains("考试") || r.optString("khfsmc").contains("考试");
        boolean self = type.contains("自主学习");

        StringBuilder sb = new StringBuilder();
        sb.append("教室：").append(room.isEmpty() ? "—" : room).append("\n");
        sb.append("教师：").append(tea).append("\n");
        sb.append("环节：").append(type);
        if (self) sb.append("（自主学习）");
        if (exam) sb.append("（考试）");
        sb.append("\n");
        int st = JwEngine.startSection(r), en = JwEngine.endSection(r);
        sb.append("节次：第 ").append(st).append("-").append(en).append(" 节\n");
        if (!time.trim().equals("-")) sb.append("时间：").append(time).append("\n");
        sb.append("\n授课内容：\n").append(content.isEmpty() ? "—" : content);

        new AlertDialog.Builder(act)
                .setTitle(kcmc)
                .setMessage(sb.toString())
                .setPositiveButton("好", null)
                .show();
    }
}






