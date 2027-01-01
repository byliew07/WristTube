package com.wristtube.app;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.speech.RecognizerIntent;
import android.text.InputType;
import android.util.Log;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.animation.LinearInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;

public class MainActivity extends Activity {
    private static final int REQ_VOICE = 1001;
    private static final int REQ_SPEECH_PERM = 1002;

    private FrameLayout root;
    private WatchView watch;
    private VideoView videoView;
    private BufferingOverlay bufferingView;
    private MediaPlayer audioPlayer;
    private Prefs prefs;
    private PowerManager.WakeLock wakeLock;
    private GestureDetector videoGestures;

    public PlaybackState playback;
    public List<CommentItem> comments = new ArrayList<>();
    public boolean commentsLoading = false;
    public String commentsError = null;
    public boolean commentsUnavailable = false;
    public boolean channelStatsLoading = false;
    private int channelStatsSeq = 0;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newFixedThreadPool(2);
    private final Map<String, Video> infoCache = new HashMap<>();

    private int playerReturnScreen = WatchView.SC_HOME;
    private Video detailsVideo;
    private long detailsReturnPos = 0;
    private final ArrayList<Video> trackBackStack = new ArrayList<>();
    private final ArrayList<Video> trackForwardStack = new ArrayList<>();
    private long pendingStartMs = 0;
    /** Width/height of the current video stream; used to fit and center the VideoView. */
    private float videoAspect = 16f / 9f;
    /** While waiting for the first decoded frame, keep the spinner over the black surface. */
    private long spinnerUntilMs = 0;
    private int commentsSeq = 0;
    private boolean uiActive = false;
    private boolean pendingVoiceAfterPermission = false;
    private volatile boolean activityDestroyed = false;

    private static WeakReference<MainActivity> activeRef;
    private AudioManager audioManager;
    private boolean hasAudioFocus = false;
    private boolean resumeAfterFocusGain = false;
    private boolean noisyReceiverRegistered = false;
    private boolean backgroundServiceStartPending = false;
    private boolean backgroundServiceStopPending = false;

    private final BroadcastReceiver noisyReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || !AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(intent.getAction())) return;
            handler.post(new Runnable() {
                @Override
                public void run() {
                    if (activityDestroyed) return;
                    resumeAfterFocusGain = false;
                    if (isMediaPlaying()) pauseForInterruption();
                    abandonAudioFocus();
                }
            });
        }
    };

    private final AudioManager.OnAudioFocusChangeListener audioFocusListener = new AudioManager.OnAudioFocusChangeListener() {
        @Override
        public void onAudioFocusChange(final int focusChange) {
            handler.post(new Runnable() {
                @Override
                public void run() {
                    if (activityDestroyed) return;
                    if (focusChange == AudioManager.AUDIOFOCUS_GAIN) {
                        hasAudioFocus = true;
                        if (resumeAfterFocusGain) {
                            resumeAfterFocusGain = false;
                            resumeMediaAfterInterruption();
                        }
                    } else if (focusChange == AudioManager.AUDIOFOCUS_LOSS) {
                        hasAudioFocus = false;
                        resumeAfterFocusGain = false;
                        pauseForInterruption();
                    } else if (focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                            || focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
                        if (isMediaPlaying()) {
                            resumeAfterFocusGain = true;
                            pauseForInterruption();
                        }
                    }
                }
            });
        }
    };

    /**
     * If audio starts but no video frame ever arrives, the surface is stuck
     * (seen after some system overlay / translucency transitions). Rebuild the
     * player once at the same position instead of leaving a black screen with
     * sound until the user backs out.
     */
    private final Runnable frameWatchdog = new Runnable() {
        @Override
        public void run() {
            if (activityDestroyed || playback == null || playback.video == null
                    || playback.audioOnly || playback.error || !playback.infoLoaded
                    || !playback.prepared || !playback.playing || playback.frameRendered) {
                return;
            }
            if (playback.frameRecoveries >= 1) return;
            playback.frameRecoveries++;
            long pos = currentPosition();
            Log.w("WTPlayer", "no first video frame after 4.5s; recreating surface at " + pos);
            startVideoPlayback(pos);
        }
    };

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (playback != null) {
                long dur = currentDuration();
                if (dur > 0) playback.durationMs = dur;
                long pos = currentPosition();
                if (pos >= 0) playback.positionMs = pos;
                if (uiActive && (watch.getScreen() == WatchView.SC_PLAYER || watch.getScreen() == WatchView.SC_AUDIO)) {
                    watch.invalidate();
                }
            }
            syncBufferingOverlay();
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Log.i("WTLifecycle", "onCreate");
        prefs = new Prefs(this);
        activeRef = new WeakReference<>(this);
        audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
        registerNoisyReceiver();
        I18n.init(this);
        Backend.setQualityPreference(prefs.quality());
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        applyImmersive();

        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        watch = new WatchView(this);
        videoView = new VideoView(this);
        videoView.setVisibility(View.GONE);
        // Video is the bottom layer; the (transparent in player mode) WatchView
        // draws the fullscreen controls above it, and the spinner sits on top.
        root.addView(videoView, new FrameLayout.LayoutParams(0, 0));
        root.addView(watch, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        bufferingView = new BufferingOverlay(this);
        bufferingView.setVisibility(View.GONE);
        root.addView(bufferingView, new FrameLayout.LayoutParams(0, 0));
        setupVideoView();
        setContentView(root);
        disableSystemSwipeDismiss();
        root.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom, int oldLeft, int oldTop, int oldRight, int oldBottom) {
                updateVideoBounds();
            }
        });
        handler.post(tick);
    }

    /**
     * The watch framework replaces the activity's android.R.id.content parent
     * with com.android.internal.widget.SwipeDismissLayout. Its horizontal
     * swipe finishes/dismisses the activity and can also take over the touch
     * stream before our details pager sees it. Other watch apps disable this
     * via their base activity (setSwipeBackEnabled(false)); as a plain Activity
     * we call the same framework method reflectively.
     */
    private void disableSystemSwipeDismiss() {
        try {
            View content = findViewById(android.R.id.content);
            if (content == null) return;
            Log.i("WTLifecycle", "content view: " + content.getClass().getName());
            Class<?> cls = content.getClass();
            while (cls != null) {
                try {
                    Method m = cls.getDeclaredMethod("setDismissable", boolean.class);
                    m.setAccessible(true);
                    m.invoke(content, false);
                    Log.i("WTLifecycle", "system SwipeDismissLayout disabled");
                    return;
                } catch (NoSuchMethodException e) {
                    cls = cls.getSuperclass();
                }
            }
            Log.w("WTLifecycle", "setDismissable(boolean) not found on content view");
        } catch (Throwable t) {
            Log.w("WTLifecycle", "could not disable SwipeDismissLayout: " + t);
        }
    }

    private void applyImmersive() {
        View decor = getWindow().getDecorView();
        int flags = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        decor.setSystemUiVisibility(flags);
    }

    private void updateVideoBounds() {
        if (root == null || videoView == null) return;
        int w = root.getWidth(), h = root.getHeight();
        if (w <= 0 || h <= 0) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) videoView.getLayoutParams();
        int areaW = w;
        int areaH = (int) (h * 180f / 360f);
        int areaTop = (int) (h * 82f / 360f);
        int vidW, vidH;
        float aspect = videoAspect > 0f ? videoAspect : 16f / 9f;
        boolean fullscreen = watch != null && watch.getScreen() == WatchView.SC_PLAYER;
        if (fullscreen) {
            // Player: use the whole screen as the stage, but fit the video by its
            // real aspect ratio (letterboxed where needed) so nothing is cropped.
            areaW = w;
            areaH = h;
            areaTop = 0;
            if (aspect >= (float) areaW / areaH) {
                vidW = areaW;
                vidH = Math.round(areaW / aspect);
            } else {
                vidH = areaH;
                vidW = Math.round(areaH * aspect);
            }
        } else {
            // Other screens (audio/loading): fit and center inside the old area.
            if (aspect >= (float) areaW / areaH) {
                vidW = areaW;
                vidH = Math.round(areaW / aspect);
            } else {
                vidH = areaH;
                vidW = Math.round(areaH * aspect);
            }
        }
        int left = (areaW - vidW) / 2;
        int top = areaTop + (areaH - vidH) / 2;
        if (lp.width != vidW || lp.height != vidH || lp.topMargin != top || lp.leftMargin != left) {
            lp.width = vidW;
            lp.height = vidH;
            lp.leftMargin = left;
            lp.topMargin = top;
            videoView.setLayoutParams(lp);
        }
        if (bufferingView != null) {
            FrameLayout.LayoutParams bp = (FrameLayout.LayoutParams) bufferingView.getLayoutParams();
            if (bp.width != areaW || bp.height != areaH || bp.topMargin != areaTop) {
                bp.width = areaW;
                bp.height = areaH;
                bp.leftMargin = 0;
                bp.topMargin = areaTop;
                bufferingView.setLayoutParams(bp);
            }
        }
    }

    private void setupVideoView() {
        videoView.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override
            public void onPrepared(MediaPlayer mp) {
                if (playback == null || playback.audioOnly || playback.video == null) return;
                playback.prepared = true;
                playback.buffering = false;
                playback.error = false;
                playback.playing = true;
                int vw = mp.getVideoWidth();
                int vh = mp.getVideoHeight();
                if (vw > 0 && vh > 0) {
                    videoAspect = (float) vw / (float) vh;
                    Log.d("WTPlayer", "video size " + vw + "x" + vh + " aspect=" + videoAspect);
                    updateVideoBounds();
                }
                // The first decoded frame can arrive noticeably later than onPrepared;
                // cover that gap with the spinner until MEDIA_INFO_VIDEO_RENDERING_START
                // (or the 3 second fallback) so the user does not stare at a black panel.
                spinnerUntilMs = SystemClock.uptimeMillis() + 3000L;
                syncBufferingOverlay();
                int d = mp.getDuration();
                if (d > 0) playback.durationMs = d;
                mp.setOnInfoListener(new MediaPlayer.OnInfoListener() {
                    @Override
                    public boolean onInfo(MediaPlayer m, int what, int extra) {
                        if (playback == null) return false;
                        if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START) playback.buffering = true;
                        else if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END) playback.buffering = false;
                        else if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                            spinnerUntilMs = 0;
                            playback.frameRendered = true;
                            handler.removeCallbacks(frameWatchdog);
                            Log.d("WTPlayer", "first video frame rendered");
                        }
                        syncBufferingOverlay();
                        watch.invalidate();
                        return false;
                    }
                });
                try {
                    requestAudioFocusIfNeeded();
                    if (pendingStartMs > 0) videoView.seekTo((int) pendingStartMs);
                    videoView.start();
                } catch (Throwable t) {
                    playback.error = true;
                    playback.errorMsg = I18n.t("播放启动失败", "Couldn't start playback");
                    playback.playing = false;
                    setVideoSurfaceVisible(false);
                }
                if (!playback.error) {
                    // No first frame despite onPrepared + audible audio? Rebuild
                    // the surface once before the user is stuck on black.
                    handler.removeCallbacks(frameWatchdog);
                    handler.postDelayed(frameWatchdog, 4500L);
                }
                watch.invalidate();
            }
        });
        videoView.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            @Override
            public void onCompletion(MediaPlayer mp) {
                if (playback == null) return;
                playback.playing = false;
                playback.prepared = false;
                playback.buffering = false;
                playback.completed = true;
                playback.positionMs = playback.durationMs;
                spinnerUntilMs = 0;
                handler.removeCallbacks(frameWatchdog);
                setWakeLock(false);
                abandonAudioFocus();
                syncBufferingOverlay();
                watch.invalidate();
                maybeAutoPlay(playback.video);
            }
        });
        videoView.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override
            public boolean onError(MediaPlayer mp, int what, int extra) {
                if (playback == null) return true;
                handler.removeCallbacks(frameWatchdog);
                Log.w("WTPlayer", "video onError what=" + what + " extra=" + extra + " proxyAttempts=" + playback.proxyAttempts);
                if (playback.video != null && playback.infoLoaded && playback.proxyAttempts < 3) {
                    playback.proxyAttempts++;
                    playback.proxyTried = true;
                    long pos = playback.positionMs;
                    try {
                        if (playback.prepared && videoView != null) pos = videoView.getCurrentPosition();
                    } catch (Throwable ignored) {
                    }
                    playback.playing = false;
                    playback.prepared = false;
                    playback.buffering = true;
                    playback.error = false;
                    playback.errorMsg = "";
                    setVideoSurfaceVisible(false);
                    abandonAudioFocus();
                    syncBufferingOverlay();
                    watch.invalidate();
                    retryWithLocalProxy(playback.video, false, pos);
                    return true;
                }
                playback.error = true;
                playback.errorMsg = I18n.t("视频播放失败（", "Video playback failed (") + what + "/" + extra + I18n.t("）", ")");
                playback.playing = false;
                playback.prepared = false;
                playback.buffering = false;
                spinnerUntilMs = 0;
                setVideoSurfaceVisible(false);
                abandonAudioFocus();
                syncBufferingOverlay();
                watch.invalidate();
                return true;
            }
        });
        videoGestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onSingleTapConfirmed(MotionEvent e) {
                togglePlayPause();
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                float frac = e.getX() / Math.max(1, videoView.getWidth());
                if (frac < 0.35f) seekBy(-10000);
                else if (frac > 0.65f) seekBy(10000);
                else togglePlayPause();
                return true;
            }
        });
        videoView.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                return videoGestures.onTouchEvent(event);
            }
        });
    }

    /** Fresh VideoView per playback: avoids a stale/stuck Surface after an error,
     *  a proxy fallback or switching between different streams. */
    private void recreateVideoView() {
        if (root == null) return;
        if (videoView != null) {
            try {
                videoView.stopPlayback();
            } catch (Throwable ignored) {
            }
            try {
                root.removeView(videoView);
            } catch (Throwable ignored) {
            }
            videoView = null;
        }
        VideoView nv = new VideoView(this);
        nv.setVisibility(View.GONE);
        // Keep video at the bottom: WatchView must stay above it so its player
        // controls can be drawn as an overlay.
        root.addView(nv, 0, new FrameLayout.LayoutParams(0, 0));
        videoView = nv;
        setupVideoView();
        updateVideoBounds();
    }

    private void syncBufferingOverlay() {
        if (bufferingView == null) return;
        boolean show = false;
        if (playback != null && playback.video != null && !playback.audioOnly
                && playback.infoLoaded && !playback.error
                && watch != null && watch.getScreen() == WatchView.SC_PLAYER) {
            boolean waitingFirstFrame = playback.playing && SystemClock.uptimeMillis() < spinnerUntilMs;
            show = playback.buffering || waitingFirstFrame;
        }
        if (show) {
            if (bufferingView.getVisibility() != View.VISIBLE) {
                bufferingView.setVisibility(View.VISIBLE);
                bufferingView.startSpin();
            }
            bufferingView.bringToFront();
        } else {
            if (bufferingView.getVisibility() == View.VISIBLE) {
                bufferingView.stopSpin();
                bufferingView.setVisibility(View.GONE);
            }
        }
    }

    private void setVideoSurfaceVisible(boolean visible) {
        if (videoView == null) return;
        videoView.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private void keepScreenOn(boolean on) {
        if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void setWakeLock(boolean on) {
        try {
            if (on) {
                if (wakeLock == null) {
                    PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
                    wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "wristtube:audio");
                    wakeLock.setReferenceCounted(false);
                }
                if (!wakeLock.isHeld()) wakeLock.acquire();
            } else if (wakeLock != null && wakeLock.isHeld()) {
                wakeLock.release();
            }
        } catch (Throwable ignored) {
        }
    }

    private boolean wifiOnlyBlocked() {
        if (prefs == null || !prefs.wifiOnly()) return false;
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
            return ni == null || !ni.isConnected() || ni.getType() != ConnectivityManager.TYPE_WIFI;
        } catch (Throwable t) {
            return false;
        }
    }

    private void registerNoisyReceiver() {
        try {
            IntentFilter filter = new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(noisyReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(noisyReceiver, filter);
            }
            noisyReceiverRegistered = true;
        } catch (Throwable t) {
            noisyReceiverRegistered = false;
            Log.w("WTPlayer", "becoming-noisy receiver failed: " + t);
        }
    }

    private void unregisterNoisyReceiver() {
        if (!noisyReceiverRegistered) return;
        try {
            unregisterReceiver(noisyReceiver);
        } catch (Throwable ignored) {
        }
        noisyReceiverRegistered = false;
    }

    private void requestAudioFocusIfNeeded() {
        if (hasAudioFocus) return;
        if (audioManager == null) audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
        if (audioManager == null) return;
        try {
            int result = audioManager.requestAudioFocus(audioFocusListener, AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN);
            hasAudioFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        } catch (Throwable t) {
            hasAudioFocus = false;
        }
    }

    private void abandonAudioFocus() {
        if (audioManager == null) audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
        if (audioManager != null && hasAudioFocus) {
            try {
                audioManager.abandonAudioFocus(audioFocusListener);
            } catch (Throwable ignored) {
            }
        }
        hasAudioFocus = false;
        resumeAfterFocusGain = false;
    }

    private boolean isMediaPlaying() {
        if (playback == null || !playback.infoLoaded) return false;
        try {
            if (playback.audioOnly) return audioPlayer != null && audioPlayer.isPlaying();
            return videoView != null && !playback.audioOnly && videoView.isPlaying();
        } catch (Throwable t) {
            return false;
        }
    }

    /** Pause current audio/video without changing queues or releases. */
    private void pauseForInterruption() {
        if (playback == null) return;
        if (playback.audioOnly) {
            boolean wasPlaying = false;
            try {
                wasPlaying = audioPlayer != null && audioPlayer.isPlaying();
                if (wasPlaying) audioPlayer.pause();
            } catch (Throwable ignored) {
            }
            if (wasPlaying) {
                playback.playing = false;
                setWakeLock(false);
                if (prefs.backgroundPlay()) refreshBackgroundListenService();
            }
        } else {
            boolean wasPlaying = false;
            try {
                wasPlaying = videoView != null && videoView.isPlaying();
                if (wasPlaying) videoView.pause();
            } catch (Throwable ignored) {
            }
            if (wasPlaying) {
                playback.playing = false;
                setWakeLock(false);
            }
        }
        if (watch != null) watch.invalidate();
    }

    private void resumeMediaAfterInterruption() {
        if (playback == null || playback.error || !playback.prepared || playback.completed) return;
        try {
            if (playback.audioOnly) {
                if (audioPlayer != null && !audioPlayer.isPlaying()) {
                    audioPlayer.start();
                    playback.playing = true;
                    setWakeLock(true);
                    if (prefs.backgroundPlay()) refreshBackgroundListenService();
                }
            } else if (videoView != null && !videoView.isPlaying()) {
                videoView.start();
                playback.playing = true;
            }
        } catch (Throwable ignored) {
        }
        if (watch != null) watch.invalidate();
    }

    public static void dispatchMediaAction(final String action) {
        final MainActivity a = activeRef == null ? null : activeRef.get();
        if (a == null) return;
        a.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (!a.activityDestroyed) a.handleMediaAction(action);
            }
        });
    }

    private void handleMediaAction(String action) {
        if (playback == null || !playback.audioOnly || action == null) return;
        if ("next".equals(action)) {
            playNextTrack();
        } else if ("prev".equals(action)) {
            playPreviousTrack();
        } else if ("pause".equals(action)) {
            if (isMediaPlaying()) togglePlayPause();
        } else if ("play".equals(action)) {
            if (!isMediaPlaying() && playback.infoLoaded && !playback.error && playback.prepared) {
                togglePlayPause();
            }
        } else if ("toggle".equals(action)) {
            togglePlayPause();
        } else if ("stop".equals(action)) {
            if (isMediaPlaying()) togglePlayPause();
            stopBackgroundListenService();
        }
    }

    /** Advance to the next video after a short pause when autoplay is enabled. */
    private void maybeAutoPlay(final Video current) {
        if (prefs == null || !prefs.autoPlay() || watch == null || current == null) return;
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (activityDestroyed) return;
                if (playback == null || playback.video == null || !playback.video.id.equals(current.id)) return;
                if (!playback.completed || playback.error) return;
                Video next = watch.nextAfter(current);
                if (next == null) return;
                toast(I18n.t("自动连播：", "Autoplay: ") + next.title);
                boolean keepAudio = playback != null && playback.audioOnly;
                switchToTrack(next, keepAudio, false);
            }
        }, 1500);
    }

    @Override
    public void onBackPressed() {
        if (watch != null && watch.handleBack()) return;
        super.onBackPressed();
    }

    @Override
    protected void onResume() {
        super.onResume();
        uiActive = true;
        Log.i("WTLifecycle", "onResume");
        // Keep the 500 ms progress ticker out of the background; it is only
        // needed while the UI is visible (background audio plays on its own).
        handler.removeCallbacks(tick);
        handler.post(tick);
        applyImmersive();
        if (watch != null) watch.invalidate();
    }

    @Override
    protected void onPause() {
        super.onPause();
        uiActive = false;
        Log.i("WTLifecycle", "onPause");
        handler.removeCallbacks(tick);
        handler.removeCallbacks(frameWatchdog);
        if (playback != null && !playback.audioOnly && playback.playing) {
            try {
                videoView.pause();
            } catch (Throwable ignored) {
            }
            playback.playing = false;
            playback.buffering = false;
            spinnerUntilMs = 0;
            abandonAudioFocus();
            syncBufferingOverlay();
            if (watch != null) watch.invalidate();
        }
        // Audio mode can keep playing in the background only when the user
        // enabled background play; otherwise pause it when leaving the app.
        if (playback != null && playback.audioOnly && playback.playing && !prefs.backgroundPlay()) {
            try {
                if (audioPlayer != null && playback.prepared) audioPlayer.pause();
            } catch (Throwable ignored) {
            }
            playback.playing = false;
            playback.buffering = false;
            setWakeLock(false);
            abandonAudioFocus();
            stopBackgroundListenService();
            if (watch != null) watch.invalidate();
        }
        saveCurrentPosition();
    }

    @Override
    protected void onStop() {
        super.onStop();
        Log.i("WTLifecycle", "onStop");
        saveCurrentPosition();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) applyImmersive();
    }

    @Override
    protected void onDestroy() {
        activityDestroyed = true;
        Log.i("WTLifecycle", "onDestroy");
        saveCurrentPosition();
        handler.removeCallbacks(tick);
        handler.removeCallbacksAndMessages(null);
        unregisterNoisyReceiver();
        abandonAudioFocus();
        if (activeRef != null && activeRef.get() == this) activeRef = null;
        releasePlayers();
        io.shutdownNow();
        if (watch != null) watch.shutdown();
        super.onDestroy();
    }

    private void saveCurrentPosition() {
        if (playback != null && playback.video != null && playback.infoLoaded) {
            long pos = currentPosition();
            if (pos > 3000) prefs.savePosition(playback.video.id, pos);
        }
    }

    // ------------------------------------------------------------------ playback state helpers
    private long currentPosition() {
        if (playback == null) return 0;
        try {
            if (playback.audioOnly) {
                if (audioPlayer != null && playback.prepared) return audioPlayer.getCurrentPosition();
            } else {
                if (videoView != null && playback.prepared) return videoView.getCurrentPosition();
            }
        } catch (Throwable ignored) {
        }
        return playback.positionMs;
    }

    private long currentDuration() {
        if (playback == null) return 0;
        try {
            if (playback.audioOnly) {
                if (audioPlayer != null && playback.prepared) {
                    int d = audioPlayer.getDuration();
                    if (d > 0) return d;
                }
            } else {
                if (videoView != null && playback.prepared) {
                    int d = videoView.getDuration();
                    if (d > 0) return d;
                }
            }
        } catch (Throwable ignored) {
        }
        return playback.durationMs;
    }

    private void releaseAudioPlayer() {
        abandonAudioFocus();
        stopBackgroundListenService();
        setWakeLock(false);
        if (audioPlayer != null) {
            try {
                audioPlayer.stop();
            } catch (Throwable ignored) {
            }
            try {
                audioPlayer.release();
            } catch (Throwable ignored) {
            }
            audioPlayer = null;
        }
    }

    public void toggleBackgroundListen() {
        if (prefs == null) return;
        boolean on = !prefs.backgroundPlay();
        prefs.setBackgroundPlay(on);
        if (on) {
            if (playback != null && playback.audioOnly && playback.playing) {
                startBackgroundListenService();
            }
            toast(I18n.t("后台收听已开启：离开应用或息屏后继续播放", "Background play on: keeps playing when you leave or turn off the screen"));
        } else {
            stopBackgroundListenService();
            toast(I18n.t("后台收听已关闭", "Background play off"));
        }
        if (watch != null) watch.invalidate();
    }

    public void toggleLanguage() {
        I18n.setEnglish(this, !I18n.isEnglish());
        if (watch != null) watch.onLanguageChanged();
        refreshBackgroundListenService();
        if (watch != null) watch.invalidate();
    }

    public void toggleFont() {
        if (prefs == null) return;
        prefs.setSystemFont(!prefs.systemFont());
        if (watch != null) watch.onFontChanged();
    }

    private void startBackgroundListenService() {
        refreshBackgroundListenService();
    }

    /**
     * Polls until an in-flight startForegroundService() request has turned into
     * a real foreground notification, then stops the service. Stopping it
     * earlier makes Android throw RemoteServiceException because the service
     * never reached startForeground().
     */
    private final Runnable backgroundServiceStopRunnable = new Runnable() {
        @Override
        public void run() {
            if (BackgroundAudioService.isForegroundReady()) {
                backgroundServiceStartPending = false;
                backgroundServiceStopPending = false;
                stopBackgroundServiceNow();
            } else if (backgroundServiceStartPending) {
                backgroundServiceStopPending = true;
                handler.postDelayed(this, 120);
            } else {
                backgroundServiceStopPending = false;
                stopBackgroundServiceNow();
            }
        }
    };

    /** Called from BackgroundAudioService.onDestroy() on the main thread. */
    public static void onBackgroundServiceGone() {
        final MainActivity a = activeRef == null ? null : activeRef.get();
        if (a == null) return;
        a.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                a.handler.removeCallbacks(a.backgroundServiceStopRunnable);
                a.backgroundServiceStartPending = false;
                a.backgroundServiceStopPending = false;
            }
        });
    }

    /**
     * Send the current audio session state to BackgroundAudioService. This both
     * starts it (when needed) and refreshes the MediaSession / notification
     * metadata and play-pause action without dropping the foreground service.
     */
    private void refreshBackgroundListenService() {
        if (prefs == null || !prefs.backgroundPlay() || playback == null
                || playback.video == null || !playback.audioOnly) return;
        try {
            handler.removeCallbacks(backgroundServiceStopRunnable);
            backgroundServiceStopPending = false;
            Intent i = new Intent(this, BackgroundAudioService.class);
            i.putExtra("title", playback.video.title);
            i.putExtra("artist", playback.video.author);
            i.putExtra("playing", playback.playing);
            i.putExtra("durationMs", playback.durationMs);
            if (BackgroundAudioService.isForegroundReady()) {
                // Already promoted. startService() refreshes metadata and the
                // play/pause action without creating a new startForeground
                // obligation.
                backgroundServiceStartPending = false;
                startService(i);
            } else if (backgroundServiceStartPending) {
                // A startForegroundService() request is still in flight; let
                // the service promote itself once instead of queueing another
                // startForegroundService() request.
                startService(i);
            } else {
                backgroundServiceStartPending = true;
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(i);
                else startService(i);
            }
        } catch (Throwable t) {
            backgroundServiceStartPending = false;
            Log.w("WTPlayer", "background listen service start failed: " + t);
        }
    }

    private void stopBackgroundListenService() {
        handler.removeCallbacks(backgroundServiceStopRunnable);
        if (BackgroundAudioService.isForegroundReady()) {
            backgroundServiceStartPending = false;
            backgroundServiceStopPending = false;
            stopBackgroundServiceNow();
            return;
        }
        if (backgroundServiceStartPending) {
            // Never stop a service between startForegroundService() and its
            // startForeground() call. Defer the stop until it is promoted.
            backgroundServiceStopPending = true;
            handler.postDelayed(backgroundServiceStopRunnable, 100);
            return;
        }
        backgroundServiceStopPending = false;
        stopBackgroundServiceNow();
    }

    private void stopBackgroundServiceNow() {
        try {
            stopService(new Intent(this, BackgroundAudioService.class));
        } catch (Throwable ignored) {
        }
    }

    private void releaseVideo() {
        abandonAudioFocus();
        handler.removeCallbacks(frameWatchdog);
        spinnerUntilMs = 0;
        try {
            videoView.stopPlayback();
        } catch (Throwable ignored) {
        }
        setVideoSurfaceVisible(false);
    }

    private void releasePlayers() {
        releaseAudioPlayer();
        releaseVideo();
        if (playback != null) {
            playback.prepared = false;
            playback.playing = false;
            playback.buffering = false;
        }
        syncBufferingOverlay();
    }

    private long resumePositionFor(Video v) {
        if (v == null) return 0;
        long pos = prefs.positionMs(v.id);
        long dur = v.lengthSeconds > 0 ? v.lengthSeconds * 1000L : 0L;
        if (pos > 8000 && (dur <= 0 || pos < dur - 15000)) return pos;
        return 0;
    }

    private Video cloneVideo(Video v) {
        Video c = new Video();
        c.id = v.id;
        c.title = v.title;
        c.author = v.author;
        c.channelId = v.channelId;
        c.thumbnailUrl = v.thumbnailUrl;
        c.durationText = v.durationText;
        c.publishedText = v.publishedText;
        c.description = v.description;
        c.videoUrl = v.videoUrl;
        c.audioUrl = v.audioUrl;
        c.fallbackImage = v.fallbackImage;
        c.lengthSeconds = v.lengthSeconds;
        c.viewCount = v.viewCount;
        c.likeCount = v.likeCount;
        return c;
    }

    private void copyInto(Video src, Video dst) {
        dst.title = src.title;
        dst.author = src.author;
        dst.channelId = src.channelId;
        if (src.thumbnailUrl != null && src.thumbnailUrl.length() > 0) dst.thumbnailUrl = src.thumbnailUrl;
        dst.durationText = src.durationText;
        dst.publishedText = src.publishedText;
        dst.description = src.description;
        dst.videoUrl = src.videoUrl;
        dst.audioUrl = src.audioUrl;
        if (src.fallbackImage != null && src.fallbackImage.length() > 0) dst.fallbackImage = src.fallbackImage;
        dst.lengthSeconds = src.lengthSeconds;
        dst.viewCount = src.viewCount;
        dst.likeCount = src.likeCount;
    }

    // ------------------------------------------------------------------ starting / switching playback
    public void playVideo(Video v) {
        if (v == null) return;
        int returnScreen = watch.getScreen();
        if (returnScreen == WatchView.SC_PLAYER || returnScreen == WatchView.SC_AUDIO || returnScreen == WatchView.SC_DETAILS) {
            returnScreen = playerReturnScreen;
        }
        playerReturnScreen = returnScreen;
        switchToTrack(v, false, false);
    }

    public void playNextFromDetails(Video v) {
        if (v == null) return;
        switchToTrack(v, false, false);
    }

    private boolean containsTrack(List<Video> list, String id) {
        if (list == null || id == null) return false;
        for (Video v : list) if (v != null && id.equals(v.id)) return true;
        return false;
    }

    /** Switch tracks, keeping back/forward navigation stacks in sync. */
    private void switchToTrack(Video v, boolean audioMode, boolean viaForward) {
        if (v == null) return;
        Video cur = playback != null ? playback.video : null;
        boolean different = cur == null || cur.id == null || !cur.id.equals(v.id);
        if (different) {
            if (cur != null && cur.id != null) {
                if (!viaForward) trackForwardStack.clear();
                if (!containsTrack(trackBackStack, cur.id)) trackBackStack.add(cur);
                while (trackBackStack.size() > 40) trackBackStack.remove(0);
            } else {
                trackBackStack.clear();
                trackForwardStack.clear();
            }
        }
        playVideoInternal(v, playerReturnScreen, resumePositionFor(v), audioMode);
    }

    /** Next track from the audio page (keeps audio listening mode). */
    public void playNextTrack() {
        if (playback == null || playback.video == null) return;
        Video cur = playback.video;
        Video next = null;
        boolean viaForward = false;
        while (!trackForwardStack.isEmpty()) {
            Video cand = trackForwardStack.remove(trackForwardStack.size() - 1);
            if (cand != null && cand.id != null && !cand.id.equals(cur.id)) {
                next = cand;
                viaForward = true;
                break;
            }
        }
        if (next == null) next = watch.nextAfter(cur);
        if (next == null) {
            toast(I18n.t("已经是最后一首", "This is the last track"));
            return;
        }
        switchToTrack(next, true, viaForward);
    }

    /** Previous track from the audio page (keeps audio listening mode). */
    public void playPreviousTrack() {
        if (playback == null || playback.video == null) return;
        Video cur = playback.video;
        Video prev = null;
        while (!trackBackStack.isEmpty()) {
            Video cand = trackBackStack.remove(trackBackStack.size() - 1);
            if (cand != null && cand.id != null && !cand.id.equals(cur.id)) {
                prev = cand;
                break;
            }
        }
        if (prev == null) prev = watch.previousBefore(cur);
        if (prev == null) {
            toast(I18n.t("已经是第一首", "This is the first track"));
            return;
        }
        trackForwardStack.add(cur);
        while (trackForwardStack.size() > 40) trackForwardStack.remove(0);
        playVideoInternal(prev, playerReturnScreen, resumePositionFor(prev), true);
    }

    private void playVideoInternal(final Video v, int returnScreen, long startMs) {
        playVideoInternal(v, returnScreen, startMs, false);
    }

    private void playVideoInternal(final Video v, int returnScreen, long startMs, boolean audioMode) {
        if (wifiOnlyBlocked()) {
            toast(I18n.t("已开启「仅 Wi-Fi 播放」，当前不是 Wi-Fi 网络", "Wi-Fi only is on — connect to Wi-Fi to play"));
            return;
        }
        if (playback != null && playback.video != null && playback.infoLoaded) {
            long cur = currentPosition();
            if (cur > 3000) prefs.savePosition(playback.video.id, cur);
        }
        playerReturnScreen = returnScreen;
        releasePlayers();
        keepScreenOn(!audioMode);
        PlaybackState p = new PlaybackState();
        p.video = v;
        p.infoLoading = true;
        p.infoLoaded = false;
        p.audioOnly = audioMode;
        p.positionMs = startMs;
        p.durationMs = v.lengthSeconds > 0 ? v.lengthSeconds * 1000L : 0L;
        playback = p;
        pendingStartMs = startMs;
        watch.setScreen(audioMode ? WatchView.SC_AUDIO : WatchView.SC_PLAYER);
        setVideoSurfaceVisible(false);
        watch.invalidate();
        prefs.addHistory(v);
        Video cached = infoCache.get(v.id);
        if (cached != null && cached.videoUrl != null && cached.videoUrl.length() > 0) {
            copyInto(cached, v);
        }
        if (v.videoUrl != null && v.videoUrl.length() > 0) onInfoReady(v);
        else fetchInfo(v);
    }

    private void fetchInfo(final Video v) {
        io.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final Video copy = cloneVideo(v);
                    Backend.fetchDetails(copy);
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (activityDestroyed) return;
                            if (playback == null || playback.video == null || !playback.video.id.equals(v.id)) return;
                            copyInto(copy, playback.video);
                            infoCache.put(v.id, playback.video);
                            onInfoReady(playback.video);
                        }
                    });
                } catch (final Exception e) {
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (activityDestroyed) return;
                            if (playback == null || playback.video == null || !playback.video.id.equals(v.id)) return;
                            playback.infoLoading = false;
                            playback.infoLoaded = false;
                            playback.error = true;
                            playback.errorMsg = e.getMessage() == null ? I18n.t("视频加载失败", "Couldn't load video") : e.getMessage();
                            playback.playing = false;
                            playback.buffering = false;
                            setVideoSurfaceVisible(false);
                            keepScreenOn(false);
                            watch.invalidate();
                        }
                    });
                }
            }
        });
    }

    private void onInfoReady(Video v) {
        if (playback == null || playback.video == null || !playback.video.id.equals(v.id)) return;
        playback.infoLoading = false;
        playback.infoLoaded = true;
        playback.error = false;
        playback.errorMsg = "";
        if (v.lengthSeconds > 0) playback.durationMs = v.lengthSeconds * 1000L;
        if (playback.audioOnly) {
            watch.setScreen(WatchView.SC_AUDIO);
            keepScreenOn(false);
            startAudioPlayback(playback.positionMs);
        } else {
            watch.setScreen(WatchView.SC_PLAYER);
            keepScreenOn(true);
            startVideoPlayback(playback.positionMs);
        }
        watch.invalidate();
    }

    private void startVideoPlayback(long pos) {
        if (playback == null || playback.video == null) return;
        releaseAudioPlayer();
        Video v = playback.video;
        if (v.videoUrl == null || v.videoUrl.length() == 0) {
            playback.error = true;
            playback.errorMsg = I18n.t("没有可播放的视频流", "No playable video stream");
            playback.infoLoading = false;
            playback.playing = false;
            playback.buffering = false;
            setVideoSurfaceVisible(false);
            watch.invalidate();
            return;
        }
        videoAspect = 16f / 9f;
        recreateVideoView();
        playback.audioOnly = false;
        playback.error = false;
        playback.errorMsg = "";
        playback.completed = false;
        playback.infoLoading = false;
        playback.prepared = false;
        playback.playing = false;
        playback.buffering = true;
        playback.frameRendered = false;
        handler.removeCallbacks(frameWatchdog);
        spinnerUntilMs = 0;
        playback.positionMs = pos;
        if (v.lengthSeconds > 0) playback.durationMs = v.lengthSeconds * 1000L;
        pendingStartMs = pos;
        setVideoSurfaceVisible(true);
        try {
            videoView.setVideoPath(v.videoUrl);
        } catch (Throwable t) {
            playback.error = true;
            playback.errorMsg = I18n.t("播放地址无效", "Invalid playback URL");
            playback.buffering = false;
            setVideoSurfaceVisible(false);
        }
        syncBufferingOverlay();
        watch.invalidate();
    }

    private void startAudioPlayback(long pos) {
        releaseVideo();
        releaseAudioPlayer();
        if (playback == null || playback.video == null) return;
        Video v = playback.video;
        // v0.1: adaptive audio-only URLs are byte-capped by googlevideo (~0.5-2 MB/URL).
        // Play the progressive MP4 (audio included, no surface) for reliable audio mode.
        // A future version can use an audio-only URL with rotation/refresh.
        final String url = (v.videoUrl != null && v.videoUrl.length() > 0) ? v.videoUrl : v.audioUrl;
        if (url == null || url.length() == 0) {
            playback.error = true;
            playback.errorMsg = I18n.t("没有可用的音频流", "No audio stream available");
            playback.playing = false;
            playback.buffering = false;
            watch.invalidate();
            return;
        }
        playback.audioOnly = true;
        playback.error = false;
        playback.errorMsg = "";
        playback.completed = false;
        playback.infoLoading = false;
        playback.prepared = false;
        playback.playing = false;
        playback.buffering = true;
        playback.positionMs = pos;
        if (v.lengthSeconds > 0) playback.durationMs = v.lengthSeconds * 1000L;
        pendingStartMs = pos;
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
            mp.setDataSource(url);
            final MediaPlayer player = mp;
            mp.setOnInfoListener(new MediaPlayer.OnInfoListener() {
                @Override
                public boolean onInfo(MediaPlayer m, int what, int extra) {
                    if (playback == null) return false;
                    if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START) playback.buffering = true;
                    else if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END) playback.buffering = false;
                    watch.invalidate();
                    return false;
                }
            });
            mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer m) {
                    if (playback == null || audioPlayer != player) return;
                    playback.prepared = true;
                    playback.buffering = false;
                    playback.error = false;
                    playback.playing = true;
                    int d = m.getDuration();
                    if (d > 0) playback.durationMs = d;
                    try {
                        requestAudioFocusIfNeeded();
                        if (pendingStartMs > 0) m.seekTo((int) pendingStartMs);
                        m.start();
                    } catch (Throwable t) {
                        playback.error = true;
                        playback.errorMsg = I18n.t("音频播放启动失败", "Couldn't start audio playback");
                        playback.playing = false;
                    }
                    setWakeLock(true);
                    if (prefs.backgroundPlay()) startBackgroundListenService();
                    watch.invalidate();
                }
            });
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer m) {
                    if (playback == null) return;
                    playback.playing = false;
                    playback.prepared = false;
                    playback.buffering = false;
                    playback.completed = true;
                    playback.positionMs = playback.durationMs;
                    setWakeLock(false);
                    abandonAudioFocus();
                    stopBackgroundListenService();
                    watch.invalidate();
                    maybeAutoPlay(playback.video);
                }
            });
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer m, int what, int extra) {
                    if (playback == null) return true;
                    Log.w("WTPlayer", "audio onError what=" + what + " extra=" + extra + " proxyAttempts=" + playback.proxyAttempts);
                    if (playback.video != null && playback.infoLoaded && playback.proxyAttempts < 3) {
                        playback.proxyAttempts++;
                        playback.proxyTried = true;
                        long pos = playback.positionMs;
                        try {
                            if (playback.prepared && audioPlayer != null) pos = audioPlayer.getCurrentPosition();
                        } catch (Throwable ignored) {
                        }
                        playback.playing = false;
                        playback.prepared = false;
                        playback.buffering = true;
                        playback.error = false;
                        playback.errorMsg = "";
                        setWakeLock(false);
                        abandonAudioFocus();
                        watch.invalidate();
                        retryWithLocalProxy(playback.video, true, pos);
                        return true;
                    }
                    playback.error = true;
                    playback.errorMsg = I18n.t("音频播放失败（", "Audio playback failed (") + what + "/" + extra + I18n.t("）", ")");
                    playback.playing = false;
                    playback.prepared = false;
                    playback.buffering = false;
                    setWakeLock(false);
                    abandonAudioFocus();
                    stopBackgroundListenService();
                    watch.invalidate();
                    return true;
                }
            });
            audioPlayer = mp;
            mp.prepareAsync();
        } catch (Throwable t) {
            playback.error = true;
            playback.errorMsg = I18n.t("音频加载失败", "Couldn't load audio");
            playback.playing = false;
            playback.buffering = false;
            playback.prepared = false;
            setWakeLock(false);
            abandonAudioFocus();
            stopBackgroundListenService();
        }
        watch.invalidate();
    }

    public void togglePlayPause() {
        if (playback == null || playback.video == null) return;
        if (!playback.infoLoaded) {
            if (playback.error) retryPlayback();
            return;
        }
        if (playback.error) {
            if (playback.audioOnly) {
                playback.error = false;
                playback.errorMsg = "";
                startAudioPlayback(playback.positionMs);
            } else {
                retryPlayback();
            }
            return;
        }
        if (playback.audioOnly) {
            if (audioPlayer == null || !playback.prepared || playback.completed) {
                startAudioPlayback(playback.completed ? 0 : playback.positionMs);
                return;
            }
            try {
                if (playback.playing || audioPlayer.isPlaying()) {
                    audioPlayer.pause();
                    playback.playing = false;
                    setWakeLock(false);
                    abandonAudioFocus();
                    if (prefs.backgroundPlay()) refreshBackgroundListenService();
                    else stopBackgroundListenService();
                } else {
                    requestAudioFocusIfNeeded();
                    audioPlayer.start();
                    playback.playing = true;
                    setWakeLock(true);
                    if (prefs.backgroundPlay()) refreshBackgroundListenService();
                }
            } catch (Throwable ignored) {
            }
        } else {
            if (playback.completed) {
                startVideoPlayback(0);
                return;
            }
            if (!playback.prepared) {
                startVideoPlayback(playback.positionMs);
                return;
            }
            try {
                if (videoView.isPlaying()) {
                    videoView.pause();
                    playback.playing = false;
                    abandonAudioFocus();
                } else {
                    requestAudioFocusIfNeeded();
                    videoView.start();
                    playback.playing = true;
                }
            } catch (Throwable ignored) {
            }
        }
        watch.invalidate();
    }

    public void retryPlayback() {
        if (playback == null || playback.video == null) return;
        Video v = playback.video;
        long pos = playback.positionMs;
        boolean audioMode = playback.audioOnly;
        // Discard a potentially broken direct/proxy stream and resolve it again;
        // otherwise tapping retry would immediately reuse the same failed URL.
        v.videoUrl = "";
        infoCache.remove(v.id);
        playVideoInternal(v, playerReturnScreen, pos, audioMode);
    }

    /** Direct googlevideo URLs occasionally return 403 (e.g. some Topic/music videos);
     *  retry through the Invidious instance's local proxy stream. */
    private void retryWithLocalProxy(final Video v, final boolean audioOnly, final long pos) {
        toast(I18n.t("直连播放失败，正在切换线路重试…", "Direct playback failed. Trying another route…"));
        final PlaybackState attempt = playback;
        final ArrayList<String> tried = attempt == null
                ? new ArrayList<String>() : new ArrayList<>(attempt.proxyBasesTried);
        io.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    // Use the dedicated proxy order and verify the stream actually
                    // delivers bytes before handing it to MediaPlayer.
                    final String usedBase = Backend.fetchDetailsLocal(v, tried);
                    Log.w("WTPlayer", "proxy retry using " + usedBase + " for " + v.id);
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (activityDestroyed || playback == null || playback != attempt || playback.video != v) return;
                            playback.proxyTried = true;
                            playback.proxyBasesTried.add(usedBase);
                            // Remember the working proxy URL so the next play from
                            // Liked/History does not repeat the failing direct URL.
                            infoCache.put(v.id, v);
                            playback.audioOnly = audioOnly;
                            if (playback.durationMs <= 0 && v.lengthSeconds > 0) playback.durationMs = v.lengthSeconds * 1000L;
                            if (audioOnly) {
                                if (watch.getScreen() != WatchView.SC_AUDIO) {
                                    watch.setScreen(WatchView.SC_AUDIO);
                                    keepScreenOn(false);
                                }
                                startAudioPlayback(pos);
                            } else {
                                if (watch.getScreen() != WatchView.SC_PLAYER) {
                                    watch.setScreen(WatchView.SC_PLAYER);
                                    keepScreenOn(true);
                                }
                                startVideoPlayback(pos);
                            }
                        }
                    });
                } catch (final Exception e) {
                    Log.w("WTPlayer", "proxy retry failed for " + v.id + " : " + e);
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (activityDestroyed || playback == null || playback != attempt || playback.video != v) return;
                            playback.error = true;
                            playback.errorMsg = e.getMessage() == null
                                    ? I18n.t("播放失败：直连与代理线路都不可用", "Playback failed: both direct and proxy routes are unavailable") : e.getMessage();
                            playback.playing = false;
                            playback.prepared = false;
                            playback.buffering = false;
                            setWakeLock(false);
                            stopBackgroundListenService();
                            setVideoSurfaceVisible(false);
                            syncBufferingOverlay();
                            watch.invalidate();
                        }
                    });
                }
            }
        });
    }

    public void seekBy(long deltaMs) {
        if (playback == null || !playback.infoLoaded || playback.error) return;
        long dur = currentDuration();
        if (dur <= 0) dur = playback.durationMs;
        long pos = currentPosition() + deltaMs;
        if (dur > 0) pos = Math.max(0, Math.min(dur, pos));
        seekTo(pos);
    }

    public void seekTo(long ms) {
        if (playback == null || !playback.infoLoaded || playback.error) return;
        long dur = currentDuration();
        if (dur <= 0) dur = playback.durationMs;
        if (dur > 0) ms = Math.max(0, Math.min(dur, ms));
        playback.positionMs = ms;
        playback.completed = false;
        try {
            if (playback.audioOnly) {
                if (audioPlayer != null && playback.prepared) audioPlayer.seekTo((int) ms);
            } else {
                if (videoView != null && playback.prepared) videoView.seekTo((int) ms);
            }
        } catch (Throwable ignored) {
        }
        watch.invalidate();
    }

    public void toggleAudioMode() {
        if (playback == null || playback.video == null) return;
        if (!playback.infoLoaded) {
            toast(I18n.t("视频信息加载中", "Loading video info"));
            return;
        }
        long pos = currentPosition();
        releasePlayers();
        playback.audioOnly = !playback.audioOnly;
        playback.positionMs = pos;
        if (playback.audioOnly) {
            watch.setScreen(WatchView.SC_AUDIO);
            keepScreenOn(false);
            startAudioPlayback(pos);
        } else {
            watch.setScreenBack(WatchView.SC_PLAYER);
            keepScreenOn(true);
            startVideoPlayback(pos);
        }
        watch.invalidate();
    }

    public void leaveAudioToPlayer() {
        if (playback == null || playback.video == null) {
            watch.setScreenBack(WatchView.SC_HOME);
            return;
        }
        long pos = currentPosition();
        releasePlayers();
        playback.audioOnly = false;
        playback.positionMs = pos;
        watch.setScreenBack(WatchView.SC_PLAYER);
        keepScreenOn(true);
        if (playback.infoLoaded) startVideoPlayback(pos);
        watch.invalidate();
    }

    public void leavePlayer() {
        if (playback != null && playback.video != null) {
            long pos = currentPosition();
            if (pos > 3000) prefs.savePosition(playback.video.id, pos);
        }
        releasePlayers();
        keepScreenOn(false);
        playback = null;
        trackBackStack.clear();
        trackForwardStack.clear();
        watch.setScreenBack(playerReturnScreen);
        watch.invalidate();
    }

    // ------------------------------------------------------------------ details
    public void openDetails() {
        if (playback == null || playback.video == null || !playback.infoLoaded) {
            toast(I18n.t("视频信息加载中", "Loading video info"));
            return;
        }
        detailsVideo = playback.video;
        detailsReturnPos = currentPosition();
        releasePlayers();
        keepScreenOn(false);
        comments = new ArrayList<>();
        commentsLoading = true;
        commentsError = null;
        commentsUnavailable = false;
        channelStatsLoading = true;
        watch.setScreen(WatchView.SC_DETAILS);
        watch.invalidate();
        loadComments(detailsVideo.id);
        loadChannelStats(detailsVideo);
    }

    public void backFromDetails() {
        if (detailsVideo == null) {
            watch.setScreenBack(WatchView.SC_HOME);
            return;
        }
        Video v = detailsVideo;
        long pos = detailsReturnPos;
        keepScreenOn(true);
        watch.setScreenBack(WatchView.SC_PLAYER);
        playVideoInternal(v, playerReturnScreen, pos);
    }

    private void loadComments(String videoId) {
        final int seq = ++commentsSeq;
        io.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<CommentItem> list = Backend.fetchComments(videoId);
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (activityDestroyed) return;
                            if (seq != commentsSeq) return;
                            comments = list;
                            commentsLoading = false;
                            commentsError = null;
                            commentsUnavailable = false;
                            if (watch.getScreen() == WatchView.SC_DETAILS) watch.invalidate();
                        }
                    });
                } catch (final Backend.CommentsUnavailableException e) {
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (activityDestroyed) return;
                            if (seq != commentsSeq) return;
                            comments = new ArrayList<>();
                            commentsLoading = false;
                            commentsError = null;
                            commentsUnavailable = true;
                            if (watch.getScreen() == WatchView.SC_DETAILS) watch.invalidate();
                        }
                    });
                } catch (final Exception e) {
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (activityDestroyed) return;
                            if (seq != commentsSeq) return;
                            comments = new ArrayList<>();
                            commentsLoading = false;
                            commentsUnavailable = false;
                            commentsError = I18n.t("评论加载失败", "Can't load comments");
                            if (watch.getScreen() == WatchView.SC_DETAILS) watch.invalidate();
                        }
                    });
                }
            }
        });
    }

    public void retryComments() {
        if (detailsVideo == null || commentsLoading) return;
        comments = new ArrayList<>();
        commentsLoading = true;
        commentsError = null;
        commentsUnavailable = false;
        if (watch != null) watch.invalidate();
        loadComments(detailsVideo.id);
    }

    private void loadChannelStats(final Video v) {
        final int seq = ++channelStatsSeq;
        io.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    Backend.fillChannelStats(v);
                } catch (Exception ignored) {
                }
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (activityDestroyed || seq != channelStatsSeq) return;
                        channelStatsLoading = false;
                        if (watch != null && watch.getScreen() == WatchView.SC_DETAILS) watch.invalidate();
                    }
                });
            }
        });
    }

    // ------------------------------------------------------------------ voice / text input
    public void askVoiceSearch() {
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingVoiceAfterPermission = true;
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_SPEECH_PERM);
            return;
        }
        launchVoice();
    }

    private void launchVoice() {
        try {
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_PROMPT, I18n.t("想看点什么？", "What would you like to watch?"));
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag());
            if (intent.resolveActivity(getPackageManager()) == null) {
                toast(I18n.t("手表没有可用的语音识别，改用键盘输入", "Voice input isn't available. Use the keyboard instead."));
                askTextSearch();
                return;
            }
            startActivityForResult(intent, REQ_VOICE);
        } catch (Throwable t) {
            toast(I18n.t("手表没有可用的语音识别，改用键盘输入", "Voice input isn't available. Use the keyboard instead."));
            askTextSearch();
        }
    }

    public void askTextSearch() {
        final EditText et = new EditText(this);
        et.setSingleLine(true);
        et.setHint(I18n.t("搜索视频、频道", "Search videos"));
        et.setTextColor(Color.WHITE);
        et.setHintTextColor(0xFFA8AEBA);
        et.setInputType(InputType.TYPE_CLASS_TEXT);
        et.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        AlertDialog dialog = new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(I18n.t("搜索", "Search"))
                .setView(et)
                .setPositiveButton(I18n.t("搜索", "Search"), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        watch.submitSearch(et.getText().toString());
                    }
                })
                .setNegativeButton(I18n.t("取消", "Cancel"), null)
                .create();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        dialog.show();
        et.requestFocus();
    }

    /** Called from the full-page quality picker in WatchView. */
    public void applyQuality(int idx) {
        if (prefs == null || idx < 0 || idx > 3) return;
        prefs.setQuality(idx);
        Backend.setQualityPreference(idx);
        infoCache.clear();
        if (watch != null) watch.invalidate();
        final String[] labels = {
                I18n.t("自动（约 360p）", "Auto (~360p)"),
                "240p", "360p", "480p"
        };
        toast(idx == 0
                ? I18n.t("默认画质：自动（约 360p）", "Video quality: Auto (~360p)")
                : I18n.t("默认画质：", "Video quality: ") + labels[idx] + I18n.t("，新播放生效", ", applies to new playback"));
    }

    public void toast(String msg) {
        if (msg == null) return;
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    public void shareVideo(Video v) {
        if (v == null) return;
        try {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_SUBJECT, v.title);
            send.putExtra(Intent.EXTRA_TEXT, "https://youtu.be/" + v.id);
            startActivity(Intent.createChooser(send, I18n.t("分享视频", "Share video")));
        } catch (Throwable t) {
            toast(I18n.t("没有可用的分享应用", "No app available to share"));
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_VOICE) {
            ArrayList<String> matches = (resultCode == RESULT_OK && data != null)
                    ? data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS) : null;
            if (matches != null && !matches.isEmpty()) {
                watch.submitSearch(matches.get(0));
            } else {
                // Some watch ROMs ship a recognizer that closes immediately or is
                // unavailable; never leave the mic button doing nothing.
                toast(I18n.t("没有识别到语音，改用键盘输入", "No speech detected. Use the keyboard instead."));
                askTextSearch();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_SPEECH_PERM) {
            if (grantResults != null && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (pendingVoiceAfterPermission) launchVoice();
            } else {
                toast(I18n.t("没有麦克风权限，改用键盘输入", "No microphone permission. Use the keyboard instead."));
                askTextSearch();
            }
            pendingVoiceAfterPermission = false;
        }
    }

    /** Rotating loading ring shown above the VideoView while buffering. */
    private static class BufferingOverlay extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final ValueAnimator spin;
        private float phase = 0f;

        BufferingOverlay(Context context) {
            super(context);
            setClickable(false);
            setFocusable(false);
            spin = ValueAnimator.ofFloat(0f, 360f);
            spin.setDuration(1000);
            spin.setRepeatCount(ValueAnimator.INFINITE);
            spin.setInterpolator(new LinearInterpolator());
            spin.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    phase = (Float) a.getAnimatedValue();
                    invalidate();
                }
            });
        }

        void startSpin() {
            if (!spin.isStarted()) spin.start();
        }

        void stopSpin() {
            spin.cancel();
            phase = 0f;
        }

        @Override
        protected void onDetachedFromWindow() {
            spin.cancel();
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float scale = getWidth() / 320f;
            if (scale <= 0f) return;
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float r = 21f * scale;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x99000000);
            canvas.drawCircle(cx, cy, 34f * scale, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(4.5f * scale);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(0x44FFFFFF);
            canvas.drawCircle(cx, cy, r, paint);
            paint.setColor(0xFFFFFFFF);
            canvas.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), phase, 260f, false, paint);
        }
    }
}
