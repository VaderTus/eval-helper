package com.vadertus.evalhelper;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.OverScroller;

/**
 * 三张表拼成的一条“长纸”。
 * 松手后用自己的 Scroller 做减速滑动 + 吸附，跟 ViewPager 一个思路。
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
    private final FrameLayout[] panels = new FrameLayout[3];
    private final OverScroller scroller;
    private final int slop;

    private int week = 1, minWeek = 1, maxWeek = 20;
    private float downX, downY, lastVx = 0;
    private boolean horizontal = false;
    private boolean built = false;
    private int pendingPage = 1;
    private VelocityTracker vt;

    public WeekStrip(Context c) {
        super(c);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        scroller = new OverScroller(c);
        setHorizontalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_NEVER);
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
        if (built) {
            refill();
            scrollTo(getWidth(), 0);
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        int w = getWidth();
        if (!built && w > 0) {
            buildPanels(w);
        }
    }

    private void buildPanels(int w) {
        container.removeAllViews();
        for (int i = 0; i < 3; i++) {
            FrameLayout f = new FrameLayout(getContext());
            f.setLayoutParams(new LinearLayout.LayoutParams(w, ViewGroup.LayoutParams.WRAP_CONTENT));
            panels[i] = f;
            container.addView(f);
        }
        built = true;
        refill();
        post(() -> scrollTo(getWidth(), 0));
    }

    private void refill() {
        if (builder == null || panels[0] == null) return;
        for (int i = 0; i < 3; i++) {
            int wk = week + i - 1;
            panels[i].removeAllViews();
            View v = builder.build(wk);
            v.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            panels[i].addView(v);
        }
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
                lastVx = 0;
                pendingPage = 1;
                if (!scroller.isFinished()) scroller.abortAnimation();
                if (vt == null) vt = VelocityTracker.obtain();
                vt.clear();
                vt.addMovement(ev);
                break;
            case MotionEvent.ACTION_MOVE: {
                if (vt != null) vt.addMovement(ev);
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
        if (vt == null) vt = VelocityTracker.obtain();
        vt.addMovement(ev);
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            vt.computeCurrentVelocity(1000);
            lastVx = vt.getXVelocity();
            vt.recycle();
            vt = null;
            post(this::snap);
        }
        return super.onTouchEvent(ev);
    }

    /** 惯性由我们自己的 scroller 接管，避免和 HorizontalScrollView 打架 */
    @Override
    public void fling(int velocityX) {
    }

    private void snap() {
        int w = getWidth();
        if (w <= 0) return;
        int x = getScrollX();
        int page = Math.round((float) x / w);
        if (Math.abs(x - w) > w * 0.02f) {
            page = x > w ? 2 : 0;
        } else {
            page = 1;
        }
        if (Math.abs(lastVx) > 420) {
            page = lastVx < 0 ? 2 : 0;
        }
        if (page == 0 && week <= minWeek) page = 1;
        if (page == 2 && week >= maxWeek) page = 1;

        int dx = page * w - x;
        if (dx == 0) {
            if (page != 1) commitPage(page);
            return;
        }
        pendingPage = page;
        scroller.startScroll(x, 0, dx, 0, 260);
        postInvalidateOnAnimation();
    }

    @Override
    public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollTo(scroller.getCurrX(), 0);
            postInvalidateOnAnimation();
        } else if (pendingPage != 1) {
            int p = pendingPage;
            pendingPage = 1;
            commitPage(p);
        }
    }

    private void commitPage(int page) {
        int target = week + (page == 2 ? 1 : -1);
        if (target < minWeek || target > maxWeek) {
            scrollTo(getWidth(), 0);
            return;
        }
        week = target;
        refill();
        scrollTo(getWidth(), 0);
        if (listener != null) listener.onWeek(week);
    }
}
