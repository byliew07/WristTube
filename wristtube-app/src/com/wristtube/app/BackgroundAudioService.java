package com.wristtube.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

/**
 * Keeps the process alive while audio is playing in the background. The actual
 * MediaPlayer lives in MainActivity; this foreground service only prevents the
 * watch from killing the process when the UI is backgrounded or the screen is
 * off. Tapping the notification opens the audio page.
 */
public class BackgroundAudioService extends Service {
    private static final String CHANNEL_ID = "wristtube_bg_audio";
    private static final int NOTIFICATION_ID = 2001;
    private String title = "";

    @Override
    public void onCreate() {
        super.onCreate();
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (Build.VERSION.SDK_INT >= 26 && nm != null) {
                NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "后台收听",
                        NotificationManager.IMPORTANCE_LOW);
                ch.setShowBadge(false);
                ch.setSound(null, null);
                nm.createNotificationChannel(ch);
            }
        } catch (Throwable t) {
            Log.w("WTPlayer", "notification channel failed: " + t);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String t = intent.getStringExtra("title");
            if (t != null) title = t;
        }
        try {
            Intent open = new Intent(this, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_UPDATE_CURRENT);
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(this, CHANNEL_ID)
                    : new Notification.Builder(this);
            b.setSmallIcon(android.R.drawable.ic_media_play)
                    .setContentTitle("腕上放映室 · 后台收听")
                    .setContentText(title.length() > 0 ? title : "音频正在后台播放")
                    .setOngoing(true)
                    .setContentIntent(pi);
            startForeground(NOTIFICATION_ID, b.build());
        } catch (Throwable t) {
            Log.w("WTPlayer", "startForeground failed: " + t);
        }
        return START_NOT_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
