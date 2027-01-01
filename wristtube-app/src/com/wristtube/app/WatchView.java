package com.wristtube.app;

import android.content.Context;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.ViewConfiguration;
import android.view.VelocityTracker;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AnimationUtils;
import android.view.animation.Interpolator;
import android.widget.OverScroller;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** The whole WristTube UI, drawn on a 320x360 virtual canvas. */
public class WatchView extends View {
    public static final int SC_HOME = 0, SC_BROWSE = 1, SC_SEARCH = 2, SC_RESULTS = 3, SC_PLAYER = 4,
    SC_AUDIO = 5, SC_DETAILS = 6, SC_SETTINGS = 7, SC_LOGIN = 8, SC_LIST = 9, SC_QUALITY = 10;

    private static final int BG = 0xFF000000;
    private static final int SURFACE = 0xFF101216;
    private static final int SURFACE2 = 0xFF1B1E24;
    private static final int SURFACE3 = 0xFF282C34;
    private static final int LINE = 0xFF262A32;
    private static final int TEXT = 0xFFF6F7F9;
    private static final int TEXT2 = 0xFFA8AEBA;
    private static final int TEXT3 = 0xFF727A86;
    private static final int PRIMARY = 0xFFFF6B4A;
    private static final int PRIMARY_HI = 0xFFFF9A80;
    private static final int ON_PRIMARY = 0xFF1D0A05;
    private static final int PRIMARY_CONTAINER = 0xFF3B1B12;
    private static final int ON_PRIMARY_CONTAINER = 0xFFFFD9CF;
    private static final int BLUE = 0xFFA8C7FA;
    private static final int BLUE_CONTAINER = 0xFF1A2B42;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int ICON_DIM = 0xFFDADEE5;

    // Global type scale: the original 320x360 design used very small labels
    // (11-15 px), which read like 6-7sp on the watch. Scale all UI text up to
    // a normal watch-app proportion while keeping the 320x360 canvas.
    private static final float TS = 1.25f;
    private static final int TOPBAR_Y = 46;
    private static final int CONTENT_TOP = 78;
    private static final int ROW_H = 90;
    // Home feed is a one-card-per-screen carousel of large 16:9 covers.
    private static final float HOME_CARD_TOP = 86f;
    private static final float HOME_COVER_H = 162f;
    private static final float HOME_CARD_PITCH = 304f;
    // Audio page: normal cover and the enlarged cover after tapping it.
    private static final float AUD_COVER_L = 82f, AUD_COVER_T = 38f, AUD_COVER_R = 238f, AUD_COVER_B = 194f;
    private static final float AUD_BIG_L = 48f, AUD_BIG_T = 18f, AUD_BIG_R = 272f, AUD_BIG_B = 242f;
    private static final float AUD_CTRL_Y = 316f;


    private final MainActivity activity;
    private final Prefs prefs;
    private final ImageLoader images;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newFixedThreadPool(2);
    private final ArrayList<String> iconNames = new ArrayList<>();
    private final HashMap<String, Integer> icons = new HashMap<>();
    private final HashMap<String, Paint> paints = new HashMap<>();
    private Typeface googleTypeface, notoBold, notoMedium, notoRegular, iconTypeface, cjkTypeface;
    private Paint cjkProbe;
    private final HashMap<Integer, Boolean> cjkCoverage = new HashMap<>();
    private boolean useSystemFont = false;
    private final Paint shapePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint clipPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Runnable redraw = new Runnable() {
        @Override
        public void run() {
            if (!destroyed) invalidate();
        }
    };
    private volatile boolean destroyed = false;

    private int screen = SC_HOME;
    private int scrollY = 0, maxScroll = 0;
    private boolean dragging = false;
    private float downX, downY;
    private float lastDragY;
    private boolean tapCancelled = false;
    private OverScroller scroller;
    private VelocityTracker velocityTracker;
    private int touchSlop;
    private int minFlingVelocity, maxFlingVelocity;
    private final HashMap<String, ArrayList<String>> wrapCache = new HashMap<>();

    // Page transition (Material-style horizontal shared axis with parallax).
    private Bitmap transitionBitmap;
    private float transitionT = 1f;
    private int transitionDir = 1;
    private ValueAnimator transitionAnim;
    private Interpolator transitionInterpolator;

    // home
    private final List<Video> homeVideos = new ArrayList<>();
    /** The list the current playback was started from, used for 上一首/下一首. */
    private ArrayList<Video> activeQueue = new ArrayList<>();
    private int homeChip = 0;
    private boolean homeLoading = true;
    private String homeError = null;
    private int homeSeq = 0;

    // search
    private String query = "";
    private final List<Video> results = new ArrayList<>();
    private boolean resultsLoading = false;
    private String resultsError = null;
    private int resultsSeq = 0;
    private int searchReturn = SC_HOME;

    // generic list
    private int listKind = 0;
    private final List<Video> listVideos = new ArrayList<>();
    private boolean listLoading = false;
    private int listSeq = 0;
    private String listError = null;

    // Google account / device-code login
    private final GoogleAuth google;
    private boolean loginStarting = false;
    private GoogleAuth.DeviceStart deviceStart = null;
    private String loginError = null;
    private long loginDeadline = 0L;
    private int loginSeq = 0;
    private Runnable pollRunnable = null;
    private boolean logoutBusy = false;

    // details
    private int detailsPage = 0;
    private boolean detailsLiked = false;
    private final HashSet<String> expandedComments = new HashSet<>();
    private boolean pagerDragging = false;
    private float detailsDragDx = 0f;
    private ValueAnimator pagerAnim;
    private int pagerSnapTarget = -1;
    private boolean swallowTouch = false;

    // audio cover tap: expand cover + hide chrome, tap again to restore
    private boolean audioExpanded = false;
    private float audioExpandT = 0f;
    private ValueAnimator audioExpandAnim;

    // video player: video fills the screen; chrome is an overlay that toggles on tap
    private boolean playerControlsVisible = true;
    private boolean renderingSnapshot = false;
    private String cachedAppVersion = null;
    private static final long PLAYER_CHROME_TIMEOUT_MS = 5000L;
    private final Runnable playerChromeHideRunnable = new Runnable() {
        @Override
        public void run() {
            if (screen != SC_PLAYER || !playerControlsVisible) return;
            playerControlsVisible = false;
            invalidate();
        }
    };

    /** Restart the five-second auto-hide countdown for the overlay controls. */
    private void schedulePlayerChromeHide() {
        removeCallbacks(playerChromeHideRunnable);
        postDelayed(playerChromeHideRunnable, PLAYER_CHROME_TIMEOUT_MS);
    }

    private void cancelPlayerChromeHide() {
        removeCallbacks(playerChromeHideRunnable);
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelPlayerChromeHide();
        super.onDetachedFromWindow();
    }

    public WatchView(MainActivity activity) {
        super(activity);
        this.activity = activity;
        this.prefs = new Prefs(activity);
        this.images = new ImageLoader(activity);
        this.google = new GoogleAuth(activity);
        setFocusable(true);
        scroller = new OverScroller(activity);
        ViewConfiguration vc = ViewConfiguration.get(activity);
        touchSlop = vc.getScaledTouchSlop();
        minFlingVelocity = vc.getScaledMinimumFlingVelocity();
        maxFlingVelocity = vc.getScaledMaximumFlingVelocity();
        transitionInterpolator = AnimationUtils.loadInterpolator(activity, android.R.interpolator.fast_out_slow_in);
        useSystemFont = prefs.systemFont();
        loadFonts();
        loadIcons();
        loadHome(0);
    }

    public int getScreen() {
        return screen;
    }

    public void setScreen(int s) {
        switchTo(s, false);
    }

    /** Navigate "back" so the transition slides in the opposite direction. */
    public void setScreenBack(int s) {
        switchTo(s, true);
    }

    private void switchTo(int s, boolean back) {
        if (s == screen) {
            invalidate();
            return;
        }
        final int from = screen;
        dragging = false;
        tapCancelled = false;
        if (scroller != null) scroller.forceFinished(true);
        if (s != SC_LOGIN) cancelLoginFlow();
        if (s == SC_LOGIN && screen != SC_LOGIN) loginError = null;
        boolean animated = false;
        if (!destroyed && getWidth() > 0 && getHeight() > 0) {
            if (transitionBitmap != null || transitionAnim != null) {
                cancelTransition();
            }
            try {
                Bitmap bmp = Bitmap.createBitmap(320, 360, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(bmp);
                renderingSnapshot = true;
                try {
                    drawScreen(c);
                } finally {
                    renderingSnapshot = false;
                }
                transitionBitmap = bmp;
                animated = true;
            } catch (Throwable ignored) {
                transitionBitmap = null;
            }
        }
        screen = s;
        cancelPagerAnim();
        swallowTouch = false;
        audioExpanded = false;
        audioExpandT = 0f;
        if (audioExpandAnim != null) {
            audioExpandAnim.cancel();
            audioExpandAnim = null;
        }
        scrollY = 0;
        maxScroll = 0;
        if (s == SC_PLAYER) {
            playerControlsVisible = true;
            schedulePlayerChromeHide();
        } else {
            cancelPlayerChromeHide();
        }
        if (s == SC_DETAILS) {
            detailsPage = 0;
            Video dv = detailVideo();
            detailsLiked = dv != null && prefs.isLiked(dv.id);
            expandedComments.clear();
            detailsDragDx = 0f;
            pagerDragging = false;
        }
        if (s == SC_LIST) {
            reloadList();
        }
        if (animated) startTransition(back ? -1 : 1);
        else invalidate();
        Log.d("WTNav", "nav " + from + " -> " + s + " back=" + back + " animated=" + animated);
    }

    private void startTransition(int dir) {
        transitionDir = dir;
        transitionT = 0f;
        Log.d("WTNav", "anim start dir=" + dir);
        transitionAnim = ValueAnimator.ofFloat(0f, 1f);
        transitionAnim.setDuration(260);
        transitionAnim.setInterpolator(transitionInterpolator);
        transitionAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                transitionT = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        transitionAnim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                if (transitionT >= 0.999f) finishTransition();
            }
        });
        transitionAnim.start();
    }

    private void finishTransition() {
        transitionT = 1f;
        transitionAnim = null;
        Log.d("WTNav", "anim end");
        if (transitionBitmap != null) {
            try {
                transitionBitmap.recycle();
            } catch (Throwable ignored) {
            }
            transitionBitmap = null;
        }
        invalidate();
    }

    private void cancelTransition() {
        if (transitionAnim != null) {
            try {
                transitionAnim.cancel();
            } catch (Throwable ignored) {
            }
            transitionAnim = null;
        }
        transitionT = 1f;
        if (transitionBitmap != null) {
            try {
                transitionBitmap.recycle();
            } catch (Throwable ignored) {
            }
            transitionBitmap = null;
        }
    }

    public boolean handleBack() {
        switch (screen) {
            case SC_HOME:
                return false;
            case SC_BROWSE:
                setScreenBack(SC_HOME);
                return true;
            case SC_SEARCH:
                setScreenBack(searchReturn);
                return true;
            case SC_RESULTS:
                setScreenBack(SC_SEARCH);
                return true;
            case SC_PLAYER:
                activity.leavePlayer();
                return true;
            case SC_AUDIO:
                if (audioExpanded) {
                    toggleAudioExpand();
                    return true;
                }
                activity.leaveAudioToPlayer();
                return true;
            case SC_DETAILS:
                // Per request, the system back gesture is disabled while the
                // details pager is open: a left/right swipe must never eject the
                // page. The prominent top-left arrow is the explicit way out.
                // If a horizontal drag was in flight when the system tried to
                // take over, finish that page change instead of dropping it.
                if (pagerDragging) {
                    float commitV = Math.abs(detailsDragDx) > 8f
                            ? (detailsDragDx < 0f ? -900f : 900f) : 0f;
                    finishPagerDrag(commitV);
                }
                Log.d("WTNav", "details: system back ignored");
                return true;
            case SC_SETTINGS:
            case SC_QUALITY:
            case SC_LOGIN:
            case SC_LIST:
                setScreenBack(screen == SC_QUALITY ? SC_SETTINGS : SC_BROWSE);
                return true;
            default:
                return false;
        }
    }

    private void loadFonts() {
        try {
            googleTypeface = Typeface.createFromAsset(getContext().getAssets(), "fonts/GoogleSansFlex.ttf");
        } catch (Throwable t) {
            googleTypeface = null;
        }
        try {
            iconTypeface = Typeface.createFromAsset(getContext().getAssets(), "fonts/MaterialIconsRound.otf");
        } catch (Throwable t) {
            iconTypeface = null;
        }
        try {
            cjkTypeface = Typeface.createFromAsset(getContext().getAssets(), "fonts/NotoSansSC-UI-VF.ttf");
        } catch (Throwable t) {
            cjkTypeface = null;
        }
        cjkProbe = null;
        if (cjkTypeface != null) {
            cjkProbe = new Paint(Paint.ANTI_ALIAS_FLAG);
            cjkProbe.setTypeface(cjkTypeface);
            cjkProbe.setTextSize(24f);
        }
        Typeface fallback = Typeface.DEFAULT;
        notoRegular = safeSystemTypeface("sans-serif", Typeface.NORMAL, fallback);
        notoMedium = safeSystemTypeface("sans-serif-medium", Typeface.NORMAL, notoRegular);
        notoBold = safeSystemTypeface("sans-serif", Typeface.BOLD, notoRegular);
    }

    /** Some watch firmware lacks a named family/style; keep a guaranteed fallback. */
    private Typeface safeSystemTypeface(String family, int style, Typeface fallback) {
        try {
            Typeface t = Typeface.create(family, style);
            return t != null ? t : fallback;
        } catch (Throwable t) {
            return fallback;
        }
    }

    private void loadIcons() {
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(getContext().getAssets().open("icons/codepoints.txt"), "UTF-8"));
            String line;
            while ((line = br.readLine()) != null) {
                String[] p = line.trim().split("\\s+");
                if (p.length == 2) {
                    iconNames.add(p[0]);
                    icons.put(p[0], Integer.parseInt(p[1], 16));
                }
            }
            br.close();
        } catch (Throwable ignored) {
        }
    }

    // ------------------------------------------------------------------ text engine
    private static boolean isGoogleScript(int cp) {
        return cp <= 0x024F
                || (cp >= 0x1E00 && cp <= 0x1EFF)
                || (cp >= 0x0370 && cp <= 0x052F)
                || (cp >= 0x2000 && cp <= 0x206F)
                || (cp >= 0x20A0 && cp <= 0x20CF)
                || (cp >= 0x2100 && cp <= 0x214F)
                || (cp >= 0x2C60 && cp <= 0x2C7F)
                || (cp >= 0xA720 && cp <= 0xA7FF);
    }

    private Paint paintFor(String family, int weight, float size, int color) {
        String key = family + "|" + weight + "|" + size + "|" + color;
        Paint p = paints.get(key);
        if (p != null) return p;
        p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setSubpixelText(true);
        p.setTextSize(size);
        p.setColor(color);
        if ("icon".equals(family)) {
            if (iconTypeface != null) p.setTypeface(iconTypeface);
            p.setTextAlign(Paint.Align.CENTER);
        } else if ("cjk".equals(family) && !useSystemFont && cjkTypeface != null) {
            // Bundled Noto Sans SC subset (GB2312 + common Traditional Chinese).
            p.setTypeface(cjkTypeface);
            if (Build.VERSION.SDK_INT >= 26) {
                try {
                    p.setFontVariationSettings("'wght' " + weight);
                } catch (Throwable ignored) {
                }
            } else if (weight >= 600) {
                p.setFakeBoldText(true);
            }
        } else if ("noto".equals(family) || "cjk".equals(family) || useSystemFont) {
            if (weight >= 600) p.setTypeface(notoBold);
            else if (weight >= 500) p.setTypeface(notoMedium);
            else p.setTypeface(notoRegular);
        } else {
            p.setTypeface(googleTypeface != null ? googleTypeface : notoRegular);
            if (Build.VERSION.SDK_INT >= 26) {
                try {
                    p.setFontVariationSettings("'wght' " + weight);
                } catch (Throwable ignored) {
                }
            } else if (weight >= 600) {
                p.setFakeBoldText(true);
            }
        }
        paints.put(key, p);
        return p;
    }

    private static class Run {
        String seg;
        float w;
        String family;
    }

    /** True when the bundled CJK subset contains this code point (cached). */
    private boolean cjkHasGlyph(int cp) {
        if (cjkTypeface == null || cjkProbe == null) return false;
        Boolean cached = cjkCoverage.get(cp);
        if (cached != null) return cached;
        boolean ok;
        try {
            ok = cjkProbe.hasGlyph(new String(Character.toChars(cp)));
        } catch (Throwable t) {
            ok = false;
        }
        if (cjkCoverage.size() > 8192) cjkCoverage.clear();
        cjkCoverage.put(cp, ok);
        return ok;
    }

    private ArrayList<Run> runs(String s, float size, int weight) {
        ArrayList<Run> out = new ArrayList<>();
        if (s == null || s.length() == 0) return out;
        size = size * TS;
        StringBuilder buf = new StringBuilder();
        String curFamily = null;
        boolean have = false;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            if (cp >= 0x1F000 || cp == 0x200D || cp == 0xFE0E || cp == 0xFE0F || cp == 0x20E3
                    || (cp >= 0x2600 && cp <= 0x27BF) || (cp >= 0x2B00 && cp <= 0x2BFF)
                    || (cp >= 0x2300 && cp <= 0x23FF)) continue;
            String family;
            if (useSystemFont) family = "noto";
            else if (isGoogleScript(cp)) family = "google";
            else family = (cjkTypeface != null && cjkHasGlyph(cp)) ? "cjk" : "noto";
            if (have && !family.equals(curFamily)) {
                addRun(out, buf.toString(), curFamily, size, weight);
                buf.setLength(0);
            }
            curFamily = family;
            have = true;
            buf.appendCodePoint(cp);
        }
        if (buf.length() > 0) addRun(out, buf.toString(), curFamily, size, weight);
        return out;
    }

    private void addRun(ArrayList<Run> out, String seg, String family, float size, int weight) {
        Run r = new Run();
        r.seg = seg;
        r.family = family;
        r.w = paintFor(family, weight, size, 0xFF000000).measureText(seg);
        out.add(r);
    }

    private float textWidth(String s, float size, int weight) {
        if (s == null || s.length() == 0) return 0;
        float w = 0;
        for (Run r : runs(s, size, weight)) w += r.w;
        return w;
    }

    private String fit(String s, float size, int weight, float maxW) {
        if (s == null) return "";
        if (textWidth(s, size, weight) <= maxW) return s;
        String ell = "…";
        int lo = 0, hi = s.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) / 2;
            if (textWidth(s.substring(0, mid) + ell, size, weight) <= maxW) lo = mid;
            else hi = mid - 1;
        }
        return s.substring(0, lo).trim() + ell;
    }

    private ArrayList<String> wrap(String s, float size, int weight, float maxW, int maxLines) {
        ArrayList<String> lines = new ArrayList<>();
        if (s == null) return lines;
        String[] paras = s.split("\n", -1);
        for (String para : paras) {
            if (para.length() == 0) {
                lines.add("");
                continue;
            }
            int start = 0;
            while (start < para.length()) {
                int end = start;
                int lastSpace = -1;
                while (end < para.length()) {
                    char ch = para.charAt(end);
                    if (textWidth(para.substring(start, end + 1), size, weight) > maxW && end > start) break;
                    if (ch == ' ') lastSpace = end;
                    end++;
                }
                int cut = end;
                if (end < para.length() && lastSpace > start) cut = lastSpace;
                String line = para.substring(start, cut).trim();
                if (line.length() == 0) {
                    start = cut;
                    while (start < para.length() && para.charAt(start) == ' ') start++;
                    continue;
                }
                lines.add(line);
                start = cut;
                while (start < para.length() && para.charAt(start) == ' ') start++;
            }
        }
        if (lines.isEmpty()) lines.add("");
        if (lines.size() > maxLines) {
            lines = new ArrayList<>(lines.subList(0, maxLines));
            String last = lines.get(maxLines - 1);
            if (!last.endsWith("…")) last = last + "…";
            lines.set(maxLines - 1, fit(last, size, weight, maxW));
        }
        return lines;
    }

    private float drawText(Canvas c, String s, float x, float y, float size, int weight, int color, int align, boolean shadow) {
        return drawText(c, s, x, y, size, weight, color, align, shadow, 0, 0);
    }

    private float drawText(Canvas c, String s, float x, float y, float size, int weight, int color, int align, boolean shadow, float dx, float dy) {
        if (s == null || s.length() == 0) return 0;
        ArrayList<Run> rs = runs(s, size, weight);
        float es = size * TS;
        float total = 0;
        boolean hasCjk = false;
        for (Run r : rs) {
            total += r.w;
            if (!"google".equals(r.family)) hasCjk = true;
        }
        float start = x;
        if (align == 1) start = x - total / 2f;
        else if (align == 2) start = x - total;
        float baseline = y + (hasCjk ? es : es * 0.97f);
        if (shadow) {
            drawRuns(c, rs, start + dx, baseline + dy, es, weight, 0xCC000000);
        }
        drawRuns(c, rs, start, baseline, es, weight, color);
        return total;
    }

    /**
     * drawText() positions glyphs by their top edge, so centering a line in a
     * card needs the visual centre (about 0.62 of the rendered em height),
     * not simply half of the em box.
     */
    private float textCenterTop(float centerY, float size) {
        return centerY - 0.62f * size * TS;
    }

    private void drawRuns(Canvas c, ArrayList<Run> rs, float start, float baseline, float size, int weight, int color) {
        float x = start;
        for (Run r : rs) {
            Paint p = paintFor(r.family, weight, size, color);
            c.drawText(r.seg, x, baseline, p);
            x += r.w;
        }
    }

    private float drawParagraph(Canvas c, String s, float x, float y, float size, int weight, int color, float maxW, float lineH, int maxLines) {
        ArrayList<String> lines = wrap(s == null ? "" : s, size, weight, maxW, maxLines);
        float yy = y;
        for (String line : lines) {
            drawText(c, line, x, yy, size, weight, color, 0, false);
            yy += lineH;
        }
        return yy;
    }

    // ------------------------------------------------------------------ shapes / icons
    private void rr(Canvas c, float l, float t, float r, float b, float rad, int color) {
        shapePaint.setColor(color);
        c.drawRoundRect(l, t, r, b, rad, rad, shapePaint);
    }

    private void circle(Canvas c, float cx, float cy, float r, int color) {
        shapePaint.setColor(color);
        c.drawCircle(cx, cy, r, shapePaint);
    }

    private void circleOutline(Canvas c, float cx, float cy, float r, int color, float stroke) {
        shapePaint.setColor(color);
        shapePaint.setStyle(Paint.Style.STROKE);
        shapePaint.setStrokeWidth(stroke);
        c.drawCircle(cx, cy, r, shapePaint);
        shapePaint.setStyle(Paint.Style.FILL);
    }

    private void hairline(Canvas c, float x0, float y, float x1, int alpha) {
        shapePaint.setColor(Color.argb(alpha, 255, 255, 255));
        shapePaint.setStrokeWidth(1f);
        c.drawLine(x0, y, x1, y, shapePaint);
    }

    private void icon(Canvas c, String name, float cx, float cy, float size, int color) {
        Integer code = icons.get(name);
        if (code == null || iconTypeface == null) return;
        Paint p = paintFor("icon", 400, size, color);
        Paint.FontMetrics fm = p.getFontMetrics();
        float baseline = cy - (fm.ascent + fm.descent) / 2f;
        c.drawText(new String(Character.toChars(code)), cx, baseline, p);
    }

    private void circleButton(Canvas c, float cx, float cy, float r, String iconName, float iconSize, int fill, int iconColor) {
        circle(c, cx, cy, r, fill);
        if (iconName != null) icon(c, iconName, cx, cy + 0.5f, iconSize, iconColor);
    }

    private void drawBadge(Canvas c, float right, float bottom, String text, float size) {
        if (text == null || text.length() == 0) return;
        float w = textWidth(text, size, 500) + 12;
        float es = size * TS;
        float h = es + 8;
        rr(c, right - w, bottom - h, right, bottom, 6, 0xA8000000);
        drawText(c, text, right - w / 2f, bottom - h + 4f, size, 500, WHITE, 1, false);
    }

    private float chipWidth(String label, float h, float fs, float pad) {
        return Math.max(h, pad * 2 + textWidth(label, fs, 600));
    }

    private float drawChip(Canvas c, float x, float y, String label, boolean selected, float h, float fs, float pad) {
        float w = chipWidth(label, h, fs, pad);
        rr(c, x, y, x + w, y + h, h / 2f, selected ? PRIMARY : SURFACE2);
        drawText(c, label, x + w / 2f, y + (h - fs * TS * 1.2f) / 2f + 0.5f, fs, 600, selected ? ON_PRIMARY : TEXT2, 1, false);
        return w;
    }

    private void drawSwitch(Canvas c, float x, float y, boolean on) {
        rr(c, x, y, x + 46, y + 28, 14, on ? PRIMARY : SURFACE3);
        float cx = on ? x + 46 - 14 : x + 14;
        circle(c, cx, y + 14, 11, on ? WHITE : TEXT2);
    }

    private void drawProgress(Canvas c, float x0, float x1, float y, float pct, float h, boolean knob) {
        rr(c, x0, y, x1, y + h, h / 2f, SURFACE3);
        pct = Math.max(0f, Math.min(1f, pct));
        float xf = x0 + (x1 - x0) * pct;
        if (pct > 0) rr(c, x0, y, xf, y + h, h / 2f, PRIMARY);
        if (knob && pct > 0) circle(c, xf, y + h / 2f, h + 2.2f, WHITE);
    }

    private void drawBitmapCover(Canvas c, Bitmap bmp, float l, float t, float r, float b, float rad) {
        if (bmp == null) return;
        RectF dst = new RectF(l, t, r, b);
        c.save();
        Path path = new Path();
        path.addRoundRect(dst, rad, rad, Path.Direction.CW);
        c.clipPath(path);
        float bw = bmp.getWidth(), bh = bmp.getHeight();
        float dw = r - l, dh = b - t;
        float srcAspect = bw / bh, dstAspect = dw / dh;
        Rect src;
        if (srcAspect > dstAspect) {
            float sw = bh * dstAspect;
            src = new Rect((int) ((bw - sw) / 2f), 0, (int) ((bw + sw) / 2f), (int) bh);
        } else {
            float sh = bw / dstAspect;
            src = new Rect(0, (int) ((bh - sh) / 2f), (int) bw, (int) ((bh + sh) / 2f));
        }
        c.drawBitmap(bmp, src, dst, bitmapPaint);
        c.restore();
    }

    private Bitmap thumbFor(Video v, int index) {
        if (v == null) return null;
        Bitmap b = null;
        if (v.thumb != null) b = v.thumb;
        else if (v.thumbnailUrl != null && v.thumbnailUrl.length() > 0) {
            b = images.getCached(v.thumbnailUrl);
            if (b == null) images.load(v.thumbnailUrl, redraw);
        }
        if (b != null) {
            v.thumb = b;
            return b;
        }
        // Never show an unrelated stock photo here. The real thumbnail may still
        // be downloading after the feed metadata arrives; drawThumb shows a
        // neutral placeholder until the actual cover is ready.
        return null;
    }

    private void drawThumb(Canvas c, Video v, int index, float l, float t, float r, float b, float rad, boolean fade) {
        Bitmap bmp = thumbFor(v, index);
        if (bmp != null) {
            drawBitmapCover(c, bmp, l, t, r, b, rad);
            if (fade) {
                c.save();
                Path path = new Path();
                path.addRoundRect(new RectF(l, t, r, b), rad, rad, Path.Direction.CW);
                c.clipPath(path);
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setShader(new LinearGradient(0, t, 0, b, new int[]{0x00000000, 0xB8000000, 0xFF000000}, new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
                c.drawRect(l, t, r, b, p);
                c.restore();
            }
        } else {
            rr(c, l, t, r, b, rad, SURFACE2);
            float cx = (l + r) * 0.5f;
            float cy = (t + b) * 0.5f;
            float side = Math.min(r - l, b - t);
            icon(c, "image", cx, cy, Math.max(16f, Math.min(28f, side * 0.22f)), 0x40FFFFFF);
        }
    }

    private void prefetch(List<Video> list) {
        if (list == null || destroyed) return;
        int n = Math.min(list.size(), 8);
        for (int i = 0; i < n; i++) {
            Video v = list.get(i);
            if (v.thumbnailUrl != null && v.thumbnailUrl.length() > 0) images.load(v.thumbnailUrl, redraw);
        }
    }

    // ------------------------------------------------------------------ chrome
    private void drawHomeTopbar(Canvas c) {
        rr(c, 16, TOPBAR_Y - 18, 52, TOPBAR_Y + 18, 12, PRIMARY);
        icon(c, "play_arrow", 34, TOPBAR_Y, 24, ON_PRIMARY);
        // Align the title's optical centre with the logo capsule and round buttons (TOPBAR_Y).
        drawText(c, homeChip == 2 ? I18n.t("热门", "Popular") : I18n.t("首页", "Home"), 64, TOPBAR_Y - 17, 23, 700, TEXT, 0, false);
        circleButton(c, 212, TOPBAR_Y, 30, "search", 26, SURFACE2, TEXT);
        circleButton(c, 276, TOPBAR_Y, 30, "apps", 26, SURFACE2, TEXT);
    }

    private void drawTopbar(Canvas c, String title, boolean back, String rightIcon, int rightFill, int rightColor) {
        if (back) {
            circleButton(c, 44, TOPBAR_Y, 30, "arrow_back", 26, SURFACE2, TEXT);
            drawText(c, title, 88, TOPBAR_Y - 17, 23, 700, TEXT, 0, false);
        } else {
            drawText(c, title, 16, TOPBAR_Y - 17, 23, 700, TEXT, 0, false);
        }
        if (rightIcon != null) circleButton(c, 276, TOPBAR_Y, 30, rightIcon, 26, rightFill, rightColor);
    }

    private void sectionLabel(Canvas c, String s, float y, String right) {
        drawText(c, s, 16, y, 14, 650, 0xFFC9CDD4, 0, false);
        if (right != null) drawText(c, right, 304, y, 13, 600, BLUE, 2, false);
    }

    private void drawEmpty(Canvas c, String title, String sub) {
        drawText(c, title, 160, 148, 20, 650, TEXT, 1, false);
        ArrayList<String> lines = wrap(sub == null ? "" : sub, 14, 400, 248, 4);
        float y = 188;
        for (String line : lines) {
            float w = textWidth(line, 14, 400);
            drawText(c, line, 160 - w / 2f, y, 14, 400, TEXT2, 0, false);
            y += 24f;
        }
    }

    private void drawSkeletonHome(Canvas c) {
        float y = HOME_CARD_TOP;
        rr(c, 16, y, 304, y + HOME_COVER_H, 22, SURFACE);
        drawText(c, I18n.t("正在加载…", "Loading…"), 160, y + 70, 17, 600, TEXT2, 1, false);
        rr(c, 16, y + 172, 290, y + 198, 8, SURFACE);
        rr(c, 16, y + 208, 230, y + 232, 8, SURFACE);
        rr(c, 16, y + 244, 180, y + 260, 6, SURFACE);
        rr(c, 16, y + 268, 250, y + 282, 6, SURFACE);
    }

    /** Large, watch-first list row: 120x68 thumbnail + 20 px title + one meta line. */
    private void drawBigRow(Canvas c, Video v, int index, float y) {
        drawThumb(c, v, index, 16, y + 6, 136, y + 74, 14, false);
        String dur = v.durationText;
        if (dur == null || dur.length() == 0) dur = Video.formatDuration(v.lengthSeconds);
        drawBadge(c, 132, y + 70, dur, 11.5f);
        ArrayList<String> lines = wrapCached("row|" + v.id + "|" + v.title.hashCode(), v.title, 16, 650, 158, 2);
        float ly = y + 3;
        for (String line : lines) {
            drawText(c, line, 148, ly, 16, 650, TEXT, 0, false);
            ly += 25.5f;
        }
        drawText(c, fit(v.meta(), 11.5f, 400, 158), 148, y + 57, 11.5f, 400, TEXT2, 0, false);
    }

    private ArrayList<String> wrapCached(String key, String s, float size, int weight, float maxW, int maxLines) {
        ArrayList<String> hit = wrapCache.get(key);
        if (hit != null) return hit;
        ArrayList<String> lines = wrap(s, size, weight, maxW, maxLines);
        if (wrapCache.size() > 320) wrapCache.clear();
        wrapCache.put(key, lines);
        return lines;
    }

    private String viewsLine(Video v) {
        return v.viewCount > 0 ? formatViews(v.viewCount) + I18n.t("次观看", " views") : "";
    }

    /** Home feed card modelled on Apple Watch WristTube: huge cover, big title, big meta. */
    private void drawHomeCard(Canvas c, Video v, int index, float y, boolean continueCard) {
        drawThumb(c, v, index, 16, y, 304, y + HOME_COVER_H, 22, false);
        String dur = v.durationText;
        if (dur == null || dur.length() == 0) dur = Video.formatDuration(v.lengthSeconds);
        drawBadge(c, 294, y + HOME_COVER_H - 10, dur, 12.5f);
        long pos = continueCard ? prefs.positionMs(v.id) : 0;
        if (continueCard) {
            rr(c, 28, y + 10, 140, y + 42, 16, 0xB0000000);
            icon(c, "play_arrow", 42, y + 26, 17, WHITE);
            drawText(c, I18n.t("继续观看", "Continue"), 54, y + 17, 12.5f, 650, WHITE, 0, false);
            if (pos > 0) {
                float durMs = v.lengthSeconds > 0 ? v.lengthSeconds * 1000f : 1f;
        drawProgress(c, 28, 292, y + HOME_COVER_H - 10, pos / durMs, 3, true);
            }
        }
        ArrayList<String> lines = wrapCached("card|" + v.id + "|" + v.title.hashCode(), v.title, 20, 650, 288, 2);
        float ty = y + HOME_COVER_H + 10;
        for (String line : lines) {
            drawText(c, line, 16, ty, 20, 650, TEXT, 0, false);
            ty += 30f;
        }
        // Stack the author and metadata directly under the real title height.
        // Pinning them at y+234/y+255 left a big hole under one-line titles.
        float authorTop = ty - 2f;
        drawText(c, fit(v.author, 14, 600, 288), 16, authorTop, 14, 600, 0xFFD7DBE2, 0, false);
        String views = viewsLine(v);
        String pub = v.publishedText == null ? "" : v.publishedText.trim();
        String meta;
        if (continueCard) {
            String watched = pos > 0 ? I18n.t("已看 ", "Watched ") + Video.formatDuration((int) (pos / 1000L)) : I18n.t("最近观看", "Recently watched");
            meta = views.length() > 0 ? watched + " · " + views : watched;
        } else {
            meta = views;
            if (pub.length() > 0) meta = meta.length() > 0 ? meta + " · " + pub : pub;
        }
        drawText(c, fit(meta, 12, 400, 288), 16, authorTop + 21f, 12, 400, TEXT2, 0, false);
    }

    // ------------------------------------------------------------------ HOME
    private void loadHome(final int chip) {
        if (chip == 1) {
            activity.toast(I18n.t("登录后同步订阅；当前为游客模式", "Sign in to sync subscriptions; you're in guest mode"));
            return;
        }
        final String cacheKey = chip == 0 ? "home" : (chip == 2 ? "trending" : null);
        final List<Video> cached = cacheKey == null ? null : prefs.getFeedCache(cacheKey);
        final boolean showCache = cached != null && !cached.isEmpty();
        boolean sameChip = homeChip == chip;
        homeChip = chip;
        homeError = null;
        if (showCache) {
            homeVideos.clear();
            homeVideos.addAll(cached);
            homeLoading = false;
            prefetch(homeVideos);
        } else {
            homeLoading = true;
            homeVideos.clear();
        }
        if (!showCache || !sameChip) scrollY = 0;
        ++homeSeq;
        final int seq = homeSeq;
        invalidate();
        io.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<Video> data;
                    if (chip == 2) data = Backend.trending();
                    else if (chip == 3) data = Backend.search("shorts");
                    else if (chip == 0 && (google.isLoggedIn() || !prefs.getHistory().isEmpty())) {
                        data = fetchHomeForYou();
                    }
                    else data = Backend.search("4K walk");
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            if (destroyed || seq != homeSeq) return;
                            homeLoading = false;
                            homeError = null;
                            homeVideos.clear();
                            homeVideos.addAll(data);
                            if (cacheKey != null) prefs.saveFeedCache(cacheKey, data);
                            prefetch(homeVideos);
                            invalidate();
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            if (destroyed || seq != homeSeq) return;
                            homeLoading = false;
                            String msg = e.getMessage() == null ? I18n.t("网络不可用", "Network unavailable") : e.getMessage();
                            if (showCache || !homeVideos.isEmpty()) {
                                // Keep the last good feed visible; a refresh failure
                                // should not replace usable cached content with an
                                // error screen.
                                homeError = null;
                                activity.toast(msg);
                            } else {
                                homeError = msg;
                            }
                            invalidate();
                        }
                    });
                }
            }
        });
    }

    /**
     * Account-personalised home feed. YouTube's Data API no longer exposes the
     * official home recommendation feed (activities?home=true returns empty and
     * relatedToVideoId is rejected), so use the account's liked videos and this
     * device's watch history as seeds, then pull each seed's related videos
     * from Invidious. This keeps the home screen tied to what the account
     * actually listens to instead of generic "4K walk" results.
     */
    private List<Video> fetchHomeForYou() throws Exception {
        ArrayList<Video> liked = new ArrayList<>();
        if (google.isLoggedIn()) {
            try {
                liked = new ArrayList<>(google.fetchLiked());
            } catch (Exception e) {
                Log.w("WTReco", "liked fetch failed: " + e.getMessage());
            }
        }
        List<Video> history = prefs.getHistory();
        ArrayList<Video> seeds = new ArrayList<>();
        LinkedHashSet<String> seedIds = new LinkedHashSet<>();
        for (Video v : liked) {
            if (v == null || v.id == null || v.id.length() == 0) continue;
            if (seedIds.add(v.id)) seeds.add(v);
            if (seeds.size() >= 3) break;
        }
        for (Video v : history) {
            if (v == null || v.id == null || v.id.length() == 0) continue;
            if (seedIds.add(v.id)) seeds.add(v);
            if (seeds.size() >= 4) break;
        }
        if (seeds.isEmpty()) {
            throw new Exception(I18n.t("还没有可用于推荐的账号数据，请先喜欢视频或观看几个视频", "No recommendation data yet. Like or watch a few videos."));
        }

        ExecutorService pool = Executors.newFixedThreadPool(Math.min(4, seeds.size()));
        ArrayList<Future<List<Video>>> futures = new ArrayList<>();
        try {
            for (final Video seed : seeds) {
                futures.add(pool.submit(new Callable<List<Video>>() {
                    @Override
                    public List<Video> call() throws Exception {
                        return Backend.fetchRecommended(seed.id, 10);
                    }
                }));
            }
            LinkedHashMap<String, Video> out = new LinkedHashMap<>();
            long deadline = System.currentTimeMillis() + 14_000L;
            for (Future<List<Video>> f : futures) {
                long left = deadline - System.currentTimeMillis();
                if (left <= 0L) break;
                try {
                    List<Video> list = f.get(left, TimeUnit.MILLISECONDS);
                    if (list == null) continue;
                    for (Video v : list) {
                        if (v == null || v.id == null || v.id.length() == 0) continue;
                        if (seedIds.contains(v.id) || out.containsKey(v.id)) continue;
                        out.put(v.id, v);
                        if (out.size() >= 24) break;
                    }
                } catch (Exception ignored) {
                }
                if (out.size() >= 24) break;
            }
            if (out.isEmpty()) {
                // Account data could not reach Invidious; at least keep the feed
                // tied to liked/watched content instead of showing generic videos.
                for (Video v : liked) if (!seedIds.contains(v.id)) out.put(v.id, v);
                for (Video v : history) if (!seedIds.contains(v.id)) out.put(v.id, v);
            }
            Log.i("WTReco", "home seeds=" + seeds.size() + " result=" + out.size()
                    + " liked=" + liked.size() + " history=" + history.size());
            if (out.isEmpty()) throw new Exception(I18n.t("推荐加载失败，请稍后重试", "Recommendations unavailable. Try again later."));
            return new ArrayList<>(out.values());
        } finally {
            pool.shutdownNow();
        }
    }

    public void shutdown() {
        destroyed = true;
        cancelLoginFlow();
        cancelTransition();
        cancelPagerAnim();
        if (audioExpandAnim != null) {
            audioExpandAnim.cancel();
            audioExpandAnim = null;
        }
        io.shutdownNow();
        images.shutdown();
    }

    public void onLanguageChanged() {
        wrapCache.clear();
        invalidate();
    }

    /** Rebuild cached Paints and text wraps after switching between bundled and system fonts. */
    public void onFontChanged() {
        useSystemFont = prefs.systemFont();
        paints.clear();
        wrapCache.clear();
        invalidate();
    }

    // ------------------------------------------------------------------ Google account
    private void cancelLoginFlow() {
        ++loginSeq;
        if (pollRunnable != null) {
            ui.removeCallbacks(pollRunnable);
            pollRunnable = null;
        }
        deviceStart = null;
        loginStarting = false;
        loginError = null;
    }

    private void startGoogleLogin() {
        if (loginStarting || deviceStart != null || google.isLoggedIn()) return;
        loginError = null;
        loginStarting = true;
        final int seq = ++loginSeq;
        invalidate();
        io.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final GoogleAuth.DeviceStart d = google.startDeviceFlow();
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            if (destroyed || seq != loginSeq || screen != SC_LOGIN) return;
                            loginStarting = false;
                            deviceStart = d;
                            loginDeadline = System.currentTimeMillis() + d.expiresIn * 1000L;
                            invalidate();
                            schedulePoll(seq, d.interval * 1000L);
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            if (destroyed || seq != loginSeq || screen != SC_LOGIN) return;
                            loginStarting = false;
                            loginError = e.getMessage() == null ? I18n.t("无法开始 Google 登录", "Couldn't start Google sign-in") : e.getMessage();
                            invalidate();
                        }
                    });
                }
            }
        });
    }

    private void schedulePoll(final int seq, long delayMs) {
        if (pollRunnable != null) ui.removeCallbacks(pollRunnable);
        pollRunnable = new Runnable() {
            @Override
            public void run() {
                pollGoogleLogin(seq);
            }
        };
        ui.postDelayed(pollRunnable, Math.max(1000L, delayMs));
    }

    private void pollGoogleLogin(final int seq) {
        if (destroyed || seq != loginSeq || screen != SC_LOGIN || deviceStart == null) return;
        final String deviceCode = deviceStart.deviceCode;
        final int interval = deviceStart.interval;
        io.execute(new Runnable() {
            @Override
            public void run() {
                final GoogleAuth.PollResult r = google.pollDevice(deviceCode);
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed || seq != loginSeq || screen != SC_LOGIN) return;
                        if (r.state == GoogleAuth.PollResult.SUCCESS) {
                            deviceStart = null;
                            loginError = null;
                            if (pollRunnable != null) {
                                ui.removeCallbacks(pollRunnable);
                                pollRunnable = null;
                            }
                            String name = google.accountName();
                            activity.toast(I18n.t("已登录：", "Signed in: ") + (name.length() > 0 ? name : I18n.t("Google 账号", "Google Account")));
                            if (homeChip == 0) loadHome(0);
                            invalidate();
                            return;
                        }
                        if (r.state == GoogleAuth.PollResult.ERROR) {
                            deviceStart = null;
                            loginError = r.error;
                            if (pollRunnable != null) {
                                ui.removeCallbacks(pollRunnable);
                                pollRunnable = null;
                            }
                            invalidate();
                            return;
                        }
                        if (System.currentTimeMillis() > loginDeadline) {
                            deviceStart = null;
                            loginError = I18n.t("验证码已过期，请重新获取", "Code expired. Get a new code.");
                            invalidate();
                            return;
                        }
                        int next = interval + (r.slowDown ? 5 : 0);
                        if (deviceStart != null && r.slowDown) deviceStart.interval = next;
                        schedulePoll(seq, next * 1000L);
                    }
                });
            }
        });
    }

    private void logoutGoogle() {
        if (logoutBusy) return;
        logoutBusy = true;
        cancelLoginFlow();
        invalidate();
        io.execute(new Runnable() {
            @Override
            public void run() {
                google.logout();
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        logoutBusy = false;
                        if (destroyed) return;
                        activity.toast(I18n.t("已退出 Google 账号", "Signed out of your Google Account"));
                        if (homeChip == 0) loadHome(0);
                        invalidate();
                    }
                });
            }
        });
    }

    private boolean historyHeroActive() {
        if (homeChip != 0) return false;
        List<Video> h = prefs.getHistory();
        return !h.isEmpty() && !homeVideos.isEmpty() && h.get(0).id != null && !h.get(0).id.equals("");
    }

    private Video homeHero() {
        if (homeVideos.isEmpty()) return null;
        if (historyHeroActive()) {
            List<Video> h = prefs.getHistory();
            if (!h.isEmpty()) return h.get(0);
        }
        return homeVideos.get(0);
    }

    private ArrayList<Video> homeRows() {
        ArrayList<Video> out = new ArrayList<>();
        Video hero = homeHero();
        for (Video v : homeVideos) {
            if (hero != null && v.id.equals(hero.id)) continue;
            out.add(v);
        }
        return out;
    }

    private ArrayList<Video> homeFeed() {
        ArrayList<Video> feed = new ArrayList<>();
        Video hero = homeHero();
        if (hero != null) feed.add(hero);
        feed.addAll(homeRows());
        return feed;
    }

    private void drawHome(Canvas c) {
        drawHomeTopbar(c);
        c.save();
        c.clipRect(0, CONTENT_TOP, 320, 360);
        c.translate(0, -scrollY);
        if (homeLoading) {
            drawSkeletonHome(c);
            maxScroll = 0;
            c.restore();
            return;
        }
        if (homeError != null) {
            float top = HOME_CARD_TOP;
            rr(c, 16, top, 304, top + HOME_COVER_H, 22, SURFACE);
            drawText(c, I18n.t("加载失败", "Couldn't load"), 160, top + 48, 20, 650, TEXT, 1, false);
            drawParagraph(c, homeError == null ? "" : homeError, 38, top + 88, 14, 400, TEXT2, 244, 24, 2);
            drawText(c, I18n.t("轻点重试", "Tap to retry"), 160, top + 168, 15, 650, PRIMARY, 1, false);
            maxScroll = 0;
            c.restore();
            return;
        }
        ArrayList<Video> feed = homeFeed();
        boolean historyFirst = historyHeroActive();
        float visibleTop = scrollY + CONTENT_TOP - 40f;
        float visibleBottom = scrollY + 400f;
        for (int i = 0; i < feed.size(); i++) {
            float y = HOME_CARD_TOP + i * HOME_CARD_PITCH;
            if (y + HOME_CARD_PITCH < visibleTop || y > visibleBottom) continue;
            drawHomeCard(c, feed.get(i), i, y, i == 0 && historyFirst);
        }
        if (feed.isEmpty()) {
            drawEmpty(c, I18n.t("暂无推荐视频", "No recommendations"), I18n.t("轻点左上角搜索，或稍后再试。", "Tap Search at the top left or try again later."));
        }
        float contentBottom = feed.isEmpty() ? 360f : HOME_CARD_TOP + (feed.size() - 1) * HOME_CARD_PITCH + 280f;
        maxScroll = Math.max(0, (int) (contentBottom - 360 + 16));
        if (scrollY > maxScroll) scrollY = maxScroll;
        c.restore();
    }

    // ------------------------------------------------------------------ BROWSE
    private void drawBrowse(Canvas c) {
        drawTopbar(c, I18n.t("浏览", "Browse"), true, null, 0, 0);
        c.save();
        c.clipRect(0, CONTENT_TOP, 320, 360);
        c.translate(0, -scrollY);
        // Apple-Watch-style menu: one huge row per action, three visible at a time.
        String[] iconsN = {"search", "recommend", "whatshot", "subscriptions", "thumb_up", "history", "watch_later", "settings", "person"};
        String[] labels = {I18n.t("搜索", "Search"), I18n.t("推荐", "For you"), I18n.t("热门", "Popular"), I18n.t("订阅", "Subscriptions"), I18n.t("喜欢", "Liked"), I18n.t("历史", "History"), I18n.t("稍后看", "Watch later"), I18n.t("设置", "Settings"), google.isLoggedIn() ? I18n.t("账号", "Account") : I18n.t("登录", "Sign in")};
        for (int i = 0; i < labels.length; i++) {
            float y = 92 + i * 90;
            if (y + 90 < scrollY + CONTENT_TOP - 10 || y > scrollY + 370) continue;
            rr(c, 16, y, 304, y + 80, 22, i == 0 ? 0xFF1F242C : SURFACE);
            circle(c, 56, y + 40, 24, i == 0 ? PRIMARY : SURFACE2);
            icon(c, iconsN[i], 56, y + 40.5f, 25, i == 0 ? ON_PRIMARY : PRIMARY_HI);
            drawText(c, labels[i], 96, y + 24, 20, 650, TEXT, 0, false);
            icon(c, "chevron_right", 280, y + 40, 24, TEXT3);
        }
        maxScroll = Math.max(0, 92 + labels.length * 90 - 360 + 16);
        if (scrollY > maxScroll) scrollY = maxScroll;
        c.restore();
    }

    private void openSearch(int returnScreen) {
        searchReturn = returnScreen;
        setScreen(SC_SEARCH);
    }

    private void drawSearch(Canvas c) {
        drawTopbar(c, I18n.t("搜索", "Search"), true, "mic", PRIMARY, ON_PRIMARY);
        rr(c, 16, 96, 304, 154, 29, SURFACE);
        icon(c, "keyboard", 46, 125, 24, TEXT2);
        drawText(c, I18n.t("输入关键词", "Enter keywords"), 70, 113, 17, 500, TEXT2, 0, false);
        drawText(c, I18n.t("最近", "Recent"), 16, 174, 13, 650, TEXT3, 0, false);
        List<String> recent = prefs.getRecentSearches();
        if (recent.isEmpty()) {
            drawText(c, I18n.t("还没有搜索记录", "No recent searches yet"), 16, 208, 14, 400, TEXT2, 0, false);
        } else {
            for (int i = 0; i < Math.min(3, recent.size()); i++) {
                float y = 200 + i * 54;
                rr(c, 16, y, 304, y + 48, 16, SURFACE2);
                icon(c, "history", 42, y + 24, 20, TEXT2);
                drawText(c, fit(recent.get(i), 16, 600, 204), 60, y + 12, 16, 600, TEXT, 0, false);
                icon(c, "chevron_right", 282, y + 24, 20, TEXT3);
            }
        }
    }

    public void submitSearch(String q) {
        if (q == null) return;
        q = q.trim();
        if (q.length() == 0) return;
        query = q;
        prefs.addRecentSearch(q);
        resultsLoading = true;
        resultsError = null;
        results.clear();
        scrollY = 0;
        ++resultsSeq;
        final int seq = resultsSeq;
        setScreen(SC_RESULTS);
        invalidate();
        activity.toast(I18n.t("正在搜索：", "Searching: ") + q);
        io.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<Video> data = Backend.search(query);
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            if (destroyed || seq != resultsSeq) return;
                            resultsLoading = false;
                            results.clear();
                            results.addAll(data);
                            prefetch(results);
                            invalidate();
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            if (destroyed || seq != resultsSeq) return;
                            resultsLoading = false;
                            resultsError = e.getMessage() == null ? I18n.t("搜索失败", "Search failed") : e.getMessage();
                            invalidate();
                        }
                    });
                }
            }
        });
    }

    private void drawResults(Canvas c) {
        drawTopbar(c, fit("“" + query + "”", 23, 650, 212), true, null, 0, 0);
        c.save();
        c.clipRect(0, CONTENT_TOP, 320, 360);
        c.translate(0, -scrollY);
        if (resultsLoading) {
            drawText(c, I18n.t("正在搜索…", "Searching…"), 160, 166, 17, 500, TEXT2, 1, false);
            maxScroll = 0;
        } else if (resultsError != null) {
            drawText(c, I18n.t("搜索失败", "Search failed"), 160, 136, 20, 650, TEXT, 1, false);
            drawParagraph(c, resultsError, 46, 176, 14, 400, TEXT2, 228, 24, 2);
            drawText(c, I18n.t("轻点重试", "Tap to retry"), 160, 250, 15, 650, PRIMARY, 1, false);
            maxScroll = 0;
        } else if (results.isEmpty()) {
            drawText(c, I18n.t("没有找到相关视频", "No matching videos found"), 160, 166, 17, 600, TEXT2, 1, false);
            maxScroll = 0;
        } else {
            for (int i = 0; i < results.size(); i++) {
                float y = HOME_CARD_TOP + i * HOME_CARD_PITCH;
                if (y + HOME_CARD_PITCH < scrollY + CONTENT_TOP - 20 || y > scrollY + 380) continue;
                drawHomeCard(c, results.get(i), i, y, false);
            }
            maxScroll = Math.max(0, (int) (HOME_CARD_TOP + (results.size() - 1) * HOME_CARD_PITCH + 280f) - 360 + 16);
            if (scrollY > maxScroll) scrollY = maxScroll;
        }
        c.restore();
    }

    // ------------------------------------------------------------------ LISTS
    private void openList(int kind) {
        listKind = kind;
        setScreen(SC_LIST);
    }

    private void reloadList() {
        listVideos.clear();
        listLoading = false;
        listError = null;
        ++listSeq;
        scrollY = 0;
        if (listKind == 1) {
            listVideos.addAll(prefs.getWatchLater());
            if (!listVideos.isEmpty()) prefetch(listVideos);
            return;
        }
        if (listKind == 2) {
            listVideos.addAll(prefs.getHistory());
            if (!listVideos.isEmpty()) prefetch(listVideos);
            return;
        }
        if (listKind == 4 || listKind == 5) {
            if (!google.isLoggedIn()) {
                listError = I18n.t("请先登录 Google 账号", "Sign in with your Google Account first");
                return;
            }
            final int kind = listKind;
            final int seq = listSeq;
            listLoading = true;
            invalidate();
            io.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        final List<Video> data = kind == 4 ? google.fetchSubscriptionFeed() : google.fetchLiked();
                        ui.post(new Runnable() {
                            @Override
                            public void run() {
                                if (destroyed || seq != listSeq || screen != SC_LIST || listKind != kind) return;
                                listLoading = false;
                                listVideos.clear();
                                listVideos.addAll(data);
                                prefetch(listVideos);
                                invalidate();
                            }
                        });
                    } catch (final Exception e) {
                        ui.post(new Runnable() {
                            @Override
                            public void run() {
                                if (destroyed || seq != listSeq || screen != SC_LIST || listKind != kind) return;
                                listLoading = false;
                                listError = e.getMessage() == null ? I18n.t("加载失败", "Couldn't load") : e.getMessage();
                                invalidate();
                            }
                        });
                    }
                }
            });
        }
    }

    private String listTitle() {
        switch (listKind) {
            case 0: return I18n.t("订阅", "Subscriptions");
            case 1: return I18n.t("稍后看", "Watch later");
            case 2: return I18n.t("历史", "History");
            case 4: return I18n.t("订阅", "Subscriptions");
            case 5: return I18n.t("喜欢", "Liked");
            default: return I18n.t("下载", "Downloads");
        }
    }

    private void drawList(Canvas c) {
        drawTopbar(c, listTitle(), true, null, 0, 0);
        c.save();
        c.clipRect(0, CONTENT_TOP, 320, 360);
        c.translate(0, -scrollY);
        if (listKind == 4 || listKind == 5) {
            if (listLoading) {
                drawText(c, I18n.t("正在加载…", "Loading…"), 160, 168, 17, 500, TEXT2, 1, false);
                maxScroll = 0;
            } else if (listError != null) {
                drawText(c, I18n.t("加载失败", "Couldn't load"), 160, 146, 20, 650, TEXT, 1, false);
                drawParagraph(c, listError, 46, 186, 14, 400, TEXT2, 228, 24, 2);
                drawText(c, I18n.t("轻点重试", "Tap to retry"), 160, 262, 15, 650, PRIMARY, 1, false);
                maxScroll = 0;
            } else if (listVideos.isEmpty()) {
                drawEmpty(c, listKind == 4 ? I18n.t("订阅暂无更新", "No new videos yet") : I18n.t("还没有喜欢的视频", "No liked videos yet"),
                        listKind == 4 ? I18n.t("订阅的频道最近没有新视频。\n过一会儿再来看看。", "Your subscribed channels have no new videos.\nCheck back later.")
                                : I18n.t("点过“喜欢”的视频\n会出现在这里。", "Videos you like\nwill appear here."));
                maxScroll = 0;
            } else {
                for (int i = 0; i < listVideos.size(); i++) {
                    float y = HOME_CARD_TOP + i * HOME_CARD_PITCH;
                    if (y + HOME_CARD_PITCH < scrollY + CONTENT_TOP - 20 || y > scrollY + 380) continue;
                    drawHomeCard(c, listVideos.get(i), i, y, false);
                }
                maxScroll = Math.max(0, (int) (HOME_CARD_TOP + (listVideos.size() - 1) * HOME_CARD_PITCH + 280f) - 360 + 16);
                if (scrollY > maxScroll) scrollY = maxScroll;
            }
        } else if (listKind == 0) {
            drawEmpty(c, I18n.t("还没有订阅", "No subscriptions yet"), I18n.t("当前为游客模式。登录同步订阅将在后续版本开放，先用搜索找到喜欢的频道吧。", "Guest mode. Subscription sync is coming in a future version. Use Search to find channels you like."));
            maxScroll = 0;
        } else if (listKind == 3) {
            drawEmpty(c, I18n.t("离线下载", "Offline downloads"), I18n.t("离线缓存将在后续版本开放。当前可以在 Wi-Fi 下在线播放。", "Offline downloads are coming in a future version. For now, stream over Wi-Fi."));
            maxScroll = 0;
        } else if (listVideos.isEmpty()) {
            drawEmpty(c, listKind == 1 ? I18n.t("还没有稍后看的视频", "Watch later is empty") : I18n.t("还没有观看记录", "No watch history yet"),
                    listKind == 1 ? I18n.t("在视频详情页点「稍后看」，\n收藏的视频会出现在这里。", "Tap “Watch later” on a video\nand saved videos will show up here.")
                            : I18n.t("播放任意视频后，\n这里会出现观看历史。", "Play any video and\nyour watch history will appear here."));
            maxScroll = 0;
        } else {
            for (int i = 0; i < listVideos.size(); i++) {
                float y = HOME_CARD_TOP + i * HOME_CARD_PITCH;
                if (y + HOME_CARD_PITCH < scrollY + CONTENT_TOP - 20 || y > scrollY + 380) continue;
                drawHomeCard(c, listVideos.get(i), i, y, false);
            }
            maxScroll = Math.max(0, (int) (HOME_CARD_TOP + (listVideos.size() - 1) * HOME_CARD_PITCH + 280f) - 360 + 16);
            if (scrollY > maxScroll) scrollY = maxScroll;
        }
        c.restore();
    }

    // ------------------------------------------------------------------ PLAYER / AUDIO
    private boolean playerChromeVisible() {
        PlaybackState p = activity.playback;
        return playerControlsVisible || p == null || !p.infoLoaded || p.error;
    }

    /** Translucent top/bottom scrims keep overlay controls legible on bright video. */
    private void drawPlayerScrim(Canvas c) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0f, 0f, 0f, 120f,
                new int[]{0xE6000000, 0x00000000}, null, Shader.TileMode.CLAMP));
        c.drawRect(0f, 0f, 320f, 120f, p);
        p.setShader(new LinearGradient(0f, 208f, 0f, 360f,
                new int[]{0x00000000, 0x99000000, 0xF5000000},
                new float[]{0f, 0.40f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0f, 208f, 320f, 360f, p);
    }

    private void drawPlayer(Canvas c) {
        PlaybackState p = activity.playback;
        if (p == null || p.video == null) {
            drawTopbar(c, I18n.t("播放", "Play"), true, null, 0, 0);
            drawEmpty(c, I18n.t("没有正在播放的视频", "Nothing is playing"), I18n.t("返回首页挑一个视频开始播放。", "Go back to Home and pick a video to play."));
            return;
        }
        Video v = p.video;
        boolean chrome = playerChromeVisible();
        // Show the cover underlay only while fetching metadata or after an error.
        // The VideoView sits below this transparent Canvas, so the cover fills the
        // screen while it is hidden and does not show through a running video.
        if (!p.infoLoaded || p.error) {
            drawThumb(c, v, 0, 0, 0, 320, 360, 0, false);
        }
        if (p.error) {
            rr(c, 0, 0, 320, 360, 0, 0xB0000000);
        } else if (!p.infoLoaded) {
            rr(c, 0, 0, 320, 360, 0, 0x99000000);
        }
        if (chrome) drawPlayerScrim(c);
        if (chrome) {
            circleButton(c, 44, TOPBAR_Y, 33, "arrow_back", 29, SURFACE2, TEXT);
            ArrayList<String> titleLines = wrap(v.title, 17, 650, 150, 2);
            float blockH = titleLines.size() * 22f + 5f + 15.5f;
            float ty = TOPBAR_Y - blockH / 2f;
            for (String line : titleLines) {
                drawText(c, line, 84, ty, 17, 650, TEXT, 0, false);
                ty += 22f;
            }
            drawText(c, fit(v.author, 12.5f, 400, 150), 84, ty + 3.5f, 12.5f, 400, TEXT2, 0, false);
            circleButton(c, 276, TOPBAR_Y, 33, "headphones", 29, PRIMARY_CONTAINER, PRIMARY_HI);
        }
        if (p.error) {
            drawText(c, I18n.t("播放失败", "Playback failed"), 160, 126, 22, 650, WHITE, 1, false);
            ArrayList<String> ls = wrap(p.errorMsg == null ? "" : p.errorMsg, 14.5f, 400, 260, 2);
            float y = 166;
            for (String line : ls) {
                drawText(c, line, 160, y, 14.5f, 400, 0xFFE6E8ED, 1, false);
                y += 23;
            }
            drawText(c, I18n.t("轻点画面重试", "Tap the screen to retry"), 160, 228, 14, 650, PRIMARY_HI, 1, false);
        } else if (!p.infoLoaded) {
            drawText(c, I18n.t("正在准备播放…", "Preparing playback…"), 160, 160, 18, 500, WHITE, 1, false);
        }
        if (chrome) {
            long dur = p.durationMs > 0 ? p.durationMs : (v.lengthSeconds > 0 ? v.lengthSeconds * 1000L : 0L);
            long pos = p.positionMs;
            float pct = dur > 0 ? (pos / (float) dur) : 0f;
            drawProgress(c, 16, 304, 260, pct, 4, pct > 0);
            drawText(c, Video.formatDuration((int) (pos / 1000L)), 16, 272, 13.5f, 500, TEXT2, 0, false);
            drawText(c, Video.formatDuration((int) (dur / 1000L)), 304, 272, 13.5f, 500, TEXT2, 2, false);
            circleButton(c, 76, 317, 33, "replay_10", 28, SURFACE2, TEXT);
            circleButton(c, 244, 317, 33, "forward_10", 28, SURFACE2, TEXT);
            String playIcon = p.error ? "refresh" : (p.playing ? "pause" : "play_arrow");
            circleButton(c, 160, 317, 40, playIcon, 33, PRIMARY, ON_PRIMARY);
        }
    }

    private float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    /** Apple Music-like audio page: normal card with controls, or a big cover with no chrome. */
    private void toggleAudioExpand() {
        audioExpanded = !audioExpanded;
        if (audioExpandAnim != null) {
            audioExpandAnim.cancel();
            audioExpandAnim = null;
        }
        final ValueAnimator anim = ValueAnimator.ofFloat(audioExpandT, audioExpanded ? 1f : 0f);
        audioExpandAnim = anim;
        anim.setDuration(230);
        anim.setInterpolator(transitionInterpolator);
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                audioExpandT = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                if (audioExpandAnim == anim) audioExpandAnim = null;
            }
        });
        anim.start();
        invalidate();
    }

    private void drawAudio(Canvas c) {
        Bitmap bg = images.getAsset("audio_bg.jpg");
        if (bg != null) drawBitmapCover(c, bg, 0, 0, 320, 360, 0);
        else c.drawColor(BG);
        PlaybackState p = activity.playback;
        Video v = p != null ? p.video : null;
        if (v == null) {
            circleButton(c, 44, TOPBAR_Y, 30, "arrow_back", 26, 0x33FFFFFF, WHITE);
            circleButton(c, 276, TOPBAR_Y, 30, "more_horiz", 26, 0x33FFFFFF, WHITE);
            drawEmpty(c, I18n.t("还没有正在收听的视频", "No audio playing"), I18n.t("从首页选一个视频，然后点耳机按钮切换到音频模式。", "Pick a video from Home, then tap the headphones button to switch to audio mode."));
            return;
        }
        float t = Math.max(0f, Math.min(1f, audioExpandT));
        float cl = lerp(AUD_COVER_L, AUD_BIG_L, t);
        float ct = lerp(AUD_COVER_T, AUD_BIG_T, t);
        float cr = lerp(AUD_COVER_R, AUD_BIG_R, t);
        float cb = lerp(AUD_COVER_B, AUD_BIG_B, t);
        float rad = lerp(24f, 30f, t);
        Bitmap cover = thumbFor(v, 0);
        if (cover != null) {
            drawBitmapCover(c, cover, cl, ct, cr, cb, rad);
        } else {
            drawThumb(c, v, 0, cl, ct, cr, cb, rad, false);
        }
        // Title and artist move down while the cover grows.
        float titleY = lerp(212f, 272f, t);
        float authorY = lerp(246f, 302f, t);
        drawText(c, fit(v.title, 17, 650, 282), 160, titleY, 17, 650, TEXT, 1, true, 0, 1.2f);
        String sub = p.error ? I18n.t("播放失败", "Playback failed") : (p.infoLoading ? I18n.t("正在准备音频…", "Preparing audio…") : v.author);
        drawText(c, fit(sub, 12, 400, 282), 160, authorY, 12, 400, 0xFFD2D7E0, 1, true, 0, 1.2f);

        if (t < 0.995f) {
            int save = c.saveLayerAlpha(0f, 0f, 320f, 360f, Math.round(255f * (1f - t)), Canvas.ALL_SAVE_FLAG);
            circleButton(c, 44, TOPBAR_Y, 30, "arrow_back", 26, 0x33FFFFFF, WHITE);
            circleButton(c, 276, TOPBAR_Y, 30, "more_horiz", 26, 0x33FFFFFF, WHITE);

            long dur = p.durationMs > 0 ? p.durationMs : (v.lengthSeconds > 0 ? v.lengthSeconds * 1000L : 0L);
            long pos = p.positionMs;
            float pct = dur > 0 ? Math.max(0f, Math.min(1f, pos / (float) dur)) : 0f;
            // The progress bar is now the ring around the play/pause button.
            Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(3.5f);
            ring.setStrokeCap(Paint.Cap.ROUND);
            ring.setColor(0x45FFFFFF);
            c.drawCircle(160, AUD_CTRL_Y, 38f, ring);
            if (pct > 0.002f) {
                ring.setColor(p.error ? 0xFFFF5A5F : WHITE);
                c.drawArc(new RectF(122f, AUD_CTRL_Y - 38f, 198f, AUD_CTRL_Y + 38f),
                        -90f, Math.min(359.9f, 360f * pct), false, ring);
            }
            circleButton(c, 84, AUD_CTRL_Y, 28, "skip_previous", 24, 0x2AFFFFFF, WHITE);
            circleButton(c, 236, AUD_CTRL_Y, 28, "skip_next", 24, 0x2AFFFFFF, WHITE);
            circle(c, 160, AUD_CTRL_Y, 31, 0x2EFFFFFF);
            String playIcon = p.error ? "refresh" : (p.playing ? "pause" : "play_arrow");
            icon(c, playIcon, 160, AUD_CTRL_Y + 0.5f, 30, WHITE);
            c.restoreToCount(save);
        }
    }

    // ------------------------------------------------------------------ DETAILS
    private Video detailVideo() {
        return activity.playback != null ? activity.playback.video : null;
    }

    private ArrayList<Video> nextVideosForDetails() {
        LinkedHashMap<String, Video> map = new LinkedHashMap<>();
        Video cur = detailVideo();
        for (Video v : homeVideos) if (cur == null || !v.id.equals(cur.id)) map.put(v.id, v);
        for (Video v : results) if (cur == null || !v.id.equals(cur.id)) map.put(v.id, v);
        if (map.isEmpty()) for (Video v : prefs.getHistory()) if (cur == null || !v.id.equals(cur.id)) map.put(v.id, v);
        return new ArrayList<>(map.values());
    }

    private int indexOfVideo(List<Video> list, String id) {
        if (list == null || id == null) return -1;
        for (int i = 0; i < list.size(); i++) {
            Video v = list.get(i);
            if (v != null && id.equals(v.id)) return i;
        }
        return -1;
    }

    private boolean containsVideo(List<Video> list, String id) {
        return indexOfVideo(list, id) >= 0;
    }

    /** Best playlist around the current track if activeQueue has gone stale. */
    private ArrayList<Video> queueAround(Video current) {
        if (current == null || current.id == null) return new ArrayList<>();
        if (containsVideo(activeQueue, current.id)) return activeQueue;
        if (containsVideo(results, current.id)) return new ArrayList<>(results);
        if (containsVideo(listVideos, current.id)) return new ArrayList<>(listVideos);
        ArrayList<Video> home = homeFeed();
        if (containsVideo(home, current.id)) return home;
        List<Video> history = prefs.getHistory();
        if (containsVideo(history, current.id)) return new ArrayList<>(history);
        return home;
    }

    /** Next track in the queue the current playback started from. */
    public Video nextAfter(Video current) {
        if (current == null) return null;
        ArrayList<Video> q = queueAround(current);
        int idx = indexOfVideo(q, current.id);
        if (idx >= 0 && idx + 1 < q.size()) return q.get(idx + 1);
        return null;
    }

    /** Previous track in the queue the current playback started from. */
    public Video previousBefore(Video current) {
        if (current == null) return null;
        ArrayList<Video> q = queueAround(current);
        int idx = indexOfVideo(q, current.id);
        if (idx > 0) return q.get(idx - 1);
        return null;
    }

    // Details is a three-page horizontal pager: 0 channel, 1 comments, 2 up-next.
    private void drawDetails(Canvas c) {
        Video v = detailVideo();
        String[] titles = {I18n.t("频道", "Channel"), I18n.t("评论", "Comments"), I18n.t("接下来", "Up next")};
        int page = Math.max(0, Math.min(2, detailsPage));
        drawTopbar(c, titles[page], true, "share", SURFACE2, TEXT);
        if (v == null) {
            drawEmpty(c, I18n.t("没有可显示的详情", "No details to show"), I18n.t("先从播放器进入详情。", "Open details from the player first."));
            return;
        }
        c.save();
        c.clipRect(0, 96, 320, 360);
        // Interactive pager: both the current and adjacent pages follow the
        // finger. The neighbour is drawn first so the current page stays on top.
        int other = -1;
        if (detailsDragDx < -0.01f && page < 2) other = page + 1;
        else if (detailsDragDx > 0.01f && page > 0) other = page - 1;
        if (other >= 0) {
            int savedScroll = scrollY;
            int savedMax = maxScroll;
            scrollY = 0;
            c.save();
            c.translate(detailsDragDx + (other > page ? 320f : -320f), 0f);
            drawDetailsPage(c, other, v);
            c.restore();
            scrollY = savedScroll;
            maxScroll = savedMax;
        }
        c.save();
        c.translate(detailsDragDx, -scrollY);
        drawDetailsPage(c, page, v);
        c.restore();
        c.restore();
        drawDetailsDots(c);
    }

    private void drawDetailsPage(Canvas c, int p, Video v) {
        if (p == 0) drawDetailsChannel(c, v);
        else if (p == 1) drawDetailsComments(c);
        else drawDetailsNext(c);
    }

    private void drawDetailsDots(Canvas c) {
        float y = 86f;
        for (int i = 0; i < 3; i++) {
            float cx = 160f + (i - 1) * 18f;
            if (i == detailsPage) rr(c, cx - 8, y - 3, cx + 8, y + 3, 3, PRIMARY);
            else circle(c, cx, y, 3.2f, 0xFF3A3F48);
        }
    }

    private void drawCircleBitmap(Canvas c, Bitmap bmp, float cx, float cy, float r) {
        if (bmp == null) return;
        c.save();
        Path p = new Path();
        p.addCircle(cx, cy, r, Path.Direction.CW);
        c.clipPath(p);
        int bw = bmp.getWidth(), bh = bmp.getHeight();
        float s = Math.min(bw, bh);
        Rect src = new Rect((int) ((bw - s) / 2f), (int) ((bh - s) / 2f), (int) ((bw + s) / 2f), (int) ((bh + s) / 2f));
        c.drawBitmap(bmp, src, new RectF(cx - r, cy - r, cx + r, cy + r), bitmapPaint);
        c.restore();
    }

    private void drawDetailsChannel(Canvas c, Video v) {
        // Spacious, vertically scrollable channel page: 108px avatar left,
        // name + count + subscribe capsule right, then four 60px capsules.
        Bitmap av = null;
        if (v.authorAvatar != null && v.authorAvatar.length() > 0) {
            av = images.getCached(v.authorAvatar);
            if (av == null) images.load(v.authorAvatar, redraw);
        }
        float cx = 68f, cy = 154f, r = 54f;
        if (av != null) {
            drawCircleBitmap(c, av, cx, cy, r);
        } else {
            circle(c, cx, cy, r, BLUE_CONTAINER);
            String ini = v.author.length() > 0 ? v.author.substring(0, 1).toUpperCase(Locale.getDefault()) : "?";
            drawText(c, ini, cx, cy - 22, 34, 700, BLUE, 1, false);
        }
        drawText(c, fit(v.author, 19, 650, 172), 132, 104, 19, 650, TEXT, 0, false);
        String subs;
        if (v.subCount >= 0) subs = formatViews(v.subCount) + I18n.t(" 位订阅者", " subscribers");
        else if (activity.channelStatsLoading) subs = I18n.t("正在加载订阅人数…", "Loading subscribers…");
        else subs = I18n.t("订阅人数暂时不可用", "Subscribers: N/A");
        drawText(c, fit(subs, 13, 400, 172), 132, 132, 13, 400, TEXT2, 0, false);
        rr(c, 132, 154, 304, 204, 25, PRIMARY);
        drawText(c, I18n.t("订阅", "Subscribe"), 218, 167, 19, 650, ON_PRIMARY, 1, false);

        // Four large full-width capsules; the page scrolls vertically because
        // this spacious layout is taller than one 264px viewport.
        String[] icons = {"thumb_up", "watch_later", "download", "share"};
        for (int i = 0; i < 4; i++) {
            float top = 228f + i * 76f;
            boolean active = (i == 0 && detailsLiked) || (i == 1 && prefs.isWatchLater(v.id));
            rr(c, 16, top, 304, top + 60, 30, SURFACE);
            circle(c, 50, top + 30, 18, active ? 0xFF3A2A25 : 0xFF272B32);
            icon(c, icons[i], 50, top + 30.5f, 24, active ? PRIMARY_HI : TEXT);
            String label = i == 0 ? (detailsLiked ? I18n.t("已喜欢", "Liked") : I18n.t("喜欢", "Like")) : i == 1 ? (prefs.isWatchLater(v.id) ? I18n.t("已保存", "Saved") : I18n.t("稍后看", "Watch later")) : i == 2 ? I18n.t("下载", "Download") : I18n.t("分享", "Share");
            drawText(c, label, 84, top + 17, 20, 650, active ? PRIMARY_HI : TEXT, 0, false);
        }
        maxScroll = Math.max(0, (int) (228f + 3 * 76f + 60f) - 360 + 16);
        if (scrollY > maxScroll) scrollY = maxScroll;
    }

    private static class CommentRow {
        CommentItem item;
        String key;
        ArrayList<String> lines;
        float y;
        float h;
    }

    private String commentKey(CommentItem ci) {
        return (ci.author == null ? "" : ci.author) + "\u0000" + (ci.content == null ? "" : ci.content);
    }

    /**
     * One layout used by both drawing and hit-testing. Collapsed rows wrap to
     * six lines (wrap() adds the ellipsis); tapping a row swaps to the full
     * wrap in the cached layout, so long comments can be read in place.
     */
    private ArrayList<CommentRow> layoutCommentRows() {
        ArrayList<CommentRow> rows = new ArrayList<>();
        if (activity.comments == null || activity.comments.isEmpty()) return rows;
        int count = Math.min(activity.comments.size(), 12);
        float y = 98f;
        for (int i = 0; i < count; i++) {
            CommentItem ci = activity.comments.get(i);
            String content = ci.content == null ? "" : ci.content.trim();
            String key = commentKey(ci);
            boolean expanded = expandedComments.contains(key);
            ArrayList<String> lines = expanded
                    ? wrapCached("cmtfull|" + content.hashCode() + "|" + content.length(), content, 21.5f, 600, 280f, 1000)
                    : wrapCached("cmt3|" + content.hashCode() + "|" + content.length(), content, 21.5f, 600, 280f, 6);
            CommentRow row = new CommentRow();
            row.item = ci;
            row.key = key;
            row.lines = lines;
            row.y = y;
            row.h = 136f + lines.size() * 33f;
            rows.add(row);
            y += row.h;
        }
        return rows;
    }

    private void drawDetailsComments(Canvas c) {
        if (activity.commentsLoading && (activity.comments == null || activity.comments.isEmpty())) {
            drawText(c, I18n.t("正在加载评论…", "Loading comments…"), 160, 152, 20, 500, TEXT2, 1, false);
            maxScroll = 0;
            return;
        }
        if (activity.commentsUnavailable && (activity.comments == null || activity.comments.isEmpty())) {
            drawText(c, I18n.t("评论不可用", "Comments unavailable"), 160, 140, 23, 650, TEXT, 1, false);
            ArrayList<String> lines = wrapCached("cmtunavail|" + I18n.isEnglish(),
                    I18n.t("该视频已关闭评论，或评论暂时不可用。", "Comments are turned off for this video, or not available right now."),
                    16.5f, 500, 250f, 3);
            float ty = 184f;
            for (String line : lines) {
                drawText(c, line, 160, ty, 16.5f, 500, TEXT2, 1, false);
                ty += 22f;
            }
            maxScroll = 0;
            return;
        }
        if (activity.commentsError != null && (activity.comments == null || activity.comments.isEmpty())) {
            drawText(c, I18n.t("评论加载失败", "Can't load comments"), 160, 142, 23, 650, TEXT, 1, false);
            drawText(c, I18n.t("轻点重试", "Tap to retry"), 160, 190, 16.5f, 650, PRIMARY, 1, false);
            maxScroll = 0;
            return;
        }
        if (activity.comments == null || activity.comments.isEmpty()) {
            drawText(c, I18n.t("还没有评论", "No comments yet"), 160, 166, 21, 550, TEXT2, 1, false);
            maxScroll = 0;
            return;
        }
        /*
         * Big, phone-style comment layout on the 320px Canvas:
         *   avatar + author/time, then a full-width large body, a reaction row
         *   and a hairline divider. The old layout pinned the body to the right
         *   of the avatar at 17px, which was too small to read on a watch.
         */
        ArrayList<CommentRow> rows = layoutCommentRows();
        final int count = rows.size();
        for (int i = 0; i < count; i++) {
            CommentRow row = rows.get(i);
            float y = row.y;
            if (y + row.h < scrollY + 96f - 24f || y > scrollY + 380f) continue;
            CommentItem ci = row.item;
            ArrayList<String> lines = row.lines;
            Bitmap av = null;
            if (ci.avatarUrl != null && ci.avatarUrl.length() > 0) {
                av = images.getCached(ci.avatarUrl);
                if (av == null) images.load(ci.avatarUrl, redraw);
            }
            if (av != null) {
                drawCircleBitmap(c, av, 44, y + 30, 29);
            } else {
                circle(c, 44, y + 30, 29, 0xFF243750);
                String name = ci.author == null ? "" : ci.author.trim();
                if (name.startsWith("@")) name = name.substring(1);
                String ini = name.length() > 0 ? name.substring(0, 1).toUpperCase(Locale.getDefault()) : "?";
                drawText(c, ini, 44, textCenterTop(y + 30f, 23f), 23, 650, BLUE, 1, false);
            }
            String author = ci.author == null ? "" : ci.author.trim();
            if (author.length() == 0) author = "?";
            drawText(c, fit(author, 21, 650, 214), 86, textCenterTop(y + 18f, 21f), 21, 650, TEXT, 0, false);
            String meta = ci.publishedText == null ? "" : ci.publishedText.trim();
            if (meta.length() > 0) {
                drawText(c, fit(meta, 14, 450, 214), 86, textCenterTop(y + 46f, 14f), 14, 450, TEXT2, 0, false);
            }
            float ly = y + 70f;
            for (String line : lines) {
                drawText(c, line, 20, ly, 21.5f, 600, TEXT, 0, false);
                ly += 33f;
            }
            float actionY = ly + 20f;
            icon(c, "thumb_up", 36, actionY, 24, TEXT3);
            drawText(c, formatViews(ci.likeCount), 54, textCenterTop(actionY, 17f), 17, 550, TEXT2, 0, false);
            float dividerY = actionY + 28f;
            if (i < count - 1) hairline(c, 20f, dividerY, 300f, 30);
        }
        CommentRow last = rows.get(count - 1);
        maxScroll = Math.max(0, (int) (last.y + last.h) - 360 + 16);
        if (scrollY > maxScroll) scrollY = maxScroll;
    }

    private void drawDetailsNext(Canvas c) {
        ArrayList<Video> next = nextVideosForDetails();
        if (next.isEmpty()) {
            drawText(c, I18n.t("暂无接下来的视频", "Nothing up next"), 160, 132, 17, 500, TEXT2, 1, false);
            maxScroll = 0;
            return;
        }
        for (int i = 0; i < next.size(); i++) {
            float y = 96f + i * HOME_CARD_PITCH;
            if (y + HOME_CARD_PITCH < scrollY + 96 - 20 || y > scrollY + 400) continue;
            drawHomeCard(c, next.get(i), i, y, false);
        }
        maxScroll = Math.max(0, (int) (96f + (next.size() - 1) * HOME_CARD_PITCH + 280f) - 360 + 16);
        if (scrollY > maxScroll) scrollY = maxScroll;
    }

    private void cancelPagerAnim() {
        ValueAnimator a = pagerAnim;
        pagerAnim = null;
        if (a != null) {
            try {
                a.cancel();
            } catch (Throwable ignored) {
            }
        }
        pagerSnapTarget = -1;
        pagerDragging = false;
        detailsDragDx = 0f;
    }

    /** Animate the page offset to the next fixed position, then switch pages. */
    private void snapPager(float targetDx, int targetPage) {
        ValueAnimator old = pagerAnim;
        pagerAnim = null;
        if (old != null) {
            try {
                old.cancel();
            } catch (Throwable ignored) {
            }
        }
        pagerSnapTarget = targetPage;
        final ValueAnimator anim = ValueAnimator.ofFloat(detailsDragDx, targetDx);
        pagerAnim = anim;
        anim.setDuration(220);
        anim.setInterpolator(transitionInterpolator);
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                if (pagerAnim != anim) return;
                detailsDragDx = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                if (pagerAnim != anim) return;
                pagerAnim = null;
                if (pagerSnapTarget >= 0) {
                    detailsPage = pagerSnapTarget;
                    scrollY = 0;
                    maxScroll = 0;
                }
                pagerSnapTarget = -1;
                detailsDragDx = 0f;
                pagerDragging = false;
                invalidate();
            }
        });
        anim.start();
        invalidate();
    }

    private void finishPagerDrag(float xVelocity) {
        int target = detailsPage;
        boolean leftSwipe = detailsDragDx < -45f || (detailsDragDx < -10f && xVelocity < -600f);
        boolean rightSwipe = detailsDragDx > 45f || (detailsDragDx > 10f && xVelocity > 600f);
        if (leftSwipe) target = Math.min(2, detailsPage + 1);
        else if (rightSwipe) target = Math.max(0, detailsPage - 1);
        if (target != detailsPage) {
            Log.d("WTPager", "page " + detailsPage + " -> " + target
                    + " dx=" + Math.round(detailsDragDx) + " xv=" + Math.round(xVelocity));
            snapPager(target > detailsPage ? -320f : 320f, target);
        } else {
            snapPager(0f, -1);
        }
        pagerDragging = false;
    }

    private void setDetailsPage(int p) {
        if (p < 0) p = 0;
        if (p > 2) p = 2;
        cancelPagerAnim();
        if (p == detailsPage) {
            invalidate();
            return;
        }
        detailsPage = p;
        scrollY = 0;
        maxScroll = 0;
        invalidate();
    }

    private String formatViews(long n) {
        if (I18n.isEnglish()) {
            if (n >= 1000000000L) return String.format(Locale.US, "%.1fB", n / 1000000000.0);
            if (n >= 1000000L) return String.format(Locale.US, "%.1fM", n / 1000000.0);
            if (n >= 1000L) return String.format(Locale.US, "%.1fK", n / 1000.0);
            return String.valueOf(n);
        }
        if (n >= 100000000L) return String.format(Locale.US, "%.1f亿", n / 100000000.0);
        if (n >= 10000L) return String.format(Locale.US, "%.1f万", n / 10000.0);
        return String.valueOf(n);
    }

    // ------------------------------------------------------------------ SETTINGS
    /**
     * Full-page quality picker. The old compact dialog was too small to read on
     * the 320x360 display; four large cards fit on this page without scrolling.
     */
    private void drawQuality(Canvas c) {
        drawTopbar(c, I18n.t("默认画质", "Video quality"), true, null, 0, 0);
        c.save();
        c.clipRect(0, CONTENT_TOP, 320, 360);
        final String[] labels = {
                I18n.t("自动（约 360p）", "Auto (~360p)"),
                "240p", "360p", "480p"
        };
        int cur = prefs.quality();
        if (cur < 0 || cur >= labels.length) cur = 0;
        for (int i = 0; i < labels.length; i++) {
            float y = 84f + i * 70f;
            boolean selected = i == cur;
            rr(c, 16, y, 304, y + 64, 22, selected ? PRIMARY_CONTAINER : SURFACE2);
            drawText(c, labels[i], 32, textCenterTop(y + 32f, 22f), 22, 660, selected ? ON_PRIMARY_CONTAINER : TEXT, 0, false);
            if (selected) {
                circle(c, 274, y + 32, 14, PRIMARY);
                icon(c, "check", 274, y + 32, 21, ON_PRIMARY);
            } else {
                icon(c, "radio_button_unchecked", 274, y + 32, 26, TEXT3);
            }
        }
        maxScroll = 0;
        c.restore();
    }

    private void tapQuality(float x, float y) {
        if (inCircle(x, y, 44, TOPBAR_Y, 38)) { setScreenBack(SC_SETTINGS); return; }
        if (y < 84f || y > 358f) return;
        int idx = (int) ((y - 84f) / 70f);
        if (idx < 0 || idx >= 4) return;
        if (y <= 84f + idx * 70f + 64f) {
            activity.applyQuality(idx);
        }
    }

    private void drawSettingCard(Canvas c, float y, float h, String label, String value, String sub, boolean chevron) {
        rr(c, 12, y, 308, y + h, 22, 0xFF17191E);
        // Cards without a subtitle have a single header row: centre it in the
        // card instead of leaving it visibly high with dead space underneath.
        float headerCenter = sub == null ? y + h / 2f : y + 35.5f;
        drawText(c, label, 28, textCenterTop(headerCenter, 20), 20, 700, TEXT, 0, false);
        int vc;
        if (I18n.t("关", "Off").equals(value)) vc = 0xFFFF5A5F;
        else if (I18n.t("版本", "Version").equals(label)) vc = TEXT2;
        else vc = PRIMARY;
        drawText(c, value, chevron ? 268 : 288, textCenterTop(headerCenter, 17), 17, 700, vc, 2, false);
        if (chevron) icon(c, "chevron_right", 292, headerCenter, 22, TEXT3);
        if (sub != null) {
            ArrayList<String> lines = wrap(sub, 14, 400, 246, 3);
            float sy = y + 58;
            for (String line : lines) {
                drawText(c, line, 28, sy, 14, 400, 0xFFB4B9C2, 0, false);
                sy += 24f;
            }
        }
    }

    private static final int SET_NONE = 0;
    private static final int SET_QUALITY = 1;
    private static final int SET_LANGUAGE = 2;
    private static final int SET_FONT = 3;
    private static final int SET_WIFI = 4;
    private static final int SET_BACKGROUND = 5;
    private static final int SET_AUTOPLAY = 6;

    private static class SettingCard {
        final String label;
        final String value;
        final String sub;
        final boolean chevron;
        final int action;
        float y;
        float h;

        SettingCard(String label, String value, String sub, boolean chevron, int action) {
            this.label = label;
            this.value = value;
            this.sub = sub;
            this.chevron = chevron;
            this.action = action;
        }
    }

    /** Read the installed versionName so the Settings card never goes stale. */
    private String appVersionName() {
        if (cachedAppVersion == null) {
            cachedAppVersion = "0.6.1";
            try {
                String v = activity.getPackageManager()
                        .getPackageInfo(activity.getPackageName(), 0).versionName;
                if (v != null && v.length() > 0) cachedAppVersion = v;
            } catch (Throwable ignored) {
            }
        }
        return cachedAppVersion;
    }

    /**
     * Single source of truth for settings cards. Drawing and hit-testing both
     * walk this list, so adding/reordering cards cannot leave tap targets stale.
     */
    private ArrayList<SettingCard> buildSettingCards() {
        ArrayList<SettingCard> cards = new ArrayList<>();
        cards.add(new SettingCard(I18n.t("默认画质", "Video quality"), prefs.qualityLabel(), null, true, SET_QUALITY));
        cards.add(new SettingCard(I18n.t("语言", "Language"), I18n.isEnglish() ? "English" : I18n.t("中文", "Chinese"), null, false, SET_LANGUAGE));
        cards.add(new SettingCard(I18n.t("字体", "Font"),
                useSystemFont ? I18n.t("系统", "System") : I18n.t("默认", "Default"),
                I18n.t("默认内置 Google Sans + Noto Sans SC；系统跟随手表。", "Default: bundled Google Sans + Noto Sans SC. System follows the watch."), false, SET_FONT));
        cards.add(new SettingCard(I18n.t("仅 Wi-Fi 播放", "Wi-Fi only"), prefs.wifiOnly() ? I18n.t("开", "On") : I18n.t("关", "Off"),
                I18n.t("使用移动网络时禁止开始播放。", "Block playback on mobile data."), false, SET_WIFI));
        cards.add(new SettingCard(I18n.t("后台收听", "Background play"), prefs.backgroundPlay() ? I18n.t("开", "On") : I18n.t("关", "Off"),
                I18n.t("离开应用或息屏后继续播放声音。\n会更耗电。", "Keep audio playing after you leave or the screen is off.\nUses more battery."), false, SET_BACKGROUND));
        cards.add(new SettingCard(I18n.t("自动连播", "Autoplay"), prefs.autoPlay() ? I18n.t("开", "On") : I18n.t("关", "Off"), null, false, SET_AUTOPLAY));
        cards.add(new SettingCard(I18n.t("版本", "Version"), appVersionName(), null, false, SET_NONE));
        return cards;
    }

    /**
     * Height = header row + wrapped subtitle lines. Computed with the exact
     * same wrap() call as drawSettingCard(), so translated labels and the
     * wider system font can never push a subtitle outside its card.
     */
    private void layoutSettingCards(ArrayList<SettingCard> cards) {
        float y = 84f;
        for (SettingCard card : cards) {
            card.y = y;
            if (card.sub == null) {
                card.h = 80f;
            } else {
                int lines = wrap(card.sub, 14, 400, 246, 3).size();
                if (lines < 1) lines = 1;
                card.h = 94f + (lines - 1) * 24f;
            }
            y += card.h + 10f;
        }
    }

    private void drawSettings(Canvas c) {
        circleButton(c, 44, TOPBAR_Y, 30, "arrow_back", 26, SURFACE2, TEXT);
        drawText(c, I18n.t("设置", "Settings"), 304, TOPBAR_Y - 17, 24, 700, TEXT, 2, false);
        c.save();
        c.clipRect(0, CONTENT_TOP, 320, 360);
        c.translate(0, -scrollY);
        ArrayList<SettingCard> cards = buildSettingCards();
        layoutSettingCards(cards);
        for (SettingCard card : cards) {
            drawSettingCard(c, card.y, card.h, card.label, card.value, card.sub, card.chevron);
        }
        SettingCard last = cards.get(cards.size() - 1);
        maxScroll = Math.max(0, (int) (last.y + last.h) - 360 + 16);
        if (scrollY > maxScroll) scrollY = maxScroll;
        c.restore();
    }

    // ------------------------------------------------------------------ LOGIN
    private void drawLogin(Canvas c) {
        boolean logged = google.isLoggedIn();
        circleButton(c, 44, TOPBAR_Y, 30, "arrow_back", 26, SURFACE2, TEXT);
        if (logged) {
            // Big, minimal account page: Google G + account name + two big buttons.
            Bitmap g = images.getAsset("google_g.png");
            if (g != null) {
                c.drawBitmap(g, null, new RectF(112, 36, 208, 132), bitmapPaint);
            }
            String name = google.accountName();
            if (name == null || name.length() == 0) name = I18n.t("Google 账号", "Google Account");
            drawText(c, fit(name, 21, 650, 288), 160, 142, 21, 650, TEXT, 1, false);
            drawText(c, I18n.t("已登录 Google 账号", "Signed in to your Google Account"), 160, 176, 12, 400, TEXT2, 1, false);
            rr(c, 40, 206, 280, 262, 28, PRIMARY);
            drawText(c, I18n.t("查看订阅", "View subscriptions"), 160, 222.5f, 18, 650, ON_PRIMARY, 1, false);
            rr(c, 40, 276, 280, 332, 28, SURFACE2);
            drawText(c, logoutBusy ? I18n.t("正在退出…", "Signing out…") : I18n.t("退出登录", "Sign out"), 160, 292.5f, 18, 650, TEXT, 1, false);
            return;
        }
        if (deviceStart != null) {
            drawText(c, I18n.t("在手机上打开", "Open on your phone"), 160, 92, 13, 400, TEXT2, 1, false);
            drawText(c, "google.com/device", 160, 116, 18, 650, BLUE, 1, false);
            drawText(c, I18n.t("输入这个验证码", "Enter this code"), 160, 148, 13, 400, TEXT2, 1, false);
            rr(c, 28, 172, 292, 250, 22, SURFACE2);
            drawText(c, fit(deviceStart.userCode, 27, 650, 248), 160, 190, 27, 650, TEXT, 1, false);
            drawText(c, I18n.t("等待授权…", "Waiting for approval…"), 160, 262, 13, 650, PRIMARY_HI, 1, false);
            rr(c, 40, 300, 280, 348, 24, SURFACE2);
            drawText(c, I18n.t("取消", "Cancel"), 160, 311, 15, 600, TEXT, 1, false);
            return;
        }
        // Minimal sign-in landing: a big Google G and one big button.
        Bitmap g = images.getAsset("google_g.png");
        if (g != null) {
            RectF dst = new RectF(102, 64, 218, 180);
            c.drawBitmap(g, null, dst, bitmapPaint);
        }
        if (loginError != null) {
            ArrayList<String> ls = wrap(loginError, 12, 500, 280, 2);
            float ey = 198;
            for (String line : ls) {
                float w = textWidth(line, 12, 500);
                drawText(c, line, 160 - w / 2f, ey, 12, 500, PRIMARY_HI, 0, false);
                ey += 18f;
            }
        }
        boolean busy = loginStarting;
        rr(c, 32, 236, 288, 312, 38, busy ? SURFACE2 : PRIMARY);
        String label = busy ? I18n.t("正在获取验证码…", "Requesting code…") : I18n.t("使用谷歌登录", "Sign in with Google");
        drawText(c, label, 160, busy ? 264 : 259, busy ? 16 : 21, 650, busy ? TEXT2 : ON_PRIMARY, 1, false);
    }

    // ------------------------------------------------------------------ draw dispatch
    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.save();
        canvas.scale(getWidth() / 320f, getHeight() / 360f);
        // In the player, the real VideoView sits below this view so the
        // controls can be drawn over it; keep the canvas transparent there.
        if (screen != SC_PLAYER) canvas.drawColor(BG);
        if (transitionBitmap != null && transitionT < 1f) {
            // New page slides in from the travel direction while the old page
            // drifts out with parallax — the standard Android push/pop motion.
            float t = Math.max(0f, Math.min(1f, transitionT));
            canvas.save();
            canvas.translate(-transitionDir * 90f * t, 0);
            canvas.drawBitmap(transitionBitmap, 0, 0, bitmapPaint);
            canvas.restore();
            canvas.save();
            canvas.translate(transitionDir * 320f * (1f - t), 0);
            drawScreen(canvas);
            canvas.restore();
        } else {
            drawScreen(canvas);
        }
        canvas.restore();
    }

    private void drawScreen(Canvas canvas) {
        if (screen != SC_PLAYER || renderingSnapshot) canvas.drawColor(BG);
        switch (screen) {
            case SC_HOME: drawHome(canvas); break;
            case SC_BROWSE: drawBrowse(canvas); break;
            case SC_SEARCH: drawSearch(canvas); break;
            case SC_RESULTS: drawResults(canvas); break;
            case SC_PLAYER: drawPlayer(canvas); break;
            case SC_AUDIO: drawAudio(canvas); break;
            case SC_DETAILS: drawDetails(canvas); break;
            case SC_SETTINGS: drawSettings(canvas); break;
            case SC_QUALITY: drawQuality(canvas); break;
            case SC_LOGIN: drawLogin(canvas); break;
            case SC_LIST: drawList(canvas); break;
            default: drawHome(canvas);
        }
    }

    // ------------------------------------------------------------------ touch
    private boolean scrollable() {
        return screen == SC_HOME || screen == SC_BROWSE || screen == SC_RESULTS || screen == SC_DETAILS
                || screen == SC_LIST || screen == SC_SETTINGS;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float sx = 320f / Math.max(1, getWidth());
        float sy = 360f / Math.max(1, getHeight());
        float x = e.getX() * sx;
        float y = e.getY() * sy;
        if (transitionBitmap != null && transitionT < 1f) {
            return true;
        }
        int action = e.getActionMasked();
        if (swallowTouch) {
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                swallowTouch = false;
                return true;
            }
            if (action != MotionEvent.ACTION_DOWN) return true;
            // A fresh DOWN means the old (swallowed) gesture ended without a
            // usable UP; fall through and handle this new gesture normally.
            swallowTouch = false;
        }
        if (pagerAnim != null) {
            // A new touch during the short snap animation is ignored as a whole
            // (don't let its UP turn into a tap on the page underneath).
            if (action == MotionEvent.ACTION_DOWN) swallowTouch = true;
            return true;
        }
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
                else velocityTracker.clear();
                velocityTracker.addMovement(e);
                boolean wasFlinging = !scroller.isFinished();
                scroller.forceFinished(true);
                tapCancelled = wasFlinging;
                downX = x; downY = y; lastDragY = y; dragging = false;
                pagerDragging = false;
                detailsDragDx = 0f;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (velocityTracker != null) velocityTracker.addMovement(e);
                float ady = Math.abs(y - downY), adx = Math.abs(x - downX);
                if (pagerDragging) {
                    float dx = x - downX;
                    // Content edges rubber-band, interior page transitions follow 1:1.
                    if (detailsPage == 0 && dx > 0f) dx *= 0.30f;
                    if (detailsPage == 2 && dx < 0f) dx *= 0.30f;
                    dx = Math.max(-320f, Math.min(320f, dx));
                    detailsDragDx = dx;
                    invalidate();
                    return true;
                }
                if (!dragging && screen == SC_DETAILS && adx > touchSlop && adx > ady * 1.3f) {
                    // The watch's SwipeDismissLayout is disabled for this
                    // activity (MainActivity.disableSystemSwipeDismiss), so the
                    // full content area belongs to the pager. Keep the top bar
                    // (back/share/dots) out of horizontal page drags.
                    boolean safeStart = downY >= 78f;
                    tapCancelled = true;
                    if (safeStart) {
                        pagerDragging = true;
                        float dx = x - downX;
                        if (detailsPage == 0 && dx > 0f) dx *= 0.30f;
                        if (detailsPage == 2 && dx < 0f) dx *= 0.30f;
                        detailsDragDx = dx;
                        invalidate();
                    }
                    return true;
                }
                if (!dragging) {
                    if (adx > touchSlop && adx > ady) tapCancelled = true;
                    boolean canScroll = scrollable() && downY > CONTENT_TOP && ady > touchSlop && ady > adx;
                    if (canScroll) {
                        dragging = true;
                        tapCancelled = true;
                        lastDragY = y;
                    } else if (ady > touchSlop && ady >= adx) {
                        tapCancelled = true;
                    }
                } else {
                    float dy = lastDragY - y;
                    lastDragY = y;
                    float next = scrollY + dy;
                    if (next < 0) next = 0;
                    if (next > maxScroll) next = maxScroll;
                    scrollY = (int) next;
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (pagerDragging) {
                    float xv = 0f;
                    if (velocityTracker != null) {
                        velocityTracker.computeCurrentVelocity(1000, maxFlingVelocity);
                        xv = velocityTracker.getXVelocity() * sx;
                    }
                    finishPagerDrag(xv);
                    dragging = false;
                    tapCancelled = false;
                    if (velocityTracker != null) velocityTracker.clear();
                    return true;
                }
                if (dragging) {
                    if (velocityTracker != null && maxScroll > 0) {
                        velocityTracker.computeCurrentVelocity(1000, maxFlingVelocity);
                        float yv = velocityTracker.getYVelocity() * sy;
                        if (Math.abs(yv) > minFlingVelocity) {
                            scroller.fling(0, scrollY, 0, Math.round(-yv), 0, 0, 0, maxScroll);
                            postInvalidateOnAnimation();
                        }
                    }
                } else if (!tapCancelled) {
                    handleTap(x, y);
                }
                dragging = false;
                tapCancelled = false;
                if (velocityTracker != null) velocityTracker.clear();
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (pagerDragging) {
                    // The system edge/back gesture often cancels our touch stream
                    // mid-swipe. Keep the user's page-change intent instead of
                    // snapping back, while handleBack() suppresses the ejection.
                    float commitV = Math.abs(detailsDragDx) > 8f
                            ? (detailsDragDx < 0f ? -900f : 900f) : 0f;
                    finishPagerDrag(commitV);
                } else {
                    cancelPagerAnim();
                }
                dragging = false;
                tapCancelled = false;
                scroller.forceFinished(true);
                if (velocityTracker != null) velocityTracker.clear();
                return true;
        }
        return super.onTouchEvent(e);
    }

    @Override
    public void computeScroll() {
        if (scroller != null && scroller.computeScrollOffset()) {
            scrollY = Math.max(0, Math.min(maxScroll, scroller.getCurrY()));
            postInvalidateOnAnimation();
        }
    }

    private boolean inRect(float x, float y, float l, float t, float r, float b) {
        return x >= l && x <= r && y >= t && y <= b;
    }

    private boolean inCircle(float x, float y, float cx, float cy, float r) {
        float dx = x - cx, dy = y - cy;
        return dx * dx + dy * dy <= r * r;
    }

    private void handleTap(float x, float y) {
        switch (screen) {
            case SC_HOME: tapHome(x, y); break;
            case SC_BROWSE: tapBrowse(x, y); break;
            case SC_SEARCH: tapSearch(x, y); break;
            case SC_RESULTS: tapResults(x, y); break;
            case SC_PLAYER: tapPlayer(x, y); break;
            case SC_AUDIO: tapAudio(x, y); break;
            case SC_DETAILS: tapDetails(x, y); break;
            case SC_SETTINGS: tapSettings(x, y); break;
            case SC_QUALITY: tapQuality(x, y); break;
            case SC_LOGIN: tapLogin(x, y); break;
            case SC_LIST: tapList(x, y); break;
        }
    }

    private void tapHome(float x, float y) {
        if (inCircle(x, y, 212, TOPBAR_Y, 38)) { openSearch(SC_HOME); return; }
        if (inCircle(x, y, 276, TOPBAR_Y, 38)) { setScreen(SC_BROWSE); return; }
        float ly = y + scrollY;
        if (homeError != null) {
            if (inRect(x, ly, 16, HOME_CARD_TOP, 304, HOME_CARD_TOP + 260)) loadHome(homeChip);
            return;
        }
        if (homeLoading) return;
        ArrayList<Video> feed = homeFeed();
        if (ly < HOME_CARD_TOP) return;
        int idx = (int) ((ly - HOME_CARD_TOP) / HOME_CARD_PITCH);
        if (idx < 0 || idx >= feed.size()) return;
        float cardTop = HOME_CARD_TOP + idx * HOME_CARD_PITCH;
        if (ly <= cardTop + 280f) {
            activeQueue = new ArrayList<>(feed);
            activity.playVideo(feed.get(idx));
        }
    }

    private void tapBrowse(float x, float y) {
        if (inCircle(x, y, 44, TOPBAR_Y, 38)) { setScreenBack(SC_HOME); return; }
        float ly = y + scrollY;
        if (ly < 92) return;
        int idx = (int) ((ly - 92) / 90);
        if (idx < 0 || idx >= 9) return;
        if (idx == 0) openSearch(SC_BROWSE);
        else if (idx == 1) {
            if (homeChip != 0) loadHome(0);
            setScreenBack(SC_HOME);
        } else if (idx == 2) {
            if (homeChip != 2) loadHome(2);
            setScreenBack(SC_HOME);
        } else if (idx == 3 || idx == 4) {
            if (!google.isLoggedIn()) {
                setScreen(SC_LOGIN);
                activity.toast(I18n.t("请先登录 Google 账号", "Sign in with your Google Account first"));
            } else {
                openList(idx == 3 ? 4 : 5);
            }
        } else if (idx == 5) openList(2);
        else if (idx == 6) openList(1);
        else if (idx == 7) setScreen(SC_SETTINGS);
        else setScreen(SC_LOGIN);
    }

    private void tapSearch(float x, float y) {
        if (inCircle(x, y, 44, TOPBAR_Y, 38)) { setScreenBack(searchReturn); return; }
        if (inCircle(x, y, 276, TOPBAR_Y, 38)) { activity.askVoiceSearch(); return; }
        if (inRect(x, y, 16, 96, 304, 154)) { activity.askTextSearch(); return; }
        List<String> recent = prefs.getRecentSearches();
        for (int i = 0; i < Math.min(3, recent.size()); i++) {
            float yy = 200 + i * 54;
            if (inRect(x, y, 16, yy, 304, yy + 48)) {
                submitSearch(recent.get(i));
                return;
            }
        }
    }

    private void tapResults(float x, float y) {
        if (inCircle(x, y, 44, TOPBAR_Y, 36)) { setScreenBack(SC_SEARCH); return; }
        if (resultsError != null) {
            if (inRect(x, y, 40, 240, 280, 292)) submitSearch(query);
            return;
        }
        if (resultsLoading) return;
        float ly = y + scrollY;
        if (ly >= HOME_CARD_TOP) {
            int idx = (int) ((ly - HOME_CARD_TOP) / HOME_CARD_PITCH);
            if (idx >= 0 && idx < results.size() && ly <= HOME_CARD_TOP + idx * HOME_CARD_PITCH + 280f) {
                activeQueue = new ArrayList<>(results);
                activity.playVideo(results.get(idx));
            }
        }
    }

    private void tapList(float x, float y) {
        if (inCircle(x, y, 44, TOPBAR_Y, 36)) { setScreenBack(SC_BROWSE); return; }
        if (listKind == 4 || listKind == 5) {
            if (listLoading) return;
            if (listError != null) {
                reloadList();
                return;
            }
            if (listVideos.isEmpty()) return;
        } else if (listKind == 0 || listKind == 3 || listVideos.isEmpty()) {
            return;
        }
        float ly = y + scrollY;
        if (ly >= HOME_CARD_TOP) {
            int idx = (int) ((ly - HOME_CARD_TOP) / HOME_CARD_PITCH);
            if (idx >= 0 && idx < listVideos.size() && ly <= HOME_CARD_TOP + idx * HOME_CARD_PITCH + 280f) {
                activeQueue = new ArrayList<>(listVideos);
                activity.playVideo(listVideos.get(idx));
            }
        }
    }

    private void tapPlayer(float x, float y) {
        PlaybackState p = activity.playback;
        boolean ready = p != null && p.infoLoaded && !p.error;
        if (!ready) {
            // Keep the chrome usable while loading or after an error.
            if (inCircle(x, y, 44, TOPBAR_Y, 38)) { activity.leavePlayer(); return; }
            if (inCircle(x, y, 276, TOPBAR_Y, 38)) { activity.toggleAudioMode(); return; }
            if (p != null && p.infoLoaded && inRect(x, y, 84, 10, 240, 82)) { activity.openDetails(); return; }
            if (p != null && p.error) {
                playerControlsVisible = true;
                schedulePlayerChromeHide();
                activity.togglePlayPause();
            }
            return;
        }
        if (!playerControlsVisible) {
            // First tap in fullscreen brings back the overlaid controls.
            playerControlsVisible = true;
            schedulePlayerChromeHide();
            invalidate();
            return;
        }
        if (inCircle(x, y, 44, TOPBAR_Y, 38)) { activity.leavePlayer(); return; }
        if (inCircle(x, y, 276, TOPBAR_Y, 38)) { activity.toggleAudioMode(); return; }
        if (inRect(x, y, 84, 10, 240, 82)) { activity.openDetails(); return; }
        if (inCircle(x, y, 76, 317, 39)) { activity.seekBy(-10000); schedulePlayerChromeHide(); return; }
        if (inCircle(x, y, 244, 317, 39)) { activity.seekBy(10000); schedulePlayerChromeHide(); return; }
        if (inCircle(x, y, 160, 317, 47)) { activity.togglePlayPause(); schedulePlayerChromeHide(); return; }
        if (inRect(x, y, 0, 250, 320, 288)) {
            if (p.durationMs > 0) {
                activity.seekTo((long) ((x - 16) / 288f * p.durationMs));
            }
            schedulePlayerChromeHide();
            return;
        }
        // Tapping the video (outside controls) enters fullscreen; the controls
        // and their scrims disappear and only the video remains.
        playerControlsVisible = false;
        cancelPlayerChromeHide();
        invalidate();
    }

    private void tapAudio(float x, float y) {
        PlaybackState p = activity.playback;
        Video v = p != null ? p.video : null;
        // In expanded mode the whole screen is the cover view; any tap restores
        // the controls (both the in-app state and the system back key do this).
        if (audioExpanded) {
            toggleAudioExpand();
            return;
        }
        if (inCircle(x, y, 44, TOPBAR_Y, 38)) { activity.leaveAudioToPlayer(); return; }
        if (inCircle(x, y, 276, TOPBAR_Y, 38)) { activity.openDetails(); return; }
        if (v != null && inRect(x, y, AUD_COVER_L, AUD_COVER_T, AUD_COVER_R, AUD_COVER_B)) {
            toggleAudioExpand();
            return;
        }
        if (inCircle(x, y, 84, AUD_CTRL_Y, 38)) { activity.playPreviousTrack(); return; }
        if (inCircle(x, y, 236, AUD_CTRL_Y, 38)) { activity.playNextTrack(); return; }
        if (inCircle(x, y, 160, AUD_CTRL_Y, 46)) { activity.togglePlayPause(); return; }
    }

    private void tapDetails(float x, float y) {
        if (inCircle(x, y, 44, TOPBAR_Y, 38)) { activity.backFromDetails(); return; }
        Video v = detailVideo();
        if (v == null) return;
        if (inCircle(x, y, 276, TOPBAR_Y, 38)) { activity.shareVideo(v); return; }
        // three dots at the top switch pages (swiping left/right also works)
        for (int i = 0; i < 3; i++) {
            if (inCircle(x, y, 160f + (i - 1) * 18f, 86f, 16f)) {
                setDetailsPage(i);
                return;
            }
        }
        float ly = y + scrollY;
        if (detailsPage == 0) {
            if (inRect(x, ly, 132, 154, 304, 204)) {
                activity.toast(I18n.t("订阅功能将在后续版本开放", "Subscriptions are coming in a future version"));
                return;
            }
            for (int i = 0; i < 4; i++) {
                float top = 228f + i * 76f;
                if (inRect(x, ly, 16, top, 304, top + 60)) {
                    if (i == 0) {
                        detailsLiked = !detailsLiked;
                        prefs.setLiked(v.id, detailsLiked);
                        invalidate();
                    } else if (i == 1) {
                        boolean saved = prefs.toggleWatchLater(v);
                        activity.toast(saved ? I18n.t("已加入稍后看", "Added to Watch later") : I18n.t("已从稍后看移除", "Removed from Watch later"));
                        invalidate();
                    } else if (i == 2) {
                        activity.toast(I18n.t("离线下载将在后续版本开放", "Offline downloads are coming in a future version"));
                    } else {
                        activity.shareVideo(v);
                    }
                    return;
                }
            }
        } else if (detailsPage == 1) {
            if (activity.commentsError != null && !activity.commentsUnavailable
                && (activity.comments == null || activity.comments.isEmpty())
                && inRect(x, y, 40, 100, 280, 330)) {
                activity.retryComments();
                return;
            }
            ArrayList<CommentRow> rows = layoutCommentRows();
            for (CommentRow row : rows) {
                if (ly >= row.y && ly < row.y + row.h) {
                    if (!expandedComments.remove(row.key)) expandedComments.add(row.key);
                    invalidate();
                    return;
                }
            }
        } else if (detailsPage == 2) {
            if (ly >= 96f) {
                int idx = (int) ((ly - 96f) / HOME_CARD_PITCH);
                ArrayList<Video> next = nextVideosForDetails();
                if (idx >= 0 && idx < next.size() && ly <= 96f + idx * HOME_CARD_PITCH + 280f) {
                    ArrayList<Video> queue = new ArrayList<>();
                    Video cur = detailVideo();
                    if (cur != null) queue.add(cur);
                    queue.addAll(next);
                    activeQueue = queue;
                    activity.playNextFromDetails(next.get(idx));
                }
            }
        }
    }

    private void tapSettings(float x, float y) {
        if (inCircle(x, y, 44, TOPBAR_Y, 38)) { setScreenBack(SC_BROWSE); return; }
        float ly = y + scrollY;
        ArrayList<SettingCard> cards = buildSettingCards();
        layoutSettingCards(cards);
        for (SettingCard card : cards) {
            if (ly < card.y || ly >= card.y + card.h) continue;
            switch (card.action) {
                case SET_QUALITY: setScreen(SC_QUALITY); return;
                case SET_LANGUAGE: activity.toggleLanguage(); return;
                case SET_FONT: activity.toggleFont(); return;
                case SET_WIFI: prefs.setWifiOnly(!prefs.wifiOnly()); invalidate(); return;
                case SET_BACKGROUND: activity.toggleBackgroundListen(); return;
                case SET_AUTOPLAY: prefs.setAutoPlay(!prefs.autoPlay()); invalidate(); return;
                default: return;
            }
        }
    }

    private void tapLogin(float x, float y) {
        if (inCircle(x, y, 44, TOPBAR_Y, 38)) { setScreenBack(SC_BROWSE); return; }
        if (google.isLoggedIn()) {
            if (inRect(x, y, 40, 206, 280, 262)) { openList(4); return; }
            if (inRect(x, y, 40, 276, 280, 332)) { logoutGoogle(); return; }
            return;
        }
        if (deviceStart != null) {
            if (inRect(x, y, 40, 300, 280, 348)) {
                cancelLoginFlow();
                invalidate();
            }
            return;
        }
        if (!loginStarting && inRect(x, y, 32, 236, 288, 312)) {
            startGoogleLogin();
        }
    }
}
