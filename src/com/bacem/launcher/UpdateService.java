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

    static void start(Context ctx, String apkUrl, String remoteName, String sha256) {
        cancelled = false;
        Intent i = new Intent(ctx, UpdateService.class);
        i.putExtra("url", apkUrl);
        i.putExtra("name", remoteName);
        i.putExtra("sha256", sha256 == null ? "" : sha256);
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
        final String sha256 = intent != null ? intent.getStringExtra("sha256") : "";
        // 279/281 audit: https + GitHub/CDN allowlist only (retry stays unlimited).
        if (!isAllowedUpdateUrl(apkUrl)) { stopSelf(); return START_NOT_STICKY; }
        running = true;
        startForeground(77, notification("Downloading Cemba Home update..."));
        setState("downloading", 0, "");
        worker = new Thread(new Runnable() {
            @Override public void run() {
              try {
                String err = null;
                for (int attempt = 1; !cancelled; attempt++) {
                    err = downloadOnce(apkUrl, sha256);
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

    private static boolean isAllowedUpdateUrl(String raw) {
        if (raw == null) return false;
        try {
            java.net.URL u = new java.net.URL(raw);
            if (!"https".equalsIgnoreCase(u.getProtocol())) return false;
            String host = u.getHost();
            if (host == null) return false;
            host = host.toLowerCase(java.util.Locale.US);
            return host.equals("github.com")
                || host.endsWith(".github.com")
                || host.endsWith(".githubusercontent.com");
        } catch (Exception e) {
            return false;
        }
    }

    @SuppressWarnings("deprecation")
    private boolean verifyApkMatchesInstalled(java.io.File apkFile) {
        try {
            android.content.pm.PackageManager pm = getPackageManager();
            int flags;
            if (Build.VERSION.SDK_INT >= 28) {
                flags = android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES;
            } else {
                flags = android.content.pm.PackageManager.GET_SIGNATURES;
            }
            android.content.pm.PackageInfo arch = pm.getPackageArchiveInfo(apkFile.getAbsolutePath(), flags);
            if (arch == null || !getPackageName().equals(arch.packageName)) return false;
            android.content.pm.PackageInfo self = pm.getPackageInfo(getPackageName(), flags);
            if (self == null) return false;
            android.content.pm.Signature[] archSigs = Build.VERSION.SDK_INT >= 28
                ? (arch.signingInfo != null ? arch.signingInfo.getApkContentsSigners() : null)
                : arch.signatures;
            android.content.pm.Signature[] selfSigs = Build.VERSION.SDK_INT >= 28
                ? (self.signingInfo != null ? self.signingInfo.getApkContentsSigners() : null)
                : self.signatures;
            if (archSigs == null || selfSigs == null || archSigs.length == 0 || selfSigs.length == 0) return false;
            if (archSigs.length != selfSigs.length) return false;
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            java.util.Set<String> expected = new java.util.HashSet<String>();
            for (android.content.pm.Signature s : selfSigs) {
                md.reset();
                expected.add(android.util.Base64.encodeToString(md.digest(s.toByteArray()), android.util.Base64.NO_WRAP));
            }
            for (android.content.pm.Signature s : archSigs) {
                md.reset();
                String h = android.util.Base64.encodeToString(md.digest(s.toByteArray()), android.util.Base64.NO_WRAP);
                if (!expected.contains(h)) return false;
            }
            return true;
        } catch (Exception e) {
            return false;
        }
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
            android.net.Uri uri = android.net.Uri.parse("content://" + UpdateProvider.AUTHORITY + "/update.apk");
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            setState("error", 100, "could not open installer");
        }
    }

    private static String sha256Hex(java.io.File f) throws Exception {
        java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
        try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format(java.util.Locale.US, "%02x", b & 0xff));
        return sb.toString();
    }

    // One download try, resuming from update.part. Null = success.
    private String downloadOnce(String apkUrl, String sha256) {
        if (!isAllowedUpdateUrl(apkUrl)) return "blocked update URL";
        java.io.File out = new java.io.File(getFilesDir(), "update.apk");
        java.io.File part = new java.io.File(getFilesDir(), "update.part");
        java.net.HttpURLConnection activeConn = null;
        java.io.InputStream in = null;
        try {
            // 280 audit: bind part file to its URL + ETag so a stale part
            // from another APK or rebuilt release never corrupts a resume.
            SharedPreferences sp = getSharedPreferences("ui", MODE_PRIVATE);
            String pin = sha256 == null ? "" : sha256.trim().toLowerCase(java.util.Locale.US);
            if (!apkUrl.equals(sp.getString("update_part_url", ""))
                    || !pin.equals(sp.getString("update_part_sha", ""))) {
                if (part.exists()) part.delete();
                sp.edit().putString("update_part_url", apkUrl)
                    .putString("update_part_sha", pin).remove("update_part_etag").apply();
            }
            long have = part.exists() ? part.length() : 0;
            String savedEtag = sp.getString("update_part_etag", "");
            String url = apkUrl + (apkUrl.contains("?") ? "&t=" : "?t=") + System.currentTimeMillis();
            long total = -1; boolean resumed = false;
            boolean retried416 = false;
            for (int hop = 0; hop < 6; hop++) {
                if (!isAllowedUpdateUrl(url)) throw new Exception("blocked redirect URL");
                java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
                c.setConnectTimeout(10000); c.setReadTimeout(60000);
                c.setRequestMethod("GET"); c.setInstanceFollowRedirects(false);
                if (have > 0) {
                    c.setRequestProperty("Range", "bytes=" + have + "-");
                    if (savedEtag.length() > 0) c.setRequestProperty("If-Range", savedEtag);
                }
                int code;
                try {
                    code = c.getResponseCode();
                } catch (Exception e) {
                    c.disconnect();
                    throw e;
                }
                if (code >= 300 && code < 400) {
                    String loc = c.getHeaderField("Location");
                    c.disconnect();
                    if (loc == null || loc.length() == 0) throw new Exception("redirect without Location");
                    String nextUrl = new java.net.URL(new java.net.URL(url), loc).toString();
                    if (!isAllowedUpdateUrl(nextUrl)) throw new Exception("blocked redirect URL");
                    url = nextUrl;
                    continue;
                }
                if (code == 416) {
                    // Restart cleanly from hop 0 (once only) so full redirect chain succeeds.
                    part.delete(); have = 0; savedEtag = ""; c.disconnect();
                    sp.edit().remove("update_part_etag").apply();
                    if (retried416) throw new Exception("HTTP 416");
                    retried416 = true;
                    hop = -1;
                    url = apkUrl + (apkUrl.contains("?") ? "&t=" : "?t=") + System.currentTimeMillis();
                    continue;
                }
                if (code >= 400) {
                    c.disconnect();
                    throw new Exception("HTTP " + code);
                }
                resumed = (code == 206 && have > 0);
                String respEtag = c.getHeaderField("ETag");
                if (resumed && savedEtag.length() > 0 && respEtag != null && !savedEtag.equals(respEtag)) {
                    // Server content changed mid-download; restart cleanly.
                    c.disconnect();
                    part.delete(); have = 0; savedEtag = "";
                    sp.edit().remove("update_part_etag").apply();
                    if (retried416) throw new Exception("update changed during download");
                    retried416 = true;
                    hop = -1;
                    url = apkUrl + (apkUrl.contains("?") ? "&t=" : "?t=") + System.currentTimeMillis();
                    continue;
                }
                if (respEtag != null && respEtag.length() > 0) {
                    sp.edit().putString("update_part_etag", respEtag).apply();
                }
                long len = c.getContentLengthLong();
                total = len > 0 ? (resumed ? have + len : len) : -1;
                activeConn = c;
                in = c.getInputStream();
                break;
            }
            if (in == null) throw new Exception("no download");
            if (!resumed) have = 0;
            byte[] buf = new byte[65536]; int n; long got = have; int shown = -1;
            try (java.io.FileOutputStream fos = new java.io.FileOutputStream(part, resumed)) {
                while ((n = in.read(buf)) > 0) {
                    if (cancelled) return "cancelled";
                    fos.write(buf, 0, n); got += n;
                    if (total > 0) {
                        int pct = (int) (got * 100 / total);
                        if (pct != shown && pct % 5 == 0) { shown = pct; setState("downloading", pct, ""); }
                    }
                }
                fos.flush();
            }
            if (total > 0 && part.length() < total)
                throw new Exception("connection dropped at " + (part.length() * 100 / total) + "%");
            int b0, b1;
            try (java.io.FileInputStream fin = new java.io.FileInputStream(part)) {
                b0 = fin.read(); b1 = fin.read();
            }
            if (part.length() < 1000000 || b0 != 'P' || b1 != 'K') { part.delete(); throw new Exception("bad file"); }
            if (!verifyApkMatchesInstalled(part)) {
                part.delete();
                sp.edit().remove("update_part_etag").apply();
                throw new Exception("APK signature check failed");
            }
            // 292 audit: sha256 pin from version.json, alongside the
            // signing-cert check. Empty pin (YouTube Kids path) skips.
            if (pin.length() > 0 && !pin.equals(sha256Hex(part))) {
                part.delete();
                sp.edit().remove("update_part_etag").apply();
                throw new Exception("APK sha256 check failed");
            }
            if (out.exists()) out.delete();
            if (!part.renameTo(out)) throw new Exception("could not finish file");
            sp.edit().remove("update_part_url").remove("update_part_sha").remove("update_part_etag").apply();
            return null;
        } catch (Exception e) {
            return e.getMessage() == null ? "error" : e.getMessage();
        } finally {
            if (in != null) { try { in.close(); } catch (Exception e) {} }
            if (activeConn != null) activeConn.disconnect();
        }
    }
}
