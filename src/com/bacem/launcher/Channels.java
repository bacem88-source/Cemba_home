package com.bacem.launcher;

/** 293: remote channel feed. The TV/radio/podcast lists live in
 *  channels.json at the repo root so a dead stream can be replaced
 *  without shipping an APK. The hardcoded lists in LiveTvActivity
 *  stay as the offline fallback: a list missing from the feed, an
 *  invalid feed, or no network all keep the built-in list, in the
 *  same order. Feed is cached on disk; refreshed at most hourly. */
import android.content.Context;
import android.graphics.Color;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

public class Channels {
    static final String FEED_URL =
        "https://raw.githubusercontent.com/bacem88-source/Cemba_home/main/channels.json";
    static final long REFRESH_MS = 60 * 60 * 1000L;
    static final int MAX_BYTES = 1024 * 1024;
    static volatile Map<String, LiveTvActivity.Ch[]> remote = null;
    static boolean loading = false;

    /** The remote list when the feed provided a valid one, else the
     *  built-in fallback (same order either way). */
    static LiveTvActivity.Ch[] list(String name, LiveTvActivity.Ch[] fallback) {
        Map<String, LiveTvActivity.Ch[]> r = remote;
        if (r != null) {
            LiveTvActivity.Ch[] a = r.get(name);
            if (a != null && a.length > 0) return a;
        }
        return fallback;
    }

    /** Load cache, then refresh if stale. onUpdated runs on the main
     *  thread whenever a (new) feed was applied. Single-flight. */
    static synchronized void load(final Context ctx, final Runnable onUpdated) {
        if (loading) return;
        loading = true;
        final Context app = ctx.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    File cache = new File(app.getFilesDir(), "channels-cache.json");
                    String cached = readFile(cache);
                    if (cached != null && apply(app, cached)) post(onUpdated);
                    long age = System.currentTimeMillis() - cache.lastModified();
                    if (cached == null || age > REFRESH_MS) {
                        String fresh = fetch();
                        if (fresh != null && apply(app, fresh)) {
                            writeFile(cache, fresh);
                            post(onUpdated);
                        }
                    }
                } catch (Throwable t) {
                    // offline / bad feed: built-in lists stay
                } finally {
                    synchronized (Channels.class) { loading = false; }
                }
            }
        }, "channels-feed").start();
    }

    static void post(final Runnable r) {
        if (r == null) return;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(r);
    }

    static boolean apply(Context ctx, String json) {
        Map<String, LiveTvActivity.Ch[]> parsed = parse(ctx, json);
        if (parsed == null || parsed.isEmpty()) return false;
        remote = parsed;
        return true;
    }

    /** Parse + validate. Returns null on any structural problem so
     *  the caller keeps the fallback. Entries with a bad name/url/
     *  kind are skipped; a list left empty is dropped (fallback). */
    static Map<String, LiveTvActivity.Ch[]> parse(Context ctx, String json) {
        try {
            JSONObject root = new JSONObject(json);
            if (root.optInt("version", 0) != 1) return null;
            JSONObject lists = root.optJSONObject("lists");
            if (lists == null) return null;
            Map<String, Integer> logoIds = new HashMap<String, Integer>();
            Map<String, LiveTvActivity.Ch[]> out =
                new HashMap<String, LiveTvActivity.Ch[]>();
            Iterator<String> keys = lists.keys();
            int listCount = 0;
            while (keys.hasNext() && listCount++ < 64) {
                String name = keys.next();
                JSONArray arr = lists.optJSONArray(name);
                if (arr == null) continue;
                ArrayList<LiveTvActivity.Ch> chans =
                    new ArrayList<LiveTvActivity.Ch>();
                for (int i = 0; i < arr.length() && i < 200; i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    String n = o.optString("name", "").trim();
                    String url = o.optString("url", "").trim();
                    int kind = o.optInt("kind", -1);
                    if (n.length() == 0 || kind < 0 || kind > 9) continue;
                    if (!url.startsWith("http://") && !url.startsWith("https://"))
                        continue;
                    int color = 0xFF37474F;
                    try { color = Color.parseColor(o.optString("color", "#37474F")); }
                    catch (Exception e) { /* keep default */ }
                    String logoName = o.optString("logo", "");
                    int logo = 0;
                    if (logoName.length() > 0) {
                        Integer id = logoIds.get(logoName);
                        if (id == null) {
                            id = ctx.getResources().getIdentifier(
                                logoName, "drawable", ctx.getPackageName());
                            logoIds.put(logoName, id);
                        }
                        logo = id;
                    }
                    String ua = o.optString("ua", "");
                    if ("DESK".equals(ua)) ua = LiveTvActivity.DESK_UA;
                    else if (ua.length() == 0) ua = null;
                    String series = o.optString("series", "");
                    LiveTvActivity.Ch c = new LiveTvActivity.Ch(n,
                        o.optString("sub", ""), url, color, logo,
                        o.optString("init", "?"), kind, ua,
                        series.length() == 0 ? null : series);
                    JSONArray alt = o.optJSONArray("alt");
                    if (alt != null) for (int j = 0; j < alt.length() && j < 8; j++) {
                        String a = alt.optString(j, "").trim();
                        if (a.startsWith("http://") || a.startsWith("https://"))
                            c.alt(a);
                    }
                    if (o.optBoolean("poster", false)) c.poster();
                    chans.add(c);
                }
                if (!chans.isEmpty())
                    out.put(name, chans.toArray(new LiveTvActivity.Ch[0]));
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    static String fetch() {
        HttpURLConnection conn = null;
        InputStream in = null;
        try {
            conn = (HttpURLConnection) new URL(FEED_URL).openConnection();
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            conn.setRequestProperty("User-Agent", "CembaHome");
            if (conn.getResponseCode() != 200) return null;
            in = conn.getInputStream();
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) >= 0) {
                if (buf.size() + n > MAX_BYTES) return null;
                buf.write(chunk, 0, n);
            }
            return new String(buf.toByteArray(), "UTF-8");
        } catch (Exception e) {
            return null;
        } finally {
            try { if (in != null) in.close(); } catch (Exception e) {}
            if (conn != null) conn.disconnect();
        }
    }

    static String readFile(File f) {
        try {
            if (!f.exists() || f.length() == 0 || f.length() > MAX_BYTES)
                return null;
            FileInputStream in = new FileInputStream(f);
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) >= 0) buf.write(chunk, 0, n);
            in.close();
            return new String(buf.toByteArray(), "UTF-8");
        } catch (Exception e) {
            return null;
        }
    }

    static void writeFile(File f, String s) {
        try {
            File tmp = new File(f.getParentFile(), f.getName() + ".tmp");
            FileOutputStream out = new FileOutputStream(tmp);
            out.write(s.getBytes("UTF-8"));
            out.close();
            if (!tmp.renameTo(f)) { tmp.delete(); }
        } catch (Exception e) { /* cache is best-effort */ }
    }
}
