package com.vadertus.evalhelper;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Calendar;

/**
 * 定时：12:30 / 18:00 / 23:00 / 次日 10:00
 */
public class Scheduler {

    private static final int[] HOURS = {10, 12, 18, 23};
    private static final int[] MINUTES = {0, 30, 0, 0};
    private static final int BASE_REQ = 3000;

    public static void schedule(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        for (int i = 0; i < HOURS.length; i++) {
            PendingIntent pi = pending(ctx, i);
            long at = nextTrigger(HOURS[i], MINUTES[i]);
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
                } else {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
                }
            } catch (SecurityException e) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            }
        }
    }

    public static void cancel(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        for (int i = 0; i < HOURS.length; i++) {
            am.cancel(pending(ctx, i));
        }
    }

    private static PendingIntent pending(Context ctx, int idx) {
        Intent i = new Intent(ctx, AlarmReceiver.class);
        i.setAction(EvalService.ACTION_RUN);
        return PendingIntent.getBroadcast(ctx, BASE_REQ + idx, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static long nextTrigger(int hour, int minute) {
        Calendar c = Calendar.getInstance();
        Calendar t = (Calendar) c.clone();
        t.set(Calendar.HOUR_OF_DAY, hour);
        t.set(Calendar.MINUTE, minute);
        t.set(Calendar.SECOND, 0);
        t.set(Calendar.MILLISECOND, 0);
        if (t.getTimeInMillis() <= c.getTimeInMillis()) {
            t.add(Calendar.DAY_OF_MONTH, 1);
        }
        return t.getTimeInMillis();
    }
}
