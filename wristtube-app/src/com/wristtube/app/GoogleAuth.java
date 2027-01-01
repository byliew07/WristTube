package com.wristtube.app;

import android.content.Context;
import android.content.res.AssetManager;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Google OAuth "TVs and Limited Input devices" device-code login and read-only
 * YouTube data access (scope: youtube.readonly).
 *
 * The OAuth client id/secret are read from assets/oauth_client.json when it is
 * present (direct mode). Otherwise the app uses the small OAuth proxy at the
 * URL in assets/oauth_proxy.json, which keeps the client secret server-side.
 * Either way, tokens are kept only in this app's private SharedPreferences and
 * are never sent to Invidious instances.
 */
public class GoogleAuth {
    private static final String TAG = "WTGoogle";
    private static final String SCOPE = "https://www.googleapis.com/auth/youtube.readonly";
    private static final String DEVICE_CODE_URL = "https://oauth2.googleapis.com/device/code";
    private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String REVOKE_URL = "https://oauth2.googleapis.com/revoke";
    private static final String API = "https://www.googleapis.com/youtube/v3";
    private static final String[] FALLBACKS = {"city.jpg", "tech.jpg", "space.jpg", "mountain.jpg", "lofi.jpg", "watch.jpg", "coffee.jpg", "food.jpg"};
    private static final Pattern DURATION = Pattern.compile("P(?:(\\d+)D)?T(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?");

    private final Prefs prefs;
    private final String clientId;
    private final String clientSecret;
    private final String proxyUrl;
    private final String proxyKey;
    private final Object tokenLock = new Object();

    public static class DeviceStart {
        public String deviceCode = "";
        public String userCode = "";
        public String verificationUrl = "https://www.google.com/device";
        public int expiresIn = 1800;
        public int interval = 5;
    }

    public static class PollResult {
        public static final int PENDING = 0, SUCCESS = 1, ERROR = 2;
        public int state = PENDING;
        public boolean slowDown = false;
        public String error = "";
    }

    private static class Resp {
        int code;
        String body;
    }

    public GoogleAuth(Context ctx) {
        Context app = ctx.getApplicationContext();
        this.prefs = new Prefs(app);
        String id = "";
        String secret = "";
        try {
            AssetManager am = app.getAssets();
            InputStream in = am.open("oauth_client.json");
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[1024];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            JSONObject o = new JSONObject(bo.toString("UTF-8"));
            id = o.optString("client_id", "");
            secret = o.optString("client_secret", "");
        } catch (Throwable t) {
            Log.w(TAG, "oauth client config unavailable");
        }
        String pUrl = "";
        String pKey = "";
        try {
            AssetManager am = app.getAssets();
            InputStream in = am.open("oauth_proxy.json");
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[1024];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            JSONObject o = new JSONObject(bo.toString("UTF-8"));
            pUrl = o.optString("proxy_url", "");
            pKey = o.optString("proxy_key", "");
        } catch (Throwable t) {
            Log.w(TAG, "oauth proxy config unavailable");
        }
        clientId = id;
        clientSecret = secret;
        proxyUrl = pUrl;
        proxyKey = pKey;
    }

    public boolean isConfigured() {
        return directConfigured() || proxyConfigured();
    }

    private boolean directConfigured() {
        return clientId.length() > 0 && clientSecret.length() > 0;
    }

    private boolean proxyConfigured() {
        return proxyUrl.length() > 0 && proxyKey.length() > 0;
    }

    public boolean isLoggedIn() {
        return prefs.googleRefresh().length() > 0;
    }

    public String accountName() {
        return prefs.googleName();
    }

    public String accountAvatar() {
        return prefs.googleAvatar();
    }

    // ------------------------------------------------------------------ device code flow
    public DeviceStart startDeviceFlow() throws Exception {
        if (!isConfigured()) throw new Exception(I18n.t("登录配置缺失", "Sign-in isn't configured"));
        JSONObject o;
        if (directConfigured()) {
            Map<String, String> p = new HashMap<>();
            p.put("client_id", clientId);
            p.put("scope", SCOPE);
            Resp r = formPost(DEVICE_CODE_URL, p);
            if (r.code != 200) throw new Exception(I18n.t("无法开始 Google 登录，请稍后重试", "Couldn't start Google sign-in. Try again later."));
            o = new JSONObject(r.body);
        } else {
            o = proxyPost("start", null, null);
            if (o.has("error")) throw new Exception(I18n.t("无法开始 Google 登录，请稍后重试", "Couldn't start Google sign-in. Try again later."));
        }
        DeviceStart d = new DeviceStart();
        d.deviceCode = o.optString("device_code", "");
        d.userCode = o.optString("user_code", "");
        String url = o.optString("verification_url", o.optString("verification_uri", ""));
        if (url.length() > 0) d.verificationUrl = url;
        d.expiresIn = o.optInt("expires_in", 1800);
        d.interval = Math.max(5, o.optInt("interval", 5));
        if (d.deviceCode.length() == 0 || d.userCode.length() == 0) throw new Exception(I18n.t("Google 未返回登录验证码", "Google didn't return a sign-in code"));
        return d;
    }

    public PollResult pollDevice(String deviceCode) {
        PollResult out = new PollResult();
        try {
            JSONObject o;
            if (directConfigured()) {
                Map<String, String> p = new HashMap<>();
                p.put("client_id", clientId);
                p.put("client_secret", clientSecret);
                p.put("device_code", deviceCode);
                p.put("grant_type", "urn:ietf:params:oauth:grant-type:device_code");
                Resp r = formPost(TOKEN_URL, p);
                try {
                    o = new JSONObject(r.body);
                } catch (Exception ignored) {
                    o = new JSONObject();
                }
            } else {
                o = proxyPost("poll", "device_code", deviceCode);
            }
            String at = o.optString("access_token", "");
            if (at.length() > 0) {
                String rt = o.optString("refresh_token", "");
                long exp = System.currentTimeMillis() + o.optLong("expires_in", 3600) * 1000L;
                synchronized (tokenLock) {
                    prefs.saveGoogleTokens(at, rt, exp);
                }
                try {
                    fetchProfile();
                } catch (Exception ignored) {
                }
                out.state = PollResult.SUCCESS;
                return out;
            }
            String err = o.optString("error", "");
            if ("authorization_pending".equals(err)) {
                out.state = PollResult.PENDING;
                return out;
            }
            if ("slow_down".equals(err)) {
                out.state = PollResult.PENDING;
                out.slowDown = true;
                return out;
            }
            if ("access_denied".equals(err)) {
                out.state = PollResult.ERROR;
                out.error = I18n.t("授权被拒绝（请确认该 Google 账号可使用此应用）", "Access denied (check that this Google Account can use this app)");
                return out;
            }
            if ("expired_token".equals(err)) {
                out.state = PollResult.ERROR;
                out.error = I18n.t("验证码已过期，请重新获取", "Code expired. Get a new code.");
                return out;
            }
            if ("invalid_client_key".equals(err) || "invalid_client".equals(err)
                    || "unauthorized_client".equals(err)) {
                out.state = PollResult.ERROR;
                out.error = I18n.t("登录服务配置错误，请更新应用或稍后重试", "Sign-in service misconfigured. Update the app or try again later.");
                return out;
            }
            if ("proxy_error".equals(err) || "proxy_upstream_error".equals(err)
                    || "proxy_http".equals(err) || "proxy_bad_response".equals(err)) {
                out.state = PollResult.ERROR;
                out.error = I18n.t("登录服务暂时不可用，请稍后重试", "Sign-in service unavailable. Try again later.");
                return out;
            }
            out.state = PollResult.ERROR;
            out.error = I18n.t("Google 登录失败", "Google sign-in failed") + (err.length() > 0 ? I18n.t("（", " (") + err + I18n.t("）", ")") : "");
            return out;
        } catch (Exception e) {
            out.state = PollResult.ERROR;
            out.error = I18n.t("网络错误，请稍后重试", "Network error. Try again later.");
            return out;
        }
    }

    public void logout() {
        String refresh = prefs.googleRefresh();
        prefs.clearGoogleSession();
        try {
            if (refresh.length() > 0) {
                if (directConfigured()) {
                    Map<String, String> p = new HashMap<>();
                    p.put("token", refresh);
                    formPost(REVOKE_URL, p);
                } else {
                    proxyPost("revoke", "refresh_token", refresh);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    // ------------------------------------------------------------------ YouTube data (read-only)
    public void fetchProfile() throws Exception {
        JSONObject o = apiGet(API + "/channels?part=snippet&mine=true");
        JSONArray items = o.optJSONArray("items");
        if (items == null || items.length() == 0) return;
        JSONObject sn = items.getJSONObject(0).optJSONObject("snippet");
        if (sn == null) return;
        String name = Backend.cleanText(sn.optString("title", ""), true);
        String avatar = "";
        JSONObject th = sn.optJSONObject("thumbnails");
        if (th != null) {
            JSONObject d = th.optJSONObject("default");
            if (d != null) avatar = d.optString("url", "");
        }
        if (name.length() > 0) prefs.saveGoogleProfile(name, avatar);
    }

    /**
     * Latest uploads from the channels this account subscribes to.
     *
     * activities?mine=true mixes in the user's own uploads, so subscription feeds
     * are built from the real subscription list instead: subscriptions -> each
     * channel's uploads playlist -> latest 2 videos per channel -> newest 20.
     */
    public List<Video> fetchSubscriptionFeed() throws Exception {
        JSONObject subs = apiGet(API + "/subscriptions?part=snippet&mine=true&maxResults=50&order=alphabetical");
        ArrayList<String> channelIds = new ArrayList<>();
        JSONArray sitems = subs.optJSONArray("items");
        if (sitems != null) {
            for (int i = 0; i < sitems.length(); i++) {
                JSONObject it = sitems.optJSONObject(i);
                if (it == null) continue;
                JSONObject sn = it.optJSONObject("snippet");
                if (sn == null) continue;
                JSONObject res = sn.optJSONObject("resourceId");
                String cid = res == null ? "" : res.optString("channelId", "");
                if (cid.length() > 0 && !channelIds.contains(cid)) channelIds.add(cid);
            }
        }
        if (channelIds.isEmpty()) return new ArrayList<>();
        StringBuilder cidList = new StringBuilder();
        for (int i = 0; i < channelIds.size(); i++) {
            if (i > 0) cidList.append(',');
            cidList.append(channelIds.get(i));
        }
        JSONObject chs = apiGet(API + "/channels?part=contentDetails&id=" + cidList.toString() + "&maxResults=50");
        ArrayList<String> uploads = new ArrayList<>();
        JSONArray citems = chs.optJSONArray("items");
        if (citems != null) {
            for (int i = 0; i < citems.length(); i++) {
                JSONObject it = citems.optJSONObject(i);
                if (it == null) continue;
                JSONObject cd = it.optJSONObject("contentDetails");
                JSONObject rp = cd == null ? null : cd.optJSONObject("relatedPlaylists");
                String pl = rp == null ? "" : rp.optString("uploads", "");
                if (pl.length() > 0) uploads.add(pl);
            }
        }
        if (uploads.isEmpty()) return new ArrayList<>();
        ExecutorService pool = Executors.newFixedThreadPool(6);
        try {
            ArrayList<Future<ArrayList<String[]>>> futures = new ArrayList<>();
            for (final String playlistId : uploads) {
                futures.add(pool.submit(new Callable<ArrayList<String[]>>() {
                    @Override
                    public ArrayList<String[]> call() {
                        ArrayList<String[]> out = new ArrayList<>();
                        try {
                            JSONObject o = apiGet(API + "/playlistItems?part=snippet,contentDetails&playlistId=" + playlistId + "&maxResults=2");
                            JSONArray items = o.optJSONArray("items");
                            if (items == null) return out;
                            for (int i = 0; i < items.length(); i++) {
                                JSONObject it = items.optJSONObject(i);
                                if (it == null) continue;
                                JSONObject cd = it.optJSONObject("contentDetails");
                                JSONObject sn = it.optJSONObject("snippet");
                                String vid = cd == null ? "" : cd.optString("videoId", "");
                                String pub = sn == null ? "" : sn.optString("publishedAt", "");
                                if (vid.length() > 0) out.add(new String[]{vid, pub});
                            }
                        } catch (Exception ignored) {
                        }
                        return out;
                    }
                }));
            }
            ArrayList<String[]> all = new ArrayList<>();
            long deadline = System.currentTimeMillis() + 15_000L;
            int next = 0;
            for (; next < futures.size(); next++) {
                long left = deadline - System.currentTimeMillis();
                if (left <= 0) break;
                Future<ArrayList<String[]>> f = futures.get(next);
                try {
                    all.addAll(f.get(left, TimeUnit.MILLISECONDS));
                } catch (java.util.concurrent.TimeoutException e) {
                    break;
                } catch (Exception ignored) {
                }
            }
            // Keep results from channels that already finished even if one slow
            // playlist used up the remaining budget.
            for (int i = next; i < futures.size(); i++) {
                Future<ArrayList<String[]>> f = futures.get(i);
                if (f.isDone() && !f.isCancelled()) {
                    try {
                        all.addAll(f.get());
                    } catch (Exception ignored) {
                    }
                }
            }
            Collections.sort(all, new Comparator<String[]>() {
                @Override
                public int compare(String[] a, String[] b) {
                    return b[1].compareTo(a[1]);
                }
            });
            LinkedHashSet<String> ids = new LinkedHashSet<>();
            for (String[] v : all) {
                ids.add(v[0]);
                if (ids.size() >= 20) break;
            }
            if (ids.isEmpty()) return new ArrayList<>();
            return fetchVideos(new ArrayList<>(ids));
        } finally {
            pool.shutdownNow();
        }
    }

    public List<Video> fetchLiked() throws Exception {
        JSONObject o = apiGet(API + "/videos?part=snippet,contentDetails,statistics&myRating=like&maxResults=25");
        return parseVideoItems(o.optJSONArray("items"));
    }

    private List<Video> fetchVideos(List<String> ids) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(ids.get(i));
        }
        JSONObject o = apiGet(API + "/videos?part=snippet,contentDetails,statistics&id=" + sb.toString() + "&maxResults=50");
        List<Video> parsed = parseVideoItems(o.optJSONArray("items"));
        HashMap<String, Video> byId = new HashMap<>();
        for (Video v : parsed) byId.put(v.id, v);
        ArrayList<Video> ordered = new ArrayList<>();
        for (String id : ids) {
            Video v = byId.get(id);
            if (v != null) ordered.add(v);
        }
        return ordered;
    }

    private List<Video> parseVideoItems(JSONArray items) {
        ArrayList<Video> out = new ArrayList<>();
        if (items == null) return out;
        for (int i = 0; i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            if (it == null) continue;
            String vid = it.optString("id", "");
            JSONObject sn = it.optJSONObject("snippet");
            if (vid.length() == 0 || sn == null) continue;
            Video v = new Video();
            v.id = vid;
            v.title = Backend.cleanText(sn.optString("title", ""), true);
            v.author = Backend.cleanText(sn.optString("channelTitle", ""), true);
            v.channelId = sn.optString("channelId", "");
            v.publishedText = relativeTime(sn.optString("publishedAt", ""));
            v.thumbnailUrl = "https://i.ytimg.com/vi/" + vid + "/mqdefault.jpg";
            v.fallbackImage = FALLBACKS[out.size() % FALLBACKS.length];
            JSONObject cd = it.optJSONObject("contentDetails");
            int sec = parseDuration(cd == null ? "" : cd.optString("duration", ""));
            v.lengthSeconds = sec;
            v.durationText = Video.formatDuration(sec);
            JSONObject st = it.optJSONObject("statistics");
            if (st != null) {
                v.viewCount = optLong(st, "viewCount");
                v.likeCount = optLong(st, "likeCount");
            }
            out.add(v);
        }
        return out;
    }

    private static long optLong(JSONObject o, String key) {
        try {
            return Long.parseLong(o.optString(key, "0"));
        } catch (Throwable t) {
            return 0;
        }
    }

    static int parseDuration(String iso) {
        if (iso == null || iso.length() == 0) return 0;
        Matcher m = DURATION.matcher(iso);
        if (!m.matches()) return 0;
        int d = m.group(1) != null ? Integer.parseInt(m.group(1)) : 0;
        int h = m.group(2) != null ? Integer.parseInt(m.group(2)) : 0;
        int mi = m.group(3) != null ? Integer.parseInt(m.group(3)) : 0;
        int s = m.group(4) != null ? Integer.parseInt(m.group(4)) : 0;
        return d * 86400 + h * 3600 + mi * 60 + s;
    }

    static String relativeTime(String iso) {
        if (iso == null || iso.length() == 0) return "";
        try {
            String s = iso;
            int dot = s.indexOf('.');
            if (dot > 0) s = s.substring(0, dot) + "Z";
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date d = f.parse(s);
            long sec = Math.max(0, (System.currentTimeMillis() - d.getTime()) / 1000L);
            if (sec < 60) return I18n.t("刚刚", "Just now");
            long min = sec / 60;
            if (min < 60) return min + I18n.t("分钟前", "m ago");
            long hours = min / 60;
            if (hours < 24) return hours + I18n.t("小时前", "h ago");
            long days = hours / 24;
            if (days < 30) return days + I18n.t("天前", "d ago");
            long months = days / 30;
            if (months < 12) return months + I18n.t("个月前", "mo ago");
            return (months / 12) + I18n.t("年前", "y ago");
        } catch (Throwable t) {
            return "";
        }
    }

    // ------------------------------------------------------------------ HTTP plumbing
    private String accessToken() throws Exception {
        synchronized (tokenLock) {
            String tok = prefs.googleAccess();
            long exp = prefs.googleExpiry();
            long now = System.currentTimeMillis();
            if (tok.length() > 0 && exp > now + 60000L) return tok;
            String refresh = prefs.googleRefresh();
            if (refresh.length() == 0) throw new Exception(I18n.t("请先登录 Google 账号", "Sign in with your Google Account first"));
            JSONObject o;
            if (directConfigured()) {
                Map<String, String> p = new HashMap<>();
                p.put("client_id", clientId);
                p.put("client_secret", clientSecret);
                p.put("refresh_token", refresh);
                p.put("grant_type", "refresh_token");
                Resp r = formPost(TOKEN_URL, p);
                try {
                    o = new JSONObject(r.body);
                } catch (Exception ignored) {
                    o = new JSONObject();
                }
                if (r.code != 200 && o.length() == 0) {
                    throw new Exception(I18n.t("登录服务暂时不可用，请稍后重试", "Sign-in service unavailable. Try again later."));
                }
            } else {
                o = proxyPost("refresh", "refresh_token", refresh);
                String err = o.optString("error", "");
                if ("proxy_error".equals(err) || "proxy_upstream_error".equals(err)
                        || "proxy_http".equals(err) || "proxy_bad_response".equals(err)) {
                    throw new Exception(I18n.t("登录服务暂时不可用，请稍后重试", "Sign-in service unavailable. Try again later."));
                }
            }
            String at = o.optString("access_token", "");
            if (at.length() > 0) {
                String rt = o.optString("refresh_token", refresh);
                long exp2 = now + o.optLong("expires_in", 3600) * 1000L;
                prefs.saveGoogleTokens(at, rt, exp2);
                return at;
            }
            prefs.clearGoogleSession();
            throw new Exception(I18n.t("登录已过期，请重新登录", "Session expired. Sign in again."));
        }
    }

    private JSONObject apiGet(String url) throws Exception {
        for (int attempt = 0; attempt < 2; attempt++) {
            String token = accessToken();
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(12000);
                conn.setRequestProperty("Authorization", "Bearer " + token);
                conn.setRequestProperty("Accept", "application/json");
                int code = conn.getResponseCode();
                String body = readAll(code >= 400 ? conn.getErrorStream() : conn.getInputStream());
                if (code == 200) return new JSONObject(body);
                String err = "";
                try {
                    err = new JSONObject(body).optString("error", "");
                } catch (Throwable ignored) {
                }
                if (code == 401 && attempt == 0) {
                    prefs.saveGoogleTokens("", null, 0L);
                    continue;
                }
                if (code == 403) {
                    if (body.contains("quotaExceeded")) throw new Exception(I18n.t("YouTube 今日配额已用完，请明天再试", "YouTube's daily quota is used up. Try again tomorrow."));
                    if (body.contains("insufficientPermissions") || "insufficientPermissions".equals(err)) {
                        prefs.clearGoogleSession();
                        throw new Exception(I18n.t("登录权限不足，请重新登录", "Insufficient permissions. Sign in again."));
                    }
                    throw new Exception(I18n.t("Google 拒绝访问（可能未获授权或配额不足）", "Google denied access (permission or quota)"));
                }
                if (code == 400 && "invalid_grant".equals(err)) {
                    prefs.clearGoogleSession();
                    throw new Exception(I18n.t("登录已过期，请重新登录", "Session expired. Sign in again."));
                }
                throw new Exception(I18n.t("Google 请求失败（", "Google request failed (") + code + I18n.t("）", ")"));
            } catch (java.net.SocketTimeoutException | java.net.UnknownHostException | java.net.ConnectException e) {
                throw new Exception(I18n.t("网络不可用，请检查网络后重试", "Network unavailable. Check your connection."));
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        throw new Exception(I18n.t("登录已过期，请重新登录", "Session expired. Sign in again."));
    }

    /**
     * Call the Apps Script OAuth proxy. The proxy returns Google's token JSON
     * through a 302 redirect; we deliberately do not use fixed-length streaming
     * so HttpURLConnection can follow the redirect and read the final JSON.
     */
    private JSONObject proxyPost(String action, String field, String value) throws Exception {
        JSONObject req = new JSONObject();
        req.put("action", action);
        req.put("key", proxyKey);
        if (field != null) req.put(field, value == null ? "" : value);
        byte[] data = req.toString().getBytes("UTF-8");
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(proxyUrl).openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(20000);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("Accept", "application/json");
            OutputStream os = conn.getOutputStream();
            os.write(data);
            os.flush();
            os.close();
            int code = conn.getResponseCode();
            String body = readAll(code >= 400 ? conn.getErrorStream() : conn.getInputStream());
            if (code != 200) {
                JSONObject err = new JSONObject();
                err.put("error", "proxy_http");
                err.put("error_description", "HTTP " + code);
                return err;
            }
            try {
                return new JSONObject(body);
            } catch (Exception e) {
                JSONObject err = new JSONObject();
                err.put("error", "proxy_bad_response");
                return err;
            }
        } catch (java.net.SocketTimeoutException | java.net.UnknownHostException | java.net.ConnectException e) {
            throw new Exception(I18n.t("网络不可用，请检查网络后重试", "Network unavailable. Check your connection."));
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private Resp formPost(String url, Map<String, String> params) throws Exception {
        HttpURLConnection conn = null;
        try {
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<String, String> e : params.entrySet()) {
                if (sb.length() > 0) sb.append('&');
                sb.append(URLEncoder.encode(e.getKey(), "UTF-8")).append('=').append(URLEncoder.encode(e.getValue(), "UTF-8"));
            }
            byte[] data = sb.toString().getBytes("UTF-8");
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(12000);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            conn.setRequestProperty("Content-Length", String.valueOf(data.length));
            OutputStream os = conn.getOutputStream();
            os.write(data);
            os.flush();
            os.close();
            int code = conn.getResponseCode();
            Resp r = new Resp();
            r.code = code;
            r.body = readAll(code >= 400 ? conn.getErrorStream() : conn.getInputStream());
            return r;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String readAll(InputStream in) throws Exception {
        if (in == null) return "";
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return bo.toString("UTF-8");
    }
}
