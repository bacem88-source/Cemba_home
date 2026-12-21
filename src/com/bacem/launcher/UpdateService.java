package com.bacem.launcher;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.IBinder;

// 268 (his video + reports Dec 20, 2026): the update download
// lived in MainActivity, and the box kept killing the home
// screen mid-download -- popup vanished, he landed home. The
// download now runs in this foreground service (same protection
// as the radio): the home screen can restart, the download
// keeps going, resumes from the partial file, retries until it
// finishes or he cancels, then opens the installer itself.
// Progress/state go through SharedPreferences "ui":
// update_state = downloading|done|error, update_pct, update_err.
public class UpdateService extends Service {
    static volatile boolean running;
    static volatile boolean cancelled;
    private Thread worker;
    private static volatile Thread activeWorker;

    @Override public IBinder onBind(Intent i) { return null; }

    static void start(Context ctx, String apkUrl, String remoteName) {
        cancelled = false;
        Intent i = new Intent(ctx, UpdateService.class);
        i.putExtra("url", apkUrl);
        i.putExtra("name", remoteName);
        try {
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i);
            else ctx.startService(i);
        } catch (Exception e) { /* caller falls back to Retry popup */ }
    }

    static void cancel(Context ctx) {
        cancelled = true;
        Thread w = activeWorker;
        if (w != null) w.interrupt();
        try { ctx.stopService(new Intent(ctx, UpdateService.class)); } catch (Exception e) {}
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (running) return START_STICKY;
        final String apkUrl = intent != null ? intent.getStringExtra("url") : null;
        final String remoteName = intent != null ? intent.getStringExtra("name") : "";
        // 279 audit P1: https only (retry stays unlimited, his rule).
        if (apkUrl == null || !apkUrl.startsWith("https://")) { stopSelf(); return START_NOT_STICKY; }
        running = true;
        startForeground(77, notification("Downloading Cemba Home update..."));
        setState("downloading", 0, "");
        worker = new Thread(new Runnable() {
            @Override public void run() {
              try {
                String err = null;
                for (int attempt = 1; !cancelled; attempt++) {
                    err = downloadOnce(apkUrl);
                    if (err == null || cancelled) break;
                    setState("downloading", lastPct, "retry " + (attempt + 1) + " (" + err + ")");
                    try { Thread.sleep(4000); } catch (Exception e) {}
                }
                running = false;
                if (cancelled) { setState("", 0, ""); stopSelf(); return; }
                if (err == null) {
                    setState("done", 100, "");
                    openInstaller();
                } else {
                    setState("error", lastPct, err);
                }
                stopSelf();
              } finally {
                // 281 audit: don't hold a dead worker thread.
                if (activeWorker == Thread.currentThread()) activeWorker = null;
              }
            }
        });
        activeWorker = worker;
        worker.start();
        return START_STICKY;
    }

    private int lastPct = 0;

    private void setState(String state, int pct, String err) {
        lastPct = pct;
        getSharedPreferences("ui", MODE_PRIVATE).edit()
            .putString("update_state", state)
            .putInt("update_pct", pct)
            .putString("update_err", err == null ? "" : err)
            .apply();
    }

    private Notification notification(String text) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.createNotificationChannel(new NotificationChannel(
                "update", "Update download", NotificationManager.IMPORTANCE_LOW));
            return new Notification.Builder(this, "update")
                .setContentTitle("Cemba Home update").setContentText(text)
                .setSmallIcon(android.R.drawable.stat_sys_download).build();
        }
        return new Notification.Builder(this)
            .setContentTitle("Cemba Home update").setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_download).build();
    }

    private void openInstaller() {
        // 280 audit: first install can bounce to permission flow.
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            setState("error", 100, "allow install unknown apps, then tap Install");
            try {
                Intent p = new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    android.net.Uri.parse("package:" + getPackageName()));
                p.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(p);
            } catch (Exception e) {}
            return;
        }
        try {
            android.net.Uri uri = android.net.Uri.parse("content://com.bacem.launcher.art/update.apk");
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            setState("error", 100, "could not open installer");
        }
    }

    // One download try, resuming from update.part. Null = success.
    private String downloadOnce(String apkUrl) {
        java.io.File out = new java.io.File(getFilesDir(), "update.apk");
        java.io.File part = new java.io.File(getFilesDir(), "update.part");
        try {
            // 280 audit: bind part file to its URL -- a stale part
            // from another APK caused first-try fail, second works.
            SharedPreferences sp = getSharedPreferences("ui", MODE_PRIVATE);
            if (!apkUrl.equals(sp.getString("update_part_url", ""))) {
                if (part.exists()) part.delete();
                sp.edit().putString("update_part_url", apkUrl).apply();
            }
            long have = part.exists() ? part.length() : 0;
            String url = apkUrl + (apkUrl.contains("?") ? "&t=" : "?t=") + System.currentTimeMillis();
            java.io.InputStream in = null; long total = -1; boolean resumed = false;
            boolean retried416 = false;
            for (int hop = 0; hop < 6; hop++) {
                java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
                c.setConnectTimeout(10000); c.setReadTimeout(60000);
                c.setRequestMethod("GET"); c.setInstanceFollowRedirects(false);
                if (have > 0) c.setRequestProperty("Range", "bytes=" + have + "-");
                int code = c.getResponseCode();
                if (code >= 300 && code < 400) {
                    String loc = c.getHeaderField("Location");
                    if (loc == null || loc.length() == 0) throw new Exception("redirect without Location");
                    url = loc; c.disconnect(); continue;
                }
                if (code == 416) {
                    // 280: retry inline clean, no failed attempt.
                    // 281 audit: once only, and it must not eat a redirect hop.
                    part.delete(); have = 0; c.disconnect();
                    if (retried416) throw new Exception("HTTP 416");
                    retried416 = true; hop--;
                    url = apkUrl + (apkUrl.contains("?") ? "&t=" : "?t=") + System.currentTimeMillis();
                    continue;
                }
                if (code >= 400) throw new Exception("HTTP " + code);
                resumed = (code == 206 && have > 0);
                long len = c.getContentLengthLong();
                total = len > 0 ? (resumed ? have + len : len) : -1;
                in = c.getInputStream(); break;
            }
            if (in == null) throw new Exception("no download");
            if (!resumed) have = 0;
            java.io.FileOutputStream fos = new java.io.FileOutputStream(part, resumed);
            byte[] buf = new byte[65536]; int n; long got = have; int shown = -1;
            while ((n = in.read(buf)) > 0) {
                if (cancelled) { fos.close(); in.close(); return "cancelled"; }
                fos.write(buf, 0, n); got += n;
                if (total > 0) {
                    int pct = (int) (got * 100 / total);
                    if (pct != shown && pct % 5 == 0) { shown = pct; setState("downloading", pct, ""); }
                }
            }
            fos.flush(); fos.close(); in.close();
            if (total > 0 && part.length() < total)
                throw new Exception("connection dropped at " + (part.length() * 100 / total) + "%");
            java.io.FileInputStream fin = new java.io.FileInputStream(part);
            int b0 = fin.read(); int b1 = fin.read(); fin.close();
            if (part.length() < 1000000 || b0 != 'P' || b1 != 'K') { part.delete(); throw new Exception("bad file"); }
            if (out.exists()) out.delete();
            if (!part.renameTo(out)) throw new Exception("could not finish file");
            sp.edit().remove("update_part_url").apply();
            return null;
        } catch (Exception e) {
            return e.getMessage() == null ? "error" : e.getMessage();
        }
    }
}
