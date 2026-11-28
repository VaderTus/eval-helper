package com.vadertus.evalhelper;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

/**
 * 左右滑动的“连续长纸”容器：拖拽跟手，松手按距离/速度决定翻页。
 * 方向锁定：只有横向分量明显大于纵向时才接管，避免拇指画弧被误判成上下滚。
 */
public class WeekPager extends FrameLayout {

    public interface Listener {
        void onSwipe(int dir);

        void onDrag(float dx);
    }

    private final int slop;
    private float downX, downY;
    private int lock = 0; // 0 未定, 1 横向, -1 纵向
    private VelocityTracker vt;
    private Listener listener;
    private boolean atStart = false, atEnd = false;

    public WeekPager(Context c) {
        super(c);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public void setEdges(boolean start, boolean end) {
        atStart = start;
        atEnd = end;
    }

    private View child() {
        return getChildCount() > 0 ? getChildAt(0) : null;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getX();
                downY = ev.getY();
                lock = 0;
                if (vt == null) vt = VelocityTracker.obtain();
                vt.clear();
                vt.addMovement(ev);
                return false;
            case MotionEvent.ACTION_MOVE:
                if (lock == 0) {
                    float dx = ev.getX() - downX, dy = ev.getY() - downY;
                    if (Math.abs(dx) > slop || Math.abs(dy) > slop) {
                        if (Math.abs(dx) > Math.abs(dy) * 1.35f) {
                            lock = 1;
                            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                            return true;
                        } else if (Math.abs(dy) > Math.abs(dx) * 1.35f) {
                            lock = -1;
                        }
                    }
                }
                return false;
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (vt == null) vt = VelocityTracker.obtain();
        vt.addMovement(ev);
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_MOVE: {
                if (lock != 1) return false;
                float dx = ev.getX() - downX;
                boolean edge = (atStart && dx > 0) || (atEnd && dx < 0);
                float apply = edge ? dx * 0.32f : dx;
                View c = child();
                if (c != null) c.setTranslationX(apply);
                if (listener != null) listener.onDrag(apply);
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                if (lock != 1) {
                    vt.recycle();
                    vt = null;
                    return false;
                }
                vt.computeCurrentVelocity(1000);
                float vx = vt.getXVelocity();
                vt.recycle();
                vt = null;
                float dx = ev.getX() - downX;
                int w = getWidth();
                boolean flip = Math.abs(dx) > w * 0.28f || Math.abs(vx) > 800;
                boolean edge = (atStart && dx > 0) || (atEnd && dx < 0);
                View c = child();
                if (c == null) return true;
                if (flip && !edge) {
                    final int dir = dx < 0 ? 1 : -1;
                    c.animate().translationX(dir > 0 ? -w : w).setDuration(130)
                            .withEndAction(() -> {
                                if (listener != null) listener.onSwipe(dir);
                            }).start();
                } else {
                    c.animate().translationX(0f).setDuration(170)
                            .setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f))
                            .start();
                }
                lock = 0;
                return true;
            }
        }
        return true;
    }
}
