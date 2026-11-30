package com.vadertus.evalhelper;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

public class EvalService extends Service {

    public static final String CHANNEL = "eval_helper";
    public static final int NOTI_ID = 1001;
    public static final String ACTION_RUN = "com.vadertus.evalhelper.RUN";

    private Handler handler;
    private Runnable keepAlive;

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();
        startForeground(NOTI_ID, buildNotification("评课助手运行中", "后台保活中", false));

        handler = new Handler(Looper.getMainLooper());
        keepAlive = new Runnable() {
            @Override
            public void run() {
                new Thread(() -> {
                    if (!JwEngine.cookie().isEmpty() && !JwEngine.sessionAlive()) {
                        MainActivity.requestAutoLogin();
                    }
                }).start();
                handler.postDelayed(this, 10 * 60 * 1000L);
            }
        };
        handler.post(keepAlive);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_RUN.equals(intent.getAction())) {
            new Thread(this::runEvaluation).start();
        }
        return START_STICKY;
    }

    private void runEvaluation() {
        try {
            if (!ensureLoggedIn(90000L)) {
                postNotification("定时评课跳过", "登录失效，自动登录没成功，打开 App 看看", true);
                return;
            }
            String summary = BatchRunner.runPending(this);
            postNotification("定时评课完成", summary, true);
        } catch (Exception e) {
            postNotification("定时评课失败", String.valueOf(e.getMessage()), true);
        }
    }

    private boolean ensureLoggedIn(long timeoutMs) {
        if (JwEngine.sessionAlive()) return true;
        MainActivity.requestAutoLogin();
        long end = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < end) {
            try {
                Thread.sleep(3000);
            } catch (InterruptedException e) {
                return JwEngine.sessionAlive();
            }
            if (JwEngine.sessionAlive()) return true;
        }
        return false;
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL, "评课助手", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("后台保活与定时评课");
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    private Notification buildNotification(String title, String text, boolean alert) {
        Intent i = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            b = new Notification.Builder(this, CHANNEL);
        } else {
            b = new Notification.Builder(this);
        }
        b.setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentIntent(pi)
                .setOngoing(!alert);
        if (alert) {
            b.setAutoCancel(true);
        }
        return b.build();
    }

    private void postNotification(String title, String text, boolean alert) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.notify((int) (System.currentTimeMillis() % 100000), buildNotification(title, text, alert));
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        if (handler != null && keepAlive != null) handler.removeCallbacks(keepAlive);
        super.onDestroy();
    }
}




