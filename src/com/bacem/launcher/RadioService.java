package com.bacem.launcher;

/** v1.2 (2026-12-11, his ask): background radio -- the radio keeps
 *  playing when he leaves the player screen, and shows in the Now
 *  Playing bar like music does ("Radio - Mosaique FM").
 *
 *  Before this, radio lived in PlayerActivity's VideoView and stopped
 *  the moment he pressed Home or Back, so the Now Playing bar (on
 *  Home) never had anything to show. Playback now lives here, in a
 *  foreground service (mediaPlayback), and a MediaSession publishes
 *  the station name; the bar's existing session feed picks it up.
 *  Pause / Prev / Next on the bar arrive as system media keys routed
 *  to this session; Prev/Next switch stations within the category he
 *  picked from.
 *
 *  Same process as the launcher on purpose: the radio screen and the
 *  bar read the current station straight from the statics below. The
 *  honest limit: if Android kills the launcher process while radio
 *  plays in the background, the radio stops -- still better than
 *  before, when leaving the screen always stopped it.
 *
 *  Audio focus: another app taking focus (YouTube, the sleep timer)
 *  pauses the radio. A transient loss (a notification sound) resumes
 *  when focus returns; a permanent loss stays paused until he presses
 *  play again. */
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.view.KeyEvent;
import android.widget.Toast;

public class RadioService extends Service {
    static final String CHANNEL_ID = "radio";
    static final int NOTIF_ID = 80;
    public static final String ACTION_PLAY = "com.bacem.launcher.RADIO_PLAY";
    public static final String ACTION_TOGGLE = "com.bacem.launcher.RADIO_TOGGLE";
    public static final String ACTION_NEXT = "com.bacem.launcher.RADIO_NEXT";
    public static final String ACTION_PREV = "com.bacem.launcher.RADIO_PREV";
    public static final String ACTION_STOP = "com.bacem.launcher.RADIO_STOP";

    // Station list handed over by LiveTvActivity when a station is
    // picked (same process, so a static holder is enough). Prev/Next
    // walk this list -- the category he picked from.
    static LiveTvActivity.Ch[] pendingList = null;
    static int pendingIndex = 0;

    // What the radio screen and the bar read.
    static String curName = null, curUrl = null, curInit = null, curUa = null, curAlt = null;
    static int curColor = 0xFF1565C0;
    static boolean hasStation = false; // a station is loaded (buffering, playing or paused)
    static boolean playing = false;    // sound is actually coming out
    static boolean wantPlay = false;   // his intent: true after play, false after pause
    static RadioService instance = null;
    // 292 audit: state-change callback for the radio screen, replacing
    // its 500 ms polling of the statics. Statics/session unchanged, so
    // the Now Playing bar arbitration is untouched.
    interface Listener { void onRadioChanged(); }
    private static volatile Listener listener = null;
    static void setListener(Listener l) { listener = l; }
    static void notifyChanged() {
        Listener l = listener;
        if (l != null) { try { l.onRadioChanged(); } catch (Exception e) {} }
    }

    LiveTvActivity.Ch[] stations = null;
    int index = 0;
    MediaPlayer mp = null;
    MediaSession session = null;
    boolean prepared = false;
    int altIdx = 0;
    boolean pausedByFocus = false;

    AudioManager.OnAudioFocusChangeListener focusListener = new AudioManager.OnAudioFocusChangeListener() {
        @Override public void onAudioFocusChange(int change) {
            if (change == AudioManager.AUDIOFOCUS_LOSS) {
                // Permanent loss (YouTube opened, sleep timer): pause
                // and stay paused until he presses play again.
                pausedByFocus = false;
                pauseInternal();
            } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                    || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
                if (wantPlay) { pausedByFocus = true; pauseInternal(); }
            } else if (change == AudioManager.AUDIOFOCUS_GAIN) {
                if (pausedByFocus) { pausedByFocus = false; resumeInternal(); }
            }
        }
    };

    /** Send a command, directly when the service is already running
     *  (instant, same process), else by starting it. */
    static void command(Context ctx, String action, Intent extras) {
        RadioService s = instance;
        if (s != null) {
            try { s.handle(action, extras); return; } catch (Exception e) { /* fall through to intent */ }
        }
        Intent i = new Intent(ctx, RadioService.class);
        i.setAction(action);
        if (extras != null && extras.getExtras() != null) i.putExtras(extras.getExtras());
        try {
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i);
            else ctx.startService(i);
        } catch (Exception e) { /* background start refused; nothing to do */ }
    }

    @Override public void onCreate() {
        super.onCreate();
        instance = this;
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null) {
                    NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Radio",
                            NotificationManager.IMPORTANCE_LOW);
                    ch.setDescription("Background radio");
                    nm.createNotificationChannel(ch);
                }
            }
        } catch (Exception e) { /* ignore */ }
        try {
            session = new MediaSession(this, "CembaRadio");
            session.setCallback(new MediaSession.Callback() {
                @Override public void onPlay() { resumeInternal(); }
                @Override public void onPause() { pausedByFocus = false; pauseInternal(); }
                @Override public void onSkipToNext() { step(1); }
                @Override public void onSkipToPrevious() { step(-1); }
                @Override public void onStop() { stopRadio(); }
            });
            session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS
                    | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
            // Media buttons when the process is gone: restart the
            // service with the key event; onStartCommand handles it.
            Intent mb = new Intent(this, RadioService.class);
            mb.setAction(Intent.ACTION_MEDIA_BUTTON);
            session.setMediaButtonReceiver(PendingIntent.getService(this, 82, mb,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            session.setActive(true);
        } catch (Exception e) { session = null; }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            KeyEvent ke = (KeyEvent) intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT);
            if (ke != null && ke.getAction() == KeyEvent.ACTION_DOWN) {
                int code = ke.getKeyCode();
                if (code == KeyEvent.KEYCODE_MEDIA_PLAY) resumeInternal();
                else if (code == KeyEvent.KEYCODE_MEDIA_PAUSE) { pausedByFocus = false; pauseInternal(); }
                else if (code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) toggleInternal();
                else if (code == KeyEvent.KEYCODE_MEDIA_NEXT) step(1);
                else if (code == KeyEvent.KEYCODE_MEDIA_PREVIOUS) step(-1);
                else if (code == KeyEvent.KEYCODE_MEDIA_STOP) stopRadio();
            } else if (intent.getAction() != null) {
                handle(intent.getAction(), intent);
            }
        }
        return START_NOT_STICKY;
    }

    void handle(String action, Intent extras) {
        if (ACTION_PLAY.equals(action)) {
            if (pendingList != null && pendingList.length > 0) {
                stations = pendingList;
                index = pendingIndex;
                pendingList = null;
                playStation(stations, index);
            } else if (extras != null && extras.getStringExtra("url") != null) {
                // No list handed over (should not happen from the guide):
                // a one-station list from the extras, Prev/Next do nothing.
                LiveTvActivity.Ch c = new LiveTvActivity.Ch(
                        extras.getStringExtra("name"), "", extras.getStringExtra("url"),
                        extras.getIntExtra("color", 0xFF1565C0), 0,
                        extras.getStringExtra("init"), 7,
                        extras.getStringExtra("ua")).alt(extras.getStringExtra("alt"));
                stations = new LiveTvActivity.Ch[] { c };
                index = 0;
                playStation(stations, 0);
            } else if (hasStation) {
                resumeInternal();
            }
        } else if (ACTION_TOGGLE.equals(action)) {
            toggleInternal();
        } else if (ACTION_NEXT.equals(action)) {
            step(1);
        } else if (ACTION_PREV.equals(action)) {
            step(-1);
        } else if (ACTION_STOP.equals(action)) {
            stopRadio();
        }
    }

    void playStation(LiveTvActivity.Ch[] list, int idx) {
        if (list == null || list.length == 0) return;
        stations = list;
        index = Logic.radioStep(idx, list.length, 0);
        LiveTvActivity.Ch c = list[index];
        boolean sameStream = hasStation && c.url != null && c.url.equals(curUrl) && mp != null;
        curName = c.name;
        curUrl = c.url;
        curInit = c.init;
        curColor = c.color;
        curUa = c.ua != null ? c.ua : LiveTvActivity.DESK_UA;
        curAlt = c.alt;
        hasStation = true;
        wantPlay = true;
        pausedByFocus = false;
        goForeground();
        if (sameStream) {
            // He picked the station that is already loaded: no restart,
            // just make sure it is playing.
            requestFocus();
            if (prepared && !playing) startPlayer();
        } else {
            altIdx = 0;
            startStream(c.url);
        }
        updateSession();
        updateNotification();
    }

    void step(int delta) {
        if (stations == null || stations.length <= 1) return;
        playStation(stations, Logic.radioStep(index, stations.length, delta));
    }

    void toggleInternal() {
        if (!hasStation) return;
        if (wantPlay) { pausedByFocus = false; pauseInternal(); }
        else resumeInternal();
    }

    void pauseInternal() {
        wantPlay = false;
        if (mp != null && playing) {
            try { mp.pause(); } catch (Exception e) { /* ignore */ }
        }
        playing = false;
        updateSession();
        updateNotification();
    }

    void resumeInternal() {
        if (!hasStation) return;
        wantPlay = true;
        pausedByFocus = false;
        goForeground();
        requestFocus();
        if (mp == null) {
            altIdx = 0;
            startStream(curUrl);
        } else if (prepared && !playing) {
            startPlayer();
        }
        updateSession();
        updateNotification();
    }

    void stopRadio() {
        releasePlayer();
        hasStation = false;
        playing = false;
        wantPlay = false;
        pausedByFocus = false;
        curName = null;
        curUrl = null;
        updateSession();
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) am.abandonAudioFocus(focusListener);
        } catch (Exception e) { /* ignore */ }
        try { stopForeground(true); } catch (Exception e) { /* ignore */ }
        stopSelf();
    }

    // 280: radio loading timeout -- stall moves to next link.
    final android.os.Handler loadHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    final Runnable loadTimeout = new Runnable() {
        @Override public void run() { if (!prepared && !tryNextAlt()) onStreamError(); }
    };
    boolean tryNextAlt() {
        if (curAlt == null) return false;
        String[] parts = curAlt.split("\n");
        while (altIdx < parts.length) {
            String next = parts[altIdx++].trim();
            if (next.length() > 0) { startStream(next); return true; }
        }
        return false;
    }

    void startStream(String url) {
        releasePlayer();
        prepared = false;
        playing = false;
        if (url == null) { onStreamError(); return; }
        requestFocus();
        try {
            mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());
            try { mp.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK); } catch (Exception e) { /* ignore */ }
            if (curUa != null && curUa.length() > 0) {
                // Radio always sends a desktop browser UA: Shoutcast /
                // Icecast servers answer "ICY 200 OK" otherwise and
                // MediaPlayer errors out (see LiveTvActivity kind 7).
                java.util.HashMap<String, String> headers = new java.util.HashMap<String, String>();
                headers.put("User-Agent", curUa);
                mp.setDataSource(this, Uri.parse(url), headers);
            } else {
                mp.setDataSource(this, Uri.parse(url));
            }
            mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer player) {
                    prepared = true;
                    if (wantPlay) startPlayer();
                    updateSession();
                    updateNotification();
                }
            });
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer player, int what, int extra) {
                    // Alternate stream first, like the old player did.
                    // 278 audit P0: curAlt can hold many links, one
                    // per line -- split and try each in turn.
                    if (tryNextAlt()) return true;
                    onStreamError();
                    return true;
                }
            });
            loadHandler.removeCallbacks(loadTimeout);
            loadHandler.postDelayed(loadTimeout, 10000);
            mp.prepareAsync();
        } catch (Exception e) {
            // 281 audit: cancel the pending timeout, try the next link.
            loadHandler.removeCallbacks(loadTimeout);
            if (!tryNextAlt()) onStreamError();
        }
    }

    void startPlayer() {
        if (mp == null || !prepared) return;
        try {
            mp.start();
            playing = true;
        } catch (Exception e) {
            playing = false;
        }
        updateSession();
        updateNotification();
    }

    void releasePlayer() {
        if (mp != null) {
            try { mp.stop(); } catch (Exception e) { /* ignore */ }
            try { mp.release(); } catch (Exception e) { /* ignore */ }
            mp = null;
        }
        prepared = false;
        playing = false;
    }

    void onStreamError() {
        try { Toast.makeText(this, "Stream unavailable right now", Toast.LENGTH_SHORT).show(); }
        catch (Exception e) { /* ignore */ }
        stopRadio();
    }

    void requestFocus() {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) am.requestAudioFocus(focusListener,
                    AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        } catch (Exception e) { /* ignore */ }
    }

    void goForeground() {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIF_ID, radioNotification(),
                        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(NOTIF_ID, radioNotification());
            }
        } catch (Exception e) { /* ignore */ }
    }

    void updateNotification() {
        if (!hasStation) return;
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTIF_ID, radioNotification());
        } catch (Exception e) { /* ignore */ }
    }

    Notification radioNotification() {
        Intent open = new Intent(this, PlayerActivity.class);
        open.putExtra("radio", true);
        open.putExtra("name", curName);
        open.putExtra("url", curUrl);
        open.putExtra("color", curColor);
        open.putExtra("init", curInit);
        open.putExtra("ua", curUa);
        open.putExtra("alt", curAlt);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent contentPi = PendingIntent.getActivity(this, 81, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        b.setContentTitle(curName != null ? curName : "Radio")
                .setContentText(wantPlay ? "Radio" : "Radio - paused")
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentIntent(contentPi)
                .setOngoing(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC);
        b.addAction(action(android.R.drawable.ic_media_previous, "Previous", ACTION_PREV, 83));
        b.addAction(action(wantPlay ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
                wantPlay ? "Pause" : "Play", ACTION_TOGGLE, 84));
        b.addAction(action(android.R.drawable.ic_media_next, "Next", ACTION_NEXT, 85));
        if (session != null) {
            b.setStyle(new Notification.MediaStyle()
                    .setMediaSession(session.getSessionToken())
                    .setShowActionsInCompactView(0, 1, 2));
        }
        return b.build();
    }

    Notification.Action action(int icon, String title, String act, int req) {
        Intent i = new Intent(this, RadioService.class);
        i.setAction(act);
        PendingIntent pi = PendingIntent.getService(this, req, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Action.Builder(icon, title, pi).build();
    }

    void updateSession() {
        if (session == null) { notifyChanged(); return; }
        try {
            if (hasStation && curName != null) {
                session.setMetadata(new MediaMetadata.Builder()
                        .putString(MediaMetadata.METADATA_KEY_TITLE, curName)
                        .putString(MediaMetadata.METADATA_KEY_ARTIST, "Radio")
                        .build());
            }
            int state = !hasStation ? PlaybackState.STATE_STOPPED
                    : wantPlay ? PlaybackState.STATE_PLAYING
                    : PlaybackState.STATE_PAUSED;
            session.setPlaybackState(new PlaybackState.Builder()
                    .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE
                            | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_STOP
                            | PlaybackState.ACTION_SKIP_TO_NEXT
                            | PlaybackState.ACTION_SKIP_TO_PREVIOUS)
                    .setState(state, 0, wantPlay ? 1.0f : 0.0f)
                    .build());
            session.setActive(hasStation);
        } catch (Exception e) { /* ignore */ }
        notifyChanged();
    }

    @Override public void onDestroy() {
        releasePlayer();
        hasStation = false;
        playing = false;
        if (session != null) {
            try { session.setActive(false); session.release(); } catch (Exception e) { /* ignore */ }
            session = null;
        }
        if (instance == this) instance = null;
        notifyChanged();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
