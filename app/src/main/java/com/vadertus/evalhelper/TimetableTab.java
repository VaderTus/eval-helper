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
 * 课表页：14 节网格 + 左右滑动切周 + 点击看详情。
 */
public class TimetableTab {

    private static final int TOTAL_SECTIONS = 14;
    private static final String[] DAYS = {"一", "二", "三", "四", "五", "六", "日"};

    private final Activity act;
    private final FrameLayout host;
    private final int primary;
    private final int sub;
    private final int textColor;
    private final int cardColor;
    private final int lineColor;
    private final int bgColor;

    private int week;
    private JSONArray rows = new JSONArray();
    private LinearLayout gridBox;
    private TextView titleView;
    private boolean loading = false;

    public TimetableTab(Activity act, FrameLayout host, int primary, int sub, int textColor,
                        int cardColor, int lineColor, int bgColor) {
        this.act = act;
        this.host = host;
        this.primary = primary;
        this.sub = sub;
        this.textColor = textColor;
        this.cardColor = cardColor;
        this.lineColor = lineColor;
        this.bgColor = bgColor;
        this.week = JwEngine.currentWeek();
    }

    private int dp(int v) {
        return (int) (v * act.getResources().getDisplayMetrics().density);
    }

    public void load() {
        if (loading) return;
        loading = true;
        new Thread(() -> {
            try {
                rows = JwEngine.fetchWeek(week);
            } catch (Exception e) {
                rows = new JSONArray();
            }
            act.runOnUiThread(() -> {
                loading = false;
                render();
            });
        }).start();
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    public void render() {
        host.removeAllViews();

        ScrollView sc = new ScrollView(act);
        LinearLayout page = new LinearLayout(act);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(12), dp(12), dp(12), dp(12));

        // 周标题
        LinearLayout head = new LinearLayout(act);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setBackground(round(cardColor, 16));
        head.setPadding(dp(12), dp(12), dp(12), dp(12));

        TextView prev = new TextView(act);
        prev.setText("‹");
        prev.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        prev.setTextColor(primary);
        prev.setPadding(dp(8), 0, dp(12), 0);
        prev.setOnClickListener(v -> { week = Math.max(1, week - 1); load(); });

        titleView = new TextView(act);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        titleView.setTextColor(textColor);
        titleView.setTypeface(null, Typeface.BOLD);
        titleView.setGravity(Gravity.CENTER);
        titleView.setText("第 " + week + " 周");
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleView.setLayoutParams(tlp);

        TextView next = new TextView(act);
        next.setText("›");
        next.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        next.setTextColor(primary);
        next.setPadding(dp(12), 0, dp(8), 0);
        next.setOnClickListener(v -> { week = week + 1; load(); });

        head.addView(prev);
        head.addView(titleView);
        head.addView(next);
        page.addView(head, lp());

        // 星期表头
        LinearLayout dayRow = new LinearLayout(act);
        dayRow.setOrientation(LinearLayout.HORIZONTAL);
        dayRow.setPadding(0, dp(10), 0, dp(4));
        for (String d : DAYS) {
            TextView t = new TextView(act);
            t.setText(d);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            t.setTextColor(sub);
            t.setGravity(Gravity.CENTER);
            dayRow.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        page.addView(dayRow, lp());

        // 网格
        gridBox = new LinearLayout(act);
        gridBox.setOrientation(LinearLayout.HORIZONTAL);
        int cellH = dp(46);
        for (int col = 0; col < 7; col++) {
            FrameLayout column = new FrameLayout(act);
            column.setLayoutParams(new LinearLayout.LayoutParams(0, cellH * TOTAL_SECTIONS, 1f));
            gridBox.addView(column);
        }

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

            FrameLayout column = (FrameLayout) gridBox.getChildAt(day - 1);
            TextView block = new TextView(act);
            block.setText(shortName(r) + "\n" + r.optString("jxcdmc"));
            block.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
            block.setTextColor(Color.WHITE);
            block.setPadding(dp(3), dp(3), dp(3), dp(3));
            block.setGravity(Gravity.TOP);

            int color = parseColor(r.optString("bgcolor"));
            if (color == 0) color = primary;
            GradientDrawable g = new GradientDrawable();
            g.setColor(color);
            g.setCornerRadius(dp(6));
            block.setBackground(g);

            FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, cellH * (en - st + 1) - dp(3));
            blp.topMargin = cellH * (st - 1);
            blp.leftMargin = dp(2);
            blp.rightMargin = dp(2);
            block.setLayoutParams(blp);

            final JSONObject fr = r;
            block.setOnClickListener(v -> showDetail(fr));
            column.addView(block);
        }

        page.addView(gridBox, lp());

        TextView foot = new TextView(act);
        foot.setText("本周 " + count + " 节 · 左右滑动切周 · 点课程看详情");
        foot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        foot.setTextColor(sub);
        foot.setPadding(0, dp(10), 0, 0);
        foot.setGravity(Gravity.CENTER);
        page.addView(foot, lp());

        sc.addView(page);
        host.addView(sc);

        // 左右滑动切周
        final GestureDetector gd = new GestureDetector(act, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null || e2 == null) return false;
                float dx = e2.getX() - e1.getX();
                float dy = e2.getY() - e1.getY();
                if (Math.abs(dx) > Math.abs(dy) * 1.5f && Math.abs(dx) > dp(60)) {
                    if (dx < 0) week = week + 1; else week = Math.max(1, week - 1);
                    load();
                    return true;
                }
                return false;
            }
        });
        sc.setOnTouchListener((v, e) -> {
            gd.onTouchEvent(e);
            return false;
        });
    }

    private LinearLayout.LayoutParams lp() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(8);
        return p;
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
        String date = r.optString("qsrq", "");
        boolean exam = type.contains("考试") || r.optString("khfsmc").contains("考试");
        boolean self = type.contains("自主学习");

        StringBuilder sb = new StringBuilder();
        sb.append("教室：").append(room).append("\n");
        sb.append("教师：").append(tea).append("\n");
        sb.append("环节：").append(type);
        if (self) sb.append("（自主学习）");
        if (exam) sb.append("（考试）");
        sb.append("\n");
        if (!date.isEmpty()) sb.append("日期：").append(date).append("\n");
        if (!time.trim().equals("-")) sb.append("时间：").append(time).append("\n");
        sb.append("\n授课内容：\n").append(content);

        new AlertDialog.Builder(act)
                .setTitle(kcmc)
                .setMessage(sb.toString())
                .setPositiveButton("好", null)
                .show();
    }
}
