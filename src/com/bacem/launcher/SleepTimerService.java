package com.bacem.launcher;

/** v1.2 (2026-12-11, his ask): sleep timer -- 30 / 60 / 90 minutes,
 *  then the TV stops. Set from Settings (Family only); the row cycles
 *  Off -> 30 -> 60 -> 90 -> Off and shows the minutes left.
 *
 *  What "stops" means, honestly: a launcher app cannot cut the power.
 *  The box blocks the accessibility route (Cemba Power is stripped,
 *  see KidsTimerService) and goToSleep needs a signature permission.
 *  So at time-up the service stops playback, pulls the home forward
 *  and shows a "Good night" overlay; the TV and box then fall asleep
 *  on their own screen-off timer.
 *
 *  How it stays alive: a foreground service in its own process
 *  (:sleep), ticking every 15s -- the same approach as the Kids timer,
 *  which is the primary timer on the Xiaomi because setAlarmClock does
 *  not fire there. The end time lives in the "ui" prefs
 *  ("sleep_end_ms", 0 = off), so a restart re-arms it from MainActivity.
 *
 *  After firing the service STAYS foreground until the "Back to Home"
 *  button is tapped: the overlay is a WindowManager view owned by this
 *  service, and stopping the service first would strand it on screen
 *  with nobody left to remove it. The button launches the home, removes
 *  the overlay and stops the service. If the overlay permission
 *  ("Display over other apps") is not allowed, the overlay is skipped
 *  silently and the fire still stops playback and pulls the home. */
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class SleepTimerService extends Service {
    static final String CHANNEL_ID = "sleep_timer";
    static final int NOTIF_ID = 79;
    static final long CHECK_MS = 15000L;
    public static final String ACTION_HIDE_OVERLAY = "com.bacem.launcher.SLEEP_HIDE_OVERLAY";

    Handler handler;
    Runnable tickR;
    View overlayView;
    boolean fired = false;
    AudioManager.OnAudioFocusChangeListener focusListener = new AudioManager.OnAudioFocusChangeListener() {
        @Override public void onAudioFocusChange(int focusChange) { /* no-op */ }
    };

    @Override public void onCreate() {
        super.onCreate();
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null) {
                    NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Sleep timer",
                            NotificationManager.IMPORTANCE_HIGH);
                    ch.setDescription("Sleep timer");
                    nm.createNotificationChannel(ch);
                }
            }
        } catch (Exception e) { /* ignore */ }
        handler = new Handler(Looper.getMainLooper());
        tickR = new Runnable() {
            @Override public void run() {
                try {
                    if (!fired) {
                        long end = sleepEnd();
                        if (end == 0) { stopSelf(); return; }
                        if (System.currentTimeMillis() >= end) fire();
                    }
                } catch (Exception e) { /* ignore */ }
                try { handler.postDelayed(tickR, CHECK_MS); } catch (Exception e) { /* ignore */ }
            }
        };
    }

    long sleepEnd() {
        try {
            SharedPreferences p = getSharedPreferences("ui", MODE_PRIVATE);
            long end = p.getLong("sleep_end_ms", 0L);
            // 278 audit P0: clearing here made fire() unreachable.
            // Return the raw end; tickR fires, fire() clears.
            if (end != 0 && end <= System.currentTimeMillis()) {
                return end;
            }
            return end;
        } catch (Exception e) { return 0L; }
    }

    Notification sleepNotification(String text) {
        Intent home = new Intent(this, MainActivity.class);
        home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 46, home,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (Build.VERSION.SDK_INT >= 26) {
            return new Notification.Builder(this, CHANNEL_ID)
                    .setContentTitle("Sleep timer")
                    .setContentText(text)
                    .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentIntent(pi)
                    .build();
        }
        return new Notification.Builder(this)
                .setContentTitle("Sleep timer")
                .setContentText(text)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentIntent(pi)
                .build();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;
        if (ACTION_HIDE_OVERLAY.equals(action)) {
            removeOverlay();
            abandonAudioFocus();
            stopSelf();
            return START_NOT_STICKY;
        }
        fired = false; // 279 audit: reset so a second timer can fire
        try { startForeground(NOTIF_ID, sleepNotification("Sleep timer is running")); } catch (Exception e) { /* ignore */ }
        try { handler.removeCallbacks(tickR); handler.postDelayed(tickR, CHECK_MS); } catch (Exception e) { /* ignore */ }
        return START_STICKY;
    }

    void fire() {
        fired = true;
        stopPlayback();
        showOverlayIfNeeded("Good night", "Sleep timer finished. Playback stopped.");
        launchMainActivity();
        try {
            getSharedPreferences("ui", MODE_PRIVATE).edit().putLong("sleep_end_ms", 0L).apply();
        } catch (Exception e) { /* ignore */ }
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTIF_ID, sleepNotification("Sleep timer finished"));
        } catch (Exception e) { /* ignore */ }
    }

    void stopPlayback() {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                am.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
                am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE));
                am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE));
                am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_STOP));
                am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_STOP));
            }
        } catch (Exception e) { /* ignore */ }
    }

    void abandonAudioFocus() {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) am.abandonAudioFocus(focusListener);
        } catch (Exception e) { /* ignore */ }
    }

    void showOverlayIfNeeded(String titleText, String msgText) {
        if (overlayView != null) return;
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) return;
        try {
            WindowManager wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
            if (wm == null) return;

            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setGravity(Gravity.CENTER);
            root.setBackgroundColor(0xF010141F);
            root.setPadding(64, 48, 64, 48);
            // Swallow Back: only the button gets out, like the Kids
            // time-up overlay -- Back must not drop him into the app
            // that was playing.
            root.setFocusable(true);
            root.setFocusableInTouchMode(true);
            root.setOnKeyListener(new View.OnKeyListener() {
                @Override public boolean onKey(View v, int keyCode, KeyEvent event) {
                    if (keyCode == KeyEvent.KEYCODE_BACK) return true;
                    return false;
                }
            });

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setPadding(56, 44, 56, 44);
            GradientDrawable cardBg = new GradientDrawable();
            cardBg.setColor(0xFF1B2233);
            cardBg.setCornerRadius(24f);
            cardBg.setStroke(2, 0xFFFFD200);
            card.setBackground(cardBg);

            TextView title = new TextView(this);
            title.setText(titleText);
            title.setTextColor(0xFFFFD200);
            title.setTextSize(34f);
            title.setTypeface(null, Typeface.BOLD);
            title.setGravity(Gravity.CENTER);
            card.addView(title);

            TextView msg = new TextView(this);
            msg.setText(msgText);
            msg.setTextColor(0xFFD0D8E8);
            msg.setTextSize(20f);
            msg.setGravity(Gravity.CENTER);
            msg.setPadding(0, 16, 0, 28);
            card.addView(msg);

            Button btn = new Button(this);
            btn.setText("Back to Home");
            btn.setTextColor(Color.WHITE);
            btn.setTextSize(18f);
            btn.setAllCaps(false);
            btn.setPadding(36, 18, 36, 18);
            GradientDrawable btnBg = new GradientDrawable();
            btnBg.setColor(0xFFD4AF37);
            btnBg.setCornerRadius(16f);
            btn.setBackground(btnBg);
            btn.setFocusable(true);
            btn.setFocusableInTouchMode(true);
            btn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    launchMainActivity();
                    removeOverlay();
                    abandonAudioFocus();
                    stopSelf();
                }
            });
            card.addView(btn);
            root.addView(card);

            int type = Build.VERSION.SDK_INT >= 26
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    type,
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_FULLSCREEN,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.CENTER;
            wm.addView(root, lp);
            overlayView = root;
            btn.requestFocus();
        } catch (Throwable t) {
            overlayView = null;
        }
    }

    void removeOverlay() {
        if (overlayView == null) return;
        try {
            WindowManager wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
            if (wm != null) wm.removeViewImmediate(overlayView);
        } catch (Throwable t) { /* ignore */ }
        overlayView = null;
    }

    void launchMainActivity() {
        try { sendBroadcast(new Intent(PowerService.ACTION_GO_HOME)); } catch (Exception e) { /* ignore */ }
        try {
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP
                    | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            startActivity(i);
        } catch (Exception e) { /* ignore */ }
    }

    @Override public void onDestroy() {
        try { handler.removeCallbacks(tickR); } catch (Exception e) { /* ignore */ }
        removeOverlay();
        abandonAudioFocus();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
