package com.wristtube.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class Prefs {
    private static final String NAME = "wristtube";
    private final SharedPreferences sp;

    public Prefs(Context ctx) {
        sp = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    private Video fromJson(JSONObject o) {
        Video v = new Video();
        v.id = o.optString("id");
        v.title = o.optString("title");
        v.author = o.optString("author");
        v.channelId = o.optString("channelId");
        v.authorAvatar = o.optString("authorAvatar");
        v.subCount = o.optLong("subCount", -1L);
        v.lengthSeconds = o.optInt("lengthSeconds");
        v.durationText = Video.formatDuration(v.lengthSeconds);
        v.thumbnailUrl = o.optString("thumbnailUrl");
        v.publishedText = o.optString("publishedText");
        v.fallbackImage = o.optString("fallbackImage", "city.jpg");
        v.viewCount = o.optLong("viewCount");
        v.likeCount = o.optLong("likeCount");
        return v;
    }

    private JSONObject toJson(Video v) {
        JSONObject o = new JSONObject();
        try {
            o.put("id", v.id);
            o.put("title", v.title);
            o.put("author", v.author);
            o.put("channelId", v.channelId);
            o.put("authorAvatar", v.authorAvatar);
            o.put("subCount", v.subCount);
            o.put("lengthSeconds", v.lengthSeconds);
            o.put("thumbnailUrl", v.thumbnailUrl);
            o.put("publishedText", v.publishedText);
            o.put("fallbackImage", v.fallbackImage);
            o.put("viewCount", v.viewCount);
            o.put("likeCount", v.likeCount);
        } catch (Exception ignored) {
        }
        return o;
    }

    private List<Video> readList(String key) {
        List<Video> out = new ArrayList<>();
        String raw = sp.getString(key, "");
        if (raw == null || raw.length() == 0) return out;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                out.add(fromJson(arr.getJSONObject(i)));
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    private void writeList(String key, List<Video> list) {
        JSONArray arr = new JSONArray();
        for (Video v : list) arr.put(toJson(v));
        sp.edit().putString(key, arr.toString()).apply();
    }

    public List<Video> getHistory() {
        return readList("history");
    }

    public void addHistory(Video v) {
        if (v == null || v.id == null || v.id.length() == 0) return;
        List<Video> list = getHistory();
        for (int i = list.size() - 1; i >= 0; i--) {
            if (v.id.equals(list.get(i).id)) list.remove(i);
        }
        list.add(0, v);
        while (list.size() > 30) list.remove(list.size() - 1);
        writeList("history", list);
    }

    public List<Video> getWatchLater() {
        return readList("watch_later");
    }

    public boolean isWatchLater(String id) {
        for (Video v : getWatchLater()) if (v.id.equals(id)) return true;
        return false;
    }

    public boolean toggleWatchLater(Video v) {
        List<Video> list = getWatchLater();
        boolean removed = false;
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).id.equals(v.id)) {
                list.remove(i);
                removed = true;
            }
        }
        if (!removed) list.add(0, v);
        while (list.size() > 50) list.remove(list.size() - 1);
        writeList("watch_later", list);
        return !removed;
    }

    public List<String> getRecentSearches() {
        List<String> out = new ArrayList<>();
        String raw = sp.getString("recent_searches", "");
        if (raw == null || raw.length() == 0) return out;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) out.add(arr.optString(i));
        } catch (Exception ignored) {
        }
        return out;
    }

    public void addRecentSearch(String q) {
        if (q == null) return;
        q = q.trim();
        if (q.length() == 0) return;
        List<String> list = getRecentSearches();
        for (int i = list.size() - 1; i >= 0; i--) if (q.equalsIgnoreCase(list.get(i))) list.remove(i);
        list.add(0, q);
        while (list.size() > 8) list.remove(list.size() - 1);
        JSONArray arr = new JSONArray();
        for (String s : list) arr.put(s);
        sp.edit().putString("recent_searches", arr.toString()).apply();
    }

    /**
     * Last successful home/trending feed. It is shown immediately on the next
     * launch and when offline, then refreshed in the background. Contains only
     * public card metadata, never tokens or playback URLs.
     */
    public List<Video> getFeedCache(String key) {
        if (key == null || key.length() == 0) return new ArrayList<>();
        return readList("feed_" + key);
    }

    public void saveFeedCache(String key, List<Video> list) {
        if (key == null || key.length() == 0 || list == null) return;
        List<Video> copy = new ArrayList<>();
        for (int i = 0; i < list.size() && i < 32; i++) {
            Video v = list.get(i);
            if (v != null && v.id != null && v.id.length() > 0) copy.add(v);
        }
        writeList("feed_" + key, copy);
    }

    public void clearFeedCaches() {
        sp.edit().remove("feed_home").remove("feed_trending").apply();
    }

    public boolean autoPlay() {
        return sp.getBoolean("auto_play", true);
    }

    public void setAutoPlay(boolean v) {
        sp.edit().putBoolean("auto_play", v).apply();
    }

    public boolean backgroundPlay() {
        return sp.getBoolean("background_play", true);
    }

    public void setBackgroundPlay(boolean v) {
        sp.edit().putBoolean("background_play", v).apply();
    }

    public boolean wifiOnly() {
        return sp.getBoolean("wifi_only", false);
    }

    public void setWifiOnly(boolean v) {
        sp.edit().putBoolean("wifi_only", v).apply();
    }

    /** Local like state for the current build (does not write to YouTube). */
    private List<String> likedIds() {
        List<String> out = new ArrayList<>();
        String raw = sp.getString("liked_local", "");
        if (raw == null || raw.length() == 0) return out;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                String id = arr.optString(i, "");
                if (id.length() > 0) out.add(id);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public boolean isLiked(String id) {
        if (id == null || id.length() == 0) return false;
        return likedIds().contains(id);
    }

    public void setLiked(String id, boolean liked) {
        if (id == null || id.length() == 0) return;
        List<String> ids = likedIds();
        ids.remove(id);
        if (liked) ids.add(0, id);
        while (ids.size() > 200) ids.remove(ids.size() - 1);
        JSONArray arr = new JSONArray();
        for (String s : ids) arr.put(s);
        sp.edit().putString("liked_local", arr.toString()).apply();
    }

    public int quality() {
        return sp.getInt("quality", 0);
    }

    public boolean english() {
        return sp.getBoolean("english_ui", false);
    }

    public void setEnglish(boolean v) {
        sp.edit().putBoolean("english_ui", v).apply();
    }

    /** false = bundled app font (Google Sans for Latin), true = watch system font. */
    public boolean systemFont() {
        return sp.getBoolean("system_font", false);
    }

    public void setSystemFont(boolean v) {
        sp.edit().putBoolean("system_font", v).apply();
    }

    public void setQuality(int v) {
        sp.edit().putInt("quality", v).apply();
    }

    public String qualityLabel() {
        switch (quality()) {
            case 0: return I18n.t("自动 · 360p", "Auto");
            case 1: return "240p";
            case 2: return "360p";
            case 3: return "480p";
            default: return I18n.t("自动 · 360p", "Auto");
        }
    }

    public long positionMs(String id) {
        if (id == null || id.length() == 0) return 0;
        return sp.getLong("pos_" + id, 0);
    }

    public void savePosition(String id, long ms) {
        if (id == null || id.length() == 0) return;
        if (ms < 3000) ms = 0;
        sp.edit().putLong("pos_" + id, ms).apply();
    }

    // ---- Google OAuth session (tokens stay in this app's private storage) ----
    public String googleRefresh() {
        return sp.getString("google_refresh", "");
    }

    public String googleAccess() {
        return sp.getString("google_access", "");
    }

    public long googleExpiry() {
        return sp.getLong("google_expiry", 0L);
    }

    public void saveGoogleTokens(String access, String refresh, long expiry) {
        SharedPreferences.Editor e = sp.edit();
        e.putString("google_access", access == null ? "" : access);
        if (refresh != null && refresh.length() > 0) e.putString("google_refresh", refresh);
        e.putLong("google_expiry", expiry);
        e.apply();
    }

    public String googleName() {
        return sp.getString("google_name", "");
    }

    public String googleAvatar() {
        return sp.getString("google_avatar", "");
    }

    public void saveGoogleProfile(String name, String avatar) {
        sp.edit().putString("google_name", name == null ? "" : name)
                .putString("google_avatar", avatar == null ? "" : avatar).apply();
    }

    public void clearGoogleSession() {
        sp.edit().remove("google_refresh").remove("google_access").remove("google_expiry")
                .remove("google_name").remove("google_avatar")
                .remove("feed_home").remove("feed_trending").apply();
    }
}
