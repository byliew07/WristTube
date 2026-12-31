package com.wristtube.app;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Memory + on-disk image cache for thumbnails and avatars.
 *
 * - Memory LRU keeps the current screen smooth.
 * - Disk cache makes covers appear quickly on the next app launch.
 * - A failed URL is retried after a cooldown instead of being blacklisted
 *   for the rest of the process lifetime.
 */
public class ImageLoader {
    private static final int MAX_CACHE = 32;
    private static final long RETRY_AFTER_MS = 60_000L;
    private static final long DISK_CACHE_LIMIT_BYTES = 24L * 1024 * 1024;
    private static final long DISK_CACHE_TARGET_BYTES = 18L * 1024 * 1024;
    private static final int MAX_IMAGE_BYTES = 2_500_000;
    private static final char[] HEX = "0123456789abcdef".toCharArray();

    private final AssetManager assets;
    private final File diskDir;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService pool = Executors.newFixedThreadPool(2);
    private final LinkedHashMap<String, Bitmap> cache = new LinkedHashMap<String, Bitmap>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Bitmap> eldest) {
            return size() > MAX_CACHE;
        }
    };
    private final Set<String> loading = new HashSet<>();
    private final Map<String, Long> failedAt = new HashMap<>();
    private int diskWrites = 0;
    private volatile boolean shutDown = false;

    public ImageLoader(Context ctx) {
        Context app = ctx.getApplicationContext();
        this.assets = app.getAssets();
        this.diskDir = new File(app.getCacheDir(), "thumb_cache");
        if (!diskDir.exists()) diskDir.mkdirs();
        pool.execute(new Runnable() {
            @Override
            public void run() {
                trimDiskCache();
            }
        });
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
            if (cache.containsKey(url) || loading.contains(url)) return;
            Long failed = failedAt.get(url);
            if (failed != null && System.currentTimeMillis() - failed < RETRY_AFTER_MS) return;
            loading.add(url);
        }
        try {
            pool.execute(new Runnable() {
                @Override
                public void run() {
                    Bitmap bmp = null;
                    File file = diskFile(url);
                    // Try the disk cache first: second and later launches should show
                    // previously loaded covers immediately, even on a slow network.
                    if (file != null && file.isFile() && file.length() > 0 && file.length() <= MAX_IMAGE_BYTES) {
                        try {
                            bmp = BitmapFactory.decodeFile(file.getAbsolutePath());
                        } catch (Throwable ignored) {
                        }
                        if (bmp != null) {
                            file.setLastModified(System.currentTimeMillis());
                        } else {
                            file.delete();
                        }
                    }
                    if (bmp == null) {
                        HttpURLConnection conn = null;
                        try {
                            URL u = new URL(url);
                            conn = (HttpURLConnection) u.openConnection();
                            conn.setConnectTimeout(6000);
                            conn.setReadTimeout(10000);
                            conn.setInstanceFollowRedirects(true);
                            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 8.1) WristTube");
                            conn.setRequestProperty("Accept", "image/*,*/*;q=0.8");
                            int code = conn.getResponseCode();
                            if (code >= 200 && code < 400) {
                                InputStream is = conn.getInputStream();
                                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                                byte[] buf = new byte[8192];
                                int n;
                                while ((n = is.read(buf)) > 0) {
                                    bos.write(buf, 0, n);
                                    if (bos.size() > MAX_IMAGE_BYTES) break;
                                }
                                is.close();
                                byte[] data = bos.toByteArray();
                                bmp = BitmapFactory.decodeByteArray(data, 0, data.length);
                                if (bmp != null && file != null) writeDiskCache(file, data);
                            }
                        } catch (Throwable ignored) {
                        } finally {
                            if (conn != null) conn.disconnect();
                        }
                    }
                    final Bitmap result = bmp;
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            synchronized (ImageLoader.this) {
                                loading.remove(url);
                                if (result != null) {
                                    cache.put(url, result);
                                    failedAt.remove(url);
                                } else {
                                    failedAt.put(url, System.currentTimeMillis());
                                }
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

    private File diskFile(String url) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(url.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder(digest.length * 2 + 4);
            for (byte b : digest) {
                sb.append(HEX[(b >>> 4) & 0x0F]).append(HEX[b & 0x0F]);
            }
            return new File(diskDir, sb.toString() + ".img");
        } catch (Throwable t) {
            return null;
        }
    }

    private void writeDiskCache(File file, byte[] data) {
        File tmp = new File(diskDir, file.getName() + ".tmp");
        FileOutputStream os = null;
        try {
            diskDir.mkdirs();
            os = new FileOutputStream(tmp);
            os.write(data);
            os.flush();
            os.close();
            os = null;
            if (!tmp.renameTo(file)) {
                file.delete();
                tmp.renameTo(file);
            }
            if ((++diskWrites % 25) == 0) trimDiskCache();
        } catch (Throwable ignored) {
            try {
                if (os != null) os.close();
            } catch (Throwable ignored2) {
            }
            tmp.delete();
        }
    }

    private void trimDiskCache() {
        try {
            synchronized (diskDir) {
                File[] files = diskDir.listFiles();
                if (files == null || files.length == 0) return;
                long total = 0;
                for (File f : files) {
                    if (f.isFile()) total += f.length();
                }
                if (total <= DISK_CACHE_LIMIT_BYTES) return;
                Arrays.sort(files, new Comparator<File>() {
                    @Override
                    public int compare(File a, File b) {
                        return Long.compare(a.lastModified(), b.lastModified());
                    }
                });
                for (File f : files) {
                    if (!f.isFile()) continue;
                    if (total <= DISK_CACHE_TARGET_BYTES) break;
                    long len = f.length();
                    if (f.delete()) total -= len;
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public void shutdown() {
        shutDown = true;
        pool.shutdownNow();
    }
}
