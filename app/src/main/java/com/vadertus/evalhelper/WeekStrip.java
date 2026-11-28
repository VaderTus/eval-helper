package com.vadertus.evalhelper;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;

/**
 * 三张表拼成的一条“长纸”：左（上周）中（本周）右（下周）。
 * 拖动时相邻表是连着的，松手吸附到中间，再重建两侧。
 */
public class WeekStrip extends HorizontalScrollView {

    public interface Builder {
        View build(int week);
    }

    public interface OnWeekChanged {
        void onWeek(int week);
    }

    public interface OnOffset {
        void onOffset(float dx);
    }

    private Builder builder;
    private OnWeekChanged listener;
    private OnOffset offsetListener;

    private final LinearLayout container;
    private final int slop;
    private int week = 1, minWeek = 1, maxWeek = 20;
    private float downX, downY;
    private boolean horizontal = false;
    private boolean rebuilding = false;
    private int lastWidth = 0;

    public WeekStrip(Context c) {
        super(c);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        setHorizontalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_NEVER);
        setFillViewport(false);
        container = new LinearLayout(c);
        container.setOrientation(LinearLayout.HORIZONTAL);
        addView(container, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    public void setBuilder(Builder b) {
        builder = b;
    }

    public void setOnWeekChanged(OnWeekChanged l) {
        listener = l;
    }

    public void setOnOffset(OnOffset l) {
        offsetListener = l;
    }

    public int getWeek() {
        return week;
    }

    public void setWeeks(int w, int min, int max) {
        week = Math.max(min, Math.min(max, w));
        minWeek = min;
        maxWeek = max;
        rebuild();
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        int w = getWidth();
        if (w > 0 && w != lastWidth) {
            lastWidth = w;
            rebuild();
        }
    }

    private void rebuild() {
        int w = getWidth();
        if (w <= 0 || builder == null) return;
        rebuilding = true;
        container.removeAllViews();
        for (int i = -1; i <= 1; i++) {
            View page = builder.build(week + i);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, ViewGroup.LayoutParams.WRAP_CONTENT);
            page.setLayoutParams(lp);
            container.addView(page);
        }
        scrollTo(w, 0);
        requestLayout();
        post(() -> {
            scrollTo(getWidth(), 0);
            rebuilding = false;
        });
        if (offsetListener != null) offsetListener.onOffset(0);
    }

    @Override
    protected void onScrollChanged(int l, int t, int oldl, int oldt) {
        super.onScrollChanged(l, t, oldl, oldt);
        if (offsetListener != null) offsetListener.onOffset(getWidth() - l);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getX();
                downY = ev.getY();
                horizontal = false;
                break;
            case MotionEvent.ACTION_MOVE: {
                float dx = Math.abs(ev.getX() - downX);
                float dy = Math.abs(ev.getY() - downY);
                if (!horizontal && dx > slop && dx > dy * 1.5f) {
                    horizontal = true;
                }
                if (!horizontal && dy > slop * 1.2f) {
                    return false;
                }
                break;
            }
        }
        return super.onInterceptTouchEvent(ev);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            postDelayed(this::snap, 60);
        }
        return super.onTouchEvent(ev);
    }

    private void snap() {
        if (rebuilding) return;
        int w = getWidth();
        if (w <= 0) return;
        int page = Math.round((float) getScrollX() / w);
        if (page == 1) {
            smoothScrollTo(w, 0);
            return;
        }
        int target = week + (page == 2 ? 1 : -1);
        if (target < minWeek || target > maxWeek) {
            smoothScrollTo(w, 0);
            return;
        }
        week = target;
        rebuild();
        if (listener != null) listener.onWeek(week);
    }
}

