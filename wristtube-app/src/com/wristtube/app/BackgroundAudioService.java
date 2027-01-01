package com.wristtube.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

/**
 * Foreground audio service for the public background-listening feature.
 *
 * The MediaPlayer itself stays in MainActivity. This service keeps the process
 * alive, publishes a MediaSession (lock-screen / system media controls) and an
 * ongoing MediaStyle notification with previous / play-pause / next actions.
 * Every transport action is forwarded to the active MainActivity on the main
 * thread by MainActivity.dispatchMediaAction().
 */
public class BackgroundAudioService extends Service {
    private static final String CHANNEL_ID = "wristtube_bg_audio";
    private static final int NOTIFICATION_ID = 2001;
    private static final long ACTIONS = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE
            | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT
            | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_STOP;

    private MediaSession mediaSession;
    private String title = "";
    private String artist = "";
    private long durationMs = 0L;
    private boolean playing = false;
    private static volatile boolean instanceRunning = false;
    private static volatile boolean foregroundReady = false;

    /** True once this instance has a live startForeground() notification. */
    public static boolean isForegroundReady() {
        return foregroundReady;
    }

    /** True while an instance exists in this process (even before promotion). */
    public static boolean isInstanceRunning() {
        return instanceRunning;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instanceRunning = true;
        foregroundReady = false;
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (Build.VERSION.SDK_INT >= 26 && nm != null) {
                NotificationChannel ch = new NotificationChannel(CHANNEL_ID, I18n.t("后台播放", "Background play"),
                        NotificationManager.IMPORTANCE_LOW);
                ch.setShowBadge(false);
                ch.setSound(null, null);
                ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
                nm.createNotificationChannel(ch);
            }
        } catch (Throwable t) {
            Log.w("WTPlayer", "notification channel failed: " + t);
        }
        try {
            mediaSession = new MediaSession(this, "WristTube");
            mediaSession.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS
                    | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
            mediaSession.setCallback(new MediaSession.Callback() {
                @Override
                public void onPlay() {
                    MainActivity.dispatchMediaAction("play");
                }

                @Override
                public void onPause() {
                    MainActivity.dispatchMediaAction("pause");
                }

                @Override
                public void onSkipToNext() {
                    MainActivity.dispatchMediaAction("next");
                }

                @Override
                public void onSkipToPrevious() {
                    MainActivity.dispatchMediaAction("prev");
                }

                @Override
                public void onStop() {
                    MainActivity.dispatchMediaAction("stop");
                }
            });
            mediaSession.setActive(true);
        } catch (Throwable t) {
            mediaSession = null;
            Log.w("WTPlayer", "media session creation failed: " + t);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String action = intent.getAction();
            if (action != null) {
                if (action.startsWith("com.wristtube.app.media.")) {
                    if (action.endsWith("TOGGLE")) MainActivity.dispatchMediaAction("toggle");
                    else if (action.endsWith("PLAY")) MainActivity.dispatchMediaAction("play");
                    else if (action.endsWith("PAUSE")) MainActivity.dispatchMediaAction("pause");
                    else if (action.endsWith("NEXT")) MainActivity.dispatchMediaAction("next");
                    else if (action.endsWith("PREV")) MainActivity.dispatchMediaAction("prev");
                    else if (action.endsWith("STOP")) MainActivity.dispatchMediaAction("stop");
                    return START_NOT_STICKY;
                }
            }
            if (intent.hasExtra("title")) {
                String t = intent.getStringExtra("title");
                title = t == null ? "" : t;
            }
            if (intent.hasExtra("artist")) {
                String a = intent.getStringExtra("artist");
                artist = a == null ? "" : a;
            }
            if (intent.hasExtra("durationMs")) durationMs = intent.getLongExtra("durationMs", 0L);
            playing = intent.getBooleanExtra("playing", playing);
        }
        try {
            updateMediaSession();
        } catch (Throwable t) {
            Log.w("WTPlayer", "media session update failed: " + t);
        }
        try {
            updateNotification();
        } catch (Throwable t) {
            Log.w("WTPlayer", "background notification failed: " + t);
        }
        return START_NOT_STICKY;
    }

    private void updateMediaSession() {
        if (mediaSession == null) return;
        MediaMetadata.Builder md = new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title.length() > 0 ? title : "WristTube")
                .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, Math.max(0L, durationMs));
        mediaSession.setMetadata(md.build());
        PlaybackState.Builder st = new PlaybackState.Builder()
                .setActions(ACTIONS)
                .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED,
                        PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f);
        mediaSession.setPlaybackState(st.build());
        // Tapping the lock-screen / system media control opens the app.
        mediaSession.setSessionActivity(contentIntent());
        mediaSession.setActive(true);
    }

    private PendingIntent serviceAction(String action, int requestCode) {
        Intent i = new Intent(this, BackgroundAudioService.class);
        i.setAction(action);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getService(this, requestCode, i, flags);
    }

    private PendingIntent contentIntent() {
        Intent open = new Intent(this, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private void updateNotification() {
        PendingIntent pi = contentIntent();
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(title.length() > 0 ? title : I18n.t("后台播放", "Background play"))
                .setContentText(artist.length() > 0 ? artist : "WristTube")
                .setSubText("WristTube")
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setContentIntent(pi);
        b.addAction(new Notification.Action.Builder(
                android.R.drawable.ic_media_previous,
                I18n.t("上一首", "Previous"),
                serviceAction("com.wristtube.app.media.PREV", 1)).build());
        b.addAction(new Notification.Action.Builder(
                playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
                playing ? I18n.t("暂停", "Pause") : I18n.t("播放", "Play"),
                serviceAction("com.wristtube.app.media.TOGGLE", 2)).build());
        b.addAction(new Notification.Action.Builder(
                android.R.drawable.ic_media_next,
                I18n.t("下一首", "Next"),
                serviceAction("com.wristtube.app.media.NEXT", 3)).build());
        if (mediaSession != null) {
            b.setStyle(new Notification.MediaStyle()
                    .setMediaSession(mediaSession.getSessionToken())
                    .setShowActionsInCompactView(0, 1, 2));
        }
        startForeground(NOTIFICATION_ID, b.build());
        foregroundReady = true;
    }

    @Override
    public void onDestroy() {
        instanceRunning = false;
        foregroundReady = false;
        try {
            stopForeground(true);
        } catch (Throwable ignored) {
        }
        if (mediaSession != null) {
            try {
                mediaSession.setActive(false);
                mediaSession.release();
            } catch (Throwable ignored) {
            }
            mediaSession = null;
        }
        try {
            MainActivity.onBackgroundServiceGone();
        } catch (Throwable ignored) {
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
