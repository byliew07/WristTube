package com.wristtube.app;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ImageLoader {
    private static final int MAX_CACHE = 28;
    private final AssetManager assets;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService pool = Executors.newFixedThreadPool(2);
    private final LinkedHashMap<String, Bitmap> cache = new LinkedHashMap<String, Bitmap>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Bitmap> eldest) {
            return size() > MAX_CACHE;
        }
    };
    private final Set<String> loading = new HashSet<>();
    private final Set<String> failed = new HashSet<>();
    private volatile boolean shutDown = false;

    public ImageLoader(AssetManager assets) {
        this.assets = assets;
    }

    public Bitmap getAsset(String name) {
        if (name == null || name.length() == 0) name = "city.jpg";
        String key = "asset:" + name;
        synchronized (this) {
            Bitmap b = cache.get(key);
            if (b != null) return b;
        }
        try {
            InputStream is = assets.open("img/" + name);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            is.close();
            Bitmap b = BitmapFactory.decodeByteArray(bos.toByteArray(), 0, bos.size());
            if (b != null) {
                synchronized (this) {
                    cache.put(key, b);
                }
            }
            return b;
        } catch (Exception e) {
            return null;
        }
    }

    public Bitmap getCached(String url) {
        if (url == null || url.length() == 0) return null;
        synchronized (this) {
            return cache.get(url);
        }
    }

    public void load(final String url, final Runnable onDone) {
        if (url == null || url.length() == 0) return;
        synchronized (this) {
            if (shutDown) return;
            if (cache.containsKey(url) || loading.contains(url) || failed.contains(url)) return;
            loading.add(url);
        }
        try {
            pool.execute(new Runnable() {
            @Override
            public void run() {
                Bitmap bmp = null;
                try {
                    URL u = new URL(url);
                    HttpURLConnection conn = (HttpURLConnection) u.openConnection();
                    conn.setConnectTimeout(5000);
                    conn.setReadTimeout(9000);
                    conn.setInstanceFollowRedirects(true);
                    conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 8.1) WristTube");
                    int code = conn.getResponseCode();
                    if (code >= 200 && code < 400) {
                        InputStream is = conn.getInputStream();
                        ByteArrayOutputStream bos = new ByteArrayOutputStream();
                        byte[] buf = new byte[8192];
                        int n;
                        while ((n = is.read(buf)) > 0) {
                            bos.write(buf, 0, n);
                            if (bos.size() > 2_500_000) break;
                        }
                        is.close();
                        byte[] data = bos.toByteArray();
                        bmp = BitmapFactory.decodeByteArray(data, 0, data.length);
                    }
                    conn.disconnect();
                } catch (Exception ignored) {
                }
                final Bitmap result = bmp;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        synchronized (ImageLoader.this) {
                            loading.remove(url);
                            if (result != null) cache.put(url, result);
                            else failed.add(url);
                        }
                        if (onDone != null) onDone.run();
                    }
                });
            }
            });
        } catch (Throwable t) {
            synchronized (this) {
                loading.remove(url);
            }
        }
    }

    public void shutdown() {
        shutDown = true;
        pool.shutdownNow();
    }
}
