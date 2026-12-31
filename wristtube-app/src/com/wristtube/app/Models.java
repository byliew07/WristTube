package com.wristtube.app;

import android.graphics.Bitmap;

import java.util.ArrayList;

class Video {
    public String id = "";
    public String title = "";
    public String author = "";
    public String channelId = "";
    public String thumbnailUrl = "";
    public String durationText = "";
    public String publishedText = "";
    public String description = "";
    public String videoUrl = "";
    public String audioUrl = "";
    public String fallbackImage = "city.jpg";
    public int lengthSeconds = 0;
    public long viewCount = 0;
    public long likeCount = 0;
    public long subCount = -1L;
    public String authorAvatar = "";
    public Bitmap thumb;

    public String meta() {
        if (publishedText != null && publishedText.length() > 0) {
            return author + " · " + publishedText;
        }
        return author;
    }

    public static String formatDuration(int sec) {
        if (sec <= 0) return "";
        int h = sec / 3600;
        int m = (sec % 3600) / 60;
        int s = sec % 60;
        if (h > 0) {
            return String.format("%d:%02d:%02d", h, m, s);
        }
        return String.format("%d:%02d", m, s);
    }
}

class CommentItem {
    public String author = "";
    public String content = "";
    public String publishedText = "";
    public long likeCount = 0;
    public String avatarUrl = "";
}

class PlaybackState {
    public Video video;
    public boolean infoLoading = true;
    public boolean infoLoaded = false;
    public boolean prepared = false;
    public boolean playing = false;
    public boolean buffering = false;
    public boolean frameRendered = false;
    public int frameRecoveries = 0;
    public boolean audioOnly = false;
    public boolean error = false;
    public boolean completed = false;
    public boolean proxyTried = false;
    public int proxyAttempts = 0;
    public ArrayList<String> proxyBasesTried = new ArrayList<>();
    public String errorMsg = "";
    public long positionMs = 0;
    public long durationMs = 0;
}
