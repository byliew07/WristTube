package com.wristtube.app;

import org.json.JSONArray;
import org.json.JSONObject;

import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/** Minimal Invidious API client (public instances; no login). */
public class Backend {
    /** HTTP error that keeps the status code and body so callers can classify it. */
    public static class HttpStatusException extends Exception {
        public final int code;
        public final String body;

        HttpStatusException(int code, String body) {
            super("HTTP " + code);
            this.code = code;
            this.body = body == null ? "" : body;
        }
    }

    /** The video has comments turned off or its comments are not available. */
    public static class CommentsUnavailableException extends Exception {
        CommentsUnavailableException() {
            super("Comments unavailable");
        }
    }

    private static final String UA = "Mozilla/5.0 (Linux; Android 8.1; WristTube) AppleWebKit/537.36 Chrome/126 Mobile Safari/537.36";
    private static final String[] INSTANCES = {
            "http://inv.violethair.org",
            "http://invidious.culturegremlin.club",
            "http://you.dwyu.tw",
            "http://109.66.233.145",
            "http://160.236.192.102:3000",
            "http://71.115.211.25:3067"
    };
    /**
     * Instances ordered for the ?local=true media proxy, not for metadata.
     * inv.violethair.org is the instance whose proxy stream was verified on the
     * watch; the fast metadata instance 160.236.192.102 has a much slower local
     * proxy and may not deliver a stream that the watch's MediaPlayer accepts.
     */
    private static final String[] LOCAL_PROXY_INSTANCES = {
            "http://inv.violethair.org",
            "http://invidious.culturegremlin.club",
            "http://you.dwyu.tw",
            "http://109.66.233.145",
            "http://160.236.192.102:3000",
            "http://71.115.211.25:3067"
    };
    private static final String[] FALLBACKS = {"city.jpg", "tech.jpg", "space.jpg", "mountain.jpg", "lofi.jpg", "watch.jpg", "coffee.jpg", "food.jpg"};
    private static volatile String preferred = INSTANCES[0];
    /** 0 = auto (~360p), 1 = 240p, 2 = 360p, 3 = 480p. Set by MainActivity. */
    private static volatile int qualityPref = 0;

    public static void setQualityPreference(int pref) {
        qualityPref = pref;
    }

    private static int heightForLabel(String label) {
        if (label == null) return 0;
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < label.length(); i++) {
            char ch = label.charAt(i);
            if (ch >= '0' && ch <= '9') digits.append(ch);
            else if (digits.length() > 0) break;
        }
        if (digits.length() == 0) return 0;
        try {
            return Integer.parseInt(digits.toString());
        } catch (Exception e) {
            return 0;
        }
    }

    private static int heightForItag(int itag) {
        switch (itag) {
            case 5: return 240;
            case 17: return 144;
            case 18: return 360;
            case 22: return 720;
            case 36: return 240;
            case 43: return 360;
            case 44: return 480;
            case 45: return 720;
            case 59: return 480;
            default: return 0;
        }
    }

    /** Prefer the requested progressive height, fall back to the closest one. */
    private static int scoreProgressive(String label, int itag, String enc) {
        int target = qualityPref == 1 ? 240 : (qualityPref == 3 ? 480 : 360);
        int height = heightForLabel(label);
        if (height == 0) height = heightForItag(itag);
        int score = height > 0 ? 1000 - Math.abs(height - target) * 4 : 50;
        if (itag == 18) score += 30;
        if (label != null && target == 360 && label.contains("360")) score += 20;
        if (label != null && target == 240 && label.contains("240")) score += 20;
        if (label != null && target == 480 && label.contains("480")) score += 20;
        String codec = enc == null ? "" : enc.toLowerCase();
        if (codec.contains("h264") || codec.contains("avc")) score += 15;
        return score;
    }

    private static List<String> orderedInstances() {
        List<String> list = new ArrayList<>();
        list.add(preferred);
        for (String s : INSTANCES) if (!s.equals(preferred)) list.add(s);
        return list;
    }

    private static String httpGet(String urlString, int connectTimeout, int readTimeout) throws Exception {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlString);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(connectTimeout);
            conn.setReadTimeout(readTimeout);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", UA);
            conn.setRequestProperty("Accept", "application/json,text/plain,*/*");
            int code = conn.getResponseCode();
            InputStream is = (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream();
            if (is == null) throw new HttpStatusException(code, "");
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            is.close();
            String body = new String(bos.toByteArray(), "UTF-8");
            if (code < 200 || code >= 400) throw new HttpStatusException(code, body);
            return body;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /**
     * One HTTP attempt bounded by a shared deadline. A failing Invidious instance
     * must not consume the whole fallback budget; requests still in flight get
     * shorter timeouts as the deadline approaches.
     */
    private static String httpGetBefore(String urlString, long deadline, int connectTimeout, int readTimeout) throws Exception {
        long left = deadline - System.currentTimeMillis();
        if (left < 800L) throw new Exception(I18n.t("请求超时", "Timed out"));
        long connect = Math.min((long) connectTimeout, Math.max(600L, left / 3L));
        long read = Math.min((long) readTimeout, Math.max(600L, left - connect));
        return httpGet(urlString, (int) connect, (int) read);
    }

    private static String resolveUrl(String base, String u) {
        if (u == null) return "";
        u = u.trim();
        if (u.length() == 0) return "";
        if (u.startsWith("http://") || u.startsWith("https://")) return u;
        if (u.startsWith("//")) return "http:" + u;
        if (u.startsWith("/")) return base + u;
        return base + "/" + u;
    }

    private static boolean isEmojiCode(int cp) {
        return cp >= 0x1F000
                || cp == 0x200D || cp == 0xFE0E || cp == 0xFE0F || cp == 0x20E3
                || (cp >= 0x2300 && cp <= 0x23FF)
                || (cp >= 0x25A0 && cp <= 0x27BF)
                || (cp >= 0x2B00 && cp <= 0x2BFF);
    }

    /** Remove emoji / pictographs that Google Sans Flex cannot draw. */
    public static String cleanText(String s, boolean singleLine) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            if (isEmojiCode(cp)) continue;
            if (cp == '\n' || cp == '\r') {
                if (singleLine) b.append(' ');
                else b.append('\n');
                continue;
            }
            if (cp == '\t') cp = ' ';
            if (cp < 0x20) continue;
            b.appendCodePoint(cp);
        }
        String out = b.toString();
        if (singleLine) {
            out = out.replaceAll("[ \\u00A0]+", " ").trim();
        } else {
            out = out.replaceAll("\\n{3,}", "\n\n").trim();
        }
        return out;
    }

    private static String pickThumbnail(JSONObject o, String base) {
        JSONArray arr = o.optJSONArray("videoThumbnails");
        String best = "";
        int bestScore = -9999;
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject t = arr.optJSONObject(i);
                if (t == null) continue;
                int w = t.optInt("width", 0);
                String u = t.optString("url", "");
                if (u.length() == 0) continue;
                int score;
                if (w >= 300 && w <= 480) score = 1000 - Math.abs(w - 336);
                else if (w < 300) score = 500 - Math.abs(w - 300);
                else score = 100 - (w - 480) / 10;
                if (score > bestScore) {
                    bestScore = score;
                    best = resolveUrl(base, u);
                }
            }
        }
        if (best.length() == 0) {
            String id = o.optString("videoId", "");
            if (id.length() > 0) best = "https://i.ytimg.com/vi/" + id + "/mqdefault.jpg";
        }
        return best;
    }

    private static List<Video> parseVideoArray(JSONArray arr, String base) {
        List<Video> out = new ArrayList<>();
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String type = o.optString("type", "video");
            if (type.length() > 0 && !type.equals("video")) continue;
            String id = o.optString("videoId", "");
            if (id.length() == 0) continue;
            Video v = new Video();
            v.id = id;
            v.title = cleanText(o.optString("title", ""), true);
            v.author = cleanText(o.optString("author", ""), true);
            v.channelId = o.optString("authorId", "");
            v.lengthSeconds = o.optInt("lengthSeconds", 0);
            v.durationText = Video.formatDuration(v.lengthSeconds);
            v.publishedText = cleanText(o.optString("publishedText", ""), true);
            v.viewCount = o.optLong("viewCount", 0);
            v.thumbnailUrl = pickThumbnail(o, base);
            v.fallbackImage = FALLBACKS[out.size() % FALLBACKS.length];
            out.add(v);
        }
        return out;
    }

    private static String pickAvatar(JSONArray thumbs, String base) {
        if (thumbs == null) return "";
        String best = "";
        int bestW = -1;
        for (int i = 0; i < thumbs.length(); i++) {
            JSONObject t = thumbs.optJSONObject(i);
            if (t == null) continue;
            String u = t.optString("url", "");
            if (u.length() == 0) continue;
            int w = t.optInt("width", 0);
            if (w >= bestW) {
                bestW = w;
                best = resolveUrl(base, u);
            }
        }
        return best;
    }

    public static List<Video> search(String query) throws Exception {
        return searchInternal(query, System.currentTimeMillis() + 22_000L);
    }

    private static List<Video> searchInternal(String query, long deadline) throws Exception {
        Exception last = null;
        for (String base : orderedInstances()) {
            if (System.currentTimeMillis() >= deadline) break;
            try {
                String url = base + "/api/v1/search?q=" + URLEncoder.encode(query, "UTF-8") + "&type=video";
                String body = httpGetBefore(url, deadline, 4000, 13000);
                JSONArray arr = new JSONArray(body);
                List<Video> out = parseVideoArray(arr, base);
                if (!out.isEmpty()) {
                    preferred = base;
                    return out;
                }
                last = new Exception(I18n.t("搜索没有结果", "No results"));
            } catch (Exception e) {
                Log.w("WTBackend", "search fail on " + base + " : " + e);
                last = e;
            }
        }
        throw new Exception(I18n.t("搜索失败，请检查网络", "Search failed. Check your network.") + (last != null && last.getMessage() != null ? I18n.t("（", " (") + last.getMessage() + I18n.t("）", ")") : ""));
    }

    public static List<Video> trending() throws Exception {
        Exception last = null;
        long deadline = System.currentTimeMillis() + 20_000L;
        for (String base : orderedInstances()) {
            if (System.currentTimeMillis() >= deadline) break;
            try {
                String body = httpGetBefore(base + "/api/v1/trending?region=MY", deadline, 4000, 13000);
                List<Video> out = parseVideoArray(new JSONArray(body), base);
                if (!out.isEmpty()) {
                    preferred = base;
                    return out;
                }
                last = new Exception(I18n.t("没有热门内容", "No trending content"));
            } catch (Exception e) {
                last = e;
            }
        }
        // Some instances fail /trending; fall back to a broad search.
        if (System.currentTimeMillis() >= deadline) {
            throw new Exception(I18n.t("热门加载失败", "Couldn't load Trending") + (last != null && last.getMessage() != null ? I18n.t("（", " (") + last.getMessage() + I18n.t("）", ")") : ""));
        }
        try {
            return searchInternal("trending", deadline);
        } catch (Exception e) {
            throw new Exception(I18n.t("热门加载失败", "Couldn't load Trending") + (last != null && last.getMessage() != null ? I18n.t("（", " (") + last.getMessage() + I18n.t("）", ")") : ""));
        }
    }

    public static void fetchDetails(Video v) throws Exception {
        fetchDetailsInternal(v, false, null);
        // MediaPlayer can sit on a blocked googlevideo URL for ~38 seconds before
        // reporting its error. Probe the direct stream first and, if it is not
        // readable, switch to the Invidious local proxy before playback begins.
        if (!streamReachable(v.videoUrl, 4000, 6000)) {
            String direct = v.videoUrl;
            Log.w("WTBackend", "direct stream unreadable for " + v.id + ", trying local proxy early");
            try {
                fetchDetailsLocal(v, null);
                Log.w("WTBackend", "early local proxy ready for " + v.id);
            } catch (Exception e) {
                Log.w("WTBackend", "early local proxy failed for " + v.id + " : " + e);
                // Keep the direct URL so the normal MediaPlayer error path can
                // still try the remaining proxy instances.
                v.videoUrl = direct;
            }
        }
    }

    /** Same as fetchDetails but asks Invidious to proxy the media (works when googlevideo returns 403). */
    public static void fetchDetailsLocal(Video v) throws Exception {
        fetchDetailsLocal(v, null);
    }

    /**
     * Like fetchDetailsLocal, but skips proxy instances already tried in this
     * playback session and returns the base URL that was actually used.
     */
    public static String fetchDetailsLocal(Video v, List<String> exclude) throws Exception {
        return fetchDetailsInternal(v, true, exclude);
    }

    private static List<String> orderedLocalInstances(List<String> exclude) {
        ArrayList<String> list = new ArrayList<>();
        for (String s : LOCAL_PROXY_INSTANCES) {
            if (exclude != null && exclude.contains(s)) continue;
            list.add(s);
        }
        return list;
    }

    /**
     * Confirm that the proxy URL actually starts delivering bytes before we hand
     * it to MediaPlayer. Some instances return 200 + JSON but their local proxy
     * stream is broken or too slow for the watch.
     */
    private static boolean streamReachable(String url, int connectMs, int readMs) {
        if (url == null || url.length() == 0) return false;
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(connectMs);
            conn.setReadTimeout(readMs);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", UA);
            conn.setRequestProperty("Accept", "*/*");
            conn.setRequestProperty("Range", "bytes=0-2047");
            int code = conn.getResponseCode();
            if (code != 200 && code != 206) {
                Log.w("WTBackend", "proxy probe HTTP " + code + " on " + new URL(url).getHost());
                return false;
            }
            InputStream is = conn.getInputStream();
            byte[] buf = new byte[256];
            int n = is.read(buf);
            is.close();
            if (n <= 0) {
                Log.w("WTBackend", "proxy probe empty body on " + new URL(url).getHost());
                return false;
            }
            return true;
        } catch (Exception e) {
            try {
                Log.w("WTBackend", "proxy probe failed on " + new URL(url).getHost() + " : " + e);
            } catch (Exception ignored) {
            }
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String fetchDetailsInternal(Video v, boolean local, List<String> exclude) throws Exception {
        Exception last = null;
        List<String> order = local ? orderedLocalInstances(exclude) : orderedInstances();
        if (order.isEmpty()) throw new Exception(I18n.t("代理线路已全部尝试", "All routes failed"));
        for (String base : order) {
            try {
                String body = httpGet(base + "/api/v1/videos/" + URLEncoder.encode(v.id, "UTF-8") + (local ? "?local=true" : ""), 4000, 16000);
                JSONObject o = new JSONObject(body);
                String title = o.optString("title", "");
                if (title.length() == 0) throw new Exception(I18n.t("详情为空", "No video details"));
                v.title = cleanText(title, true);
                v.author = cleanText(o.optString("author", v.author), true);
                v.channelId = o.optString("authorId", v.channelId);
                String avatar = pickAvatar(o.optJSONArray("authorThumbnails"), base);
                if (avatar.length() > 0) v.authorAvatar = avatar;
                if (o.has("subCount")) {
                    long sc = o.optLong("subCount", -1L);
                    if (sc >= 0) v.subCount = sc;
                }
                v.lengthSeconds = o.optInt("lengthSeconds", v.lengthSeconds);
                v.durationText = Video.formatDuration(v.lengthSeconds);
                v.viewCount = o.optLong("viewCount", v.viewCount);
                v.likeCount = o.optLong("likeCount", v.likeCount);
                v.description = cleanText(o.optString("description", ""), false);
                v.publishedText = cleanText(o.optString("publishedText", v.publishedText), true);
                if (v.thumbnailUrl == null || v.thumbnailUrl.length() == 0) {
                    v.thumbnailUrl = pickThumbnail(o, base);
                }
                // progressive muxed MP4 (360p / 320p)
                JSONArray formats = o.optJSONArray("formatStreams");
                String bestVideo = null;
                int bestScore = -9999;
                if (formats != null) {
                    for (int i = 0; i < formats.length(); i++) {
                        JSONObject f = formats.optJSONObject(i);
                        if (f == null) continue;
                        String type = f.optString("type", "");
                        String u = f.optString("url", "");
                        if (u.length() == 0 || !type.contains("video/mp4")) continue;
                        int itag = f.optInt("itag", 0);
                        String label = f.optString("qualityLabel", f.optString("resolution", ""));
                        String enc = f.optString("encoding", "");
                        int score = scoreProgressive(label, itag, enc);
                        if (score > bestScore) {
                            bestScore = score;
                            bestVideo = resolveUrl(base, u);
                        }
                    }
                }
                if (bestVideo == null) throw new Exception(I18n.t("该视频没有可用的渐进流（可能是直播或受限内容）", "No usable stream (live or restricted)"));
                v.videoUrl = bestVideo;
                if (local && !streamReachable(v.videoUrl, 5000, 8000)) {
                    throw new Exception(I18n.t("代理流无法读取", "Couldn't read the proxy stream"));
                }
                // audio-only m4a
                JSONArray adapt = o.optJSONArray("adaptiveFormats");
                String bestAudio = null;
                int bestAudioScore = -9999;
                if (adapt != null) {
                    for (int i = 0; i < adapt.length(); i++) {
                        JSONObject f = adapt.optJSONObject(i);
                        if (f == null) continue;
                        String type = f.optString("type", "");
                        String u = f.optString("url", "");
                        if (u.length() == 0 || !type.contains("audio/")) continue;
                        int itag = f.optInt("itag", 0);
                        int br = f.optInt("bitrate", 0);
                        int score = 0;
                        if (type.contains("audio/mp4")) score += 1000;
                        if (itag == 140) score += 100;
                        if (itag == 139) score += 80;
                        if (br > 64000 && br <= 160000) score += 20;
                        if (score > bestAudioScore) {
                            bestAudioScore = score;
                            bestAudio = resolveUrl(base, u);
                        }
                    }
                }
                v.audioUrl = bestAudio != null ? bestAudio : "";
                if (!local) preferred = base;
                return base;
            } catch (Exception e) {
                Log.w("WTBackend", "details fail on " + base + " for " + v.id + " : " + e);
                last = e;
            }
        }
        String prefix = local ? I18n.t("代理线路不可用", "Proxy unavailable") : I18n.t("视频加载失败", "Couldn't load video");
        throw new Exception(prefix + (last != null && last.getMessage() != null ? I18n.t("（", " (") + last.getMessage() + I18n.t("）", ")") : ""));
    }

    /**
     * Related videos for a seed video (Invidious returns YouTube's related
     * recommendations). Used to build the account-personalised home feed from
     * the user's liked videos and local watch history.
     */
    public static List<Video> fetchRecommended(String videoId, int limit) throws Exception {
        Exception last = null;
        long deadline = System.currentTimeMillis() + 9_000L;
        for (String base : orderedInstances()) {
            if (System.currentTimeMillis() >= deadline) break;
            try {
                String body = httpGetBefore(base + "/api/v1/videos/" + URLEncoder.encode(videoId, "UTF-8"),
                        deadline, 4000, 12000);
                JSONObject o = new JSONObject(body);
                JSONArray rec = o.optJSONArray("recommendedVideos");
                if (rec == null || rec.length() == 0) throw new Exception(I18n.t("没有相关推荐", "No related recommendations"));
                List<Video> all = parseVideoArray(rec, base);
                ArrayList<Video> out = new ArrayList<>();
                for (Video v : all) {
                    if (v.id == null || v.id.length() == 0) continue;
                    if (v.lengthSeconds <= 0) continue; // skip live/unknown streams
                    out.add(v);
                    if (out.size() >= limit) break;
                }
                if (out.isEmpty()) throw new Exception(I18n.t("相关推荐为空", "Related recommendations list is empty"));
                preferred = base;
                return out;
            } catch (Exception e) {
                last = e;
                Log.w("WTBackend", "recommended fail on " + base + " for " + videoId + " : " + e);
            }
        }
        throw new Exception(I18n.t("相关推荐加载失败", "Couldn't load related recommendations") + (last != null && last.getMessage() != null ? I18n.t("（", " (") + last.getMessage() + I18n.t("）", ")") : ""));
    }

    /** Fetch the uploader's subscriber count + avatar (video payloads usually omit subCount). */
    public static void fillChannelStats(Video v) throws Exception {
        if (v == null || v.channelId == null || v.channelId.length() == 0) {
            throw new Exception(I18n.t("缺少频道信息", "Missing channel info"));
        }
        Exception last = null;
        for (String base : orderedInstances()) {
            try {
                String body = httpGet(base + "/api/v1/channels/" + URLEncoder.encode(v.channelId, "UTF-8"), 4000, 12000);
                JSONObject o = new JSONObject(body);
                String avatar = pickAvatar(o.optJSONArray("authorThumbnails"), base);
                if (avatar.length() > 0) v.authorAvatar = avatar;
                if (o.has("subCount")) {
                    long sc = o.optLong("subCount", -1L);
                    if (sc >= 0) {
                        v.subCount = sc;
                        preferred = base;
                        return;
                    }
                }
                last = new Exception(I18n.t("没有订阅人数", "No subscriber count"));
            } catch (Exception e) {
                last = e;
            }
        }
        throw new Exception(I18n.t("订阅人数加载失败", "Couldn't load subscriber count") + (last != null && last.getMessage() != null ? I18n.t("（", " (") + last.getMessage() + I18n.t("）", ")") : ""));
    }

    public static List<CommentItem> fetchComments(String videoId) throws Exception {
        Exception last = null;
        boolean unavailable = false;
        for (String base : orderedInstances()) {
            try {
                String body = httpGet(base + "/api/v1/comments/" + URLEncoder.encode(videoId, "UTF-8"), 4000, 12000);
                JSONObject o = new JSONObject(body);
                JSONArray arr = o.optJSONArray("comments");
                if (arr == null) {
                    // Some Invidious versions report disabled comments in a 200 response.
                    String err = o.optString("error", "").toLowerCase();
                    if (err.contains("comment") || err.contains("disabled") || err.contains("unavailable")) {
                        unavailable = true;
                        continue;
                    }
                }
                List<CommentItem> out = new ArrayList<>();
                if (arr != null) {
                    for (int i = 0; i < arr.length() && out.size() < 12; i++) {
                        JSONObject c = arr.optJSONObject(i);
                        if (c == null) continue;
                        CommentItem ci = new CommentItem();
                        ci.author = cleanText(c.optString("author", ""), true);
                        ci.content = cleanText(c.optString("content", ""), false);
                        ci.likeCount = c.optLong("likeCount", 0);
                        ci.publishedText = cleanText(c.optString("publishedText", ""), true);
                        ci.avatarUrl = resolveUrl(base, c.optString("authorThumbnail", ""));
                        if (ci.content.length() > 0) out.add(ci);
                    }
                }
                preferred = base;
                return out;
            } catch (HttpStatusException e) {
                last = e;
                // Invidious answers 404 with {"error":"Comments not found."} when
                // YouTube comments are disabled, not when the network failed.
                if (e.code == 404 || e.code == 410) unavailable = true;
            } catch (Exception e) {
                last = e;
            }
        }
        if (unavailable) throw new CommentsUnavailableException();
        throw new Exception(I18n.t("评论加载失败", "Can't load comments"));
    }
}
