package com.bacem.launcher;

/** Minimal full-screen HLS player for the guide's free-playlist channels:
 *  framework VideoView (MediaPlayer, no new dependency). OK pauses/resumes,
 *  Back stops and exits.
 *
 *  Radio is different since v1.2 (2026-12-11, his ask): playback lives
 *  in RadioService so it keeps playing in the background and shows in
 *  the Now Playing bar. This activity is then just the radio screen
 *  (logo, name, equalizer) controlling the service -- leaving the
 *  screen no longer stops the radio. Before that, radio played in the
 *  VideoView here and onPause paused it, so Home/Back always killed
 *  it; that path is gone for radio, kept for the HLS channels. */
import android.app.Activity;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

public class PlayerActivity extends Activity {
    VideoView vv;
    TextView status;
    boolean isRadio = false;
    String altUrl = null;
    boolean triedAlt = false;
    String playName = null;
    String playUa = null;
    EqView eq = null;
    android.widget.LinearLayout radioLayout = null;
    TextView radioHint = null;
    TextView radioLogo = null;
    TextView radioName = null;
    // v1.2 background radio: this screen expects a station in the
    // service; if the service loses it (stream dead, stopped), the
    // screen closes itself, like the old player finished on error.
    boolean expectStation = false;
    boolean sawStation = false; // 292: cold service start is async; only close after a station was seen
    // 292 audit: callback instead of 500 ms polling (see RadioService).
    final RadioService.Listener radioListener = new RadioService.Listener() {
        @Override public void onRadioChanged() {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (expectStation && sawStation && !RadioService.hasStation) { finish(); return; }
                    syncRadioUi();
                }
            });
        }
    };
    // code 259: loading timeout -- a feed that stalls without erroring
    // never triggered the alt fallback (beIN 5 loading forever on his
    // brother's box, 2026-12-19).
    // 299 full resolver: queue = cached working link, primary, alts
    // (deduped, web pages removed); fast 7s timeout per link; on
    // failure auto next; official WebView page last; the link that
    // prepares is cached per channel for next time.
    boolean prepared = false;
    String[] queue = new String[0];
    int queueIdx = -1;
    String curUrl = null;
    String webUrl = null;
    boolean unavailable = false; // 300: Retry screen, no white Cookies page
    Handler loadHandler = new Handler(Looper.getMainLooper());
    Runnable loadTimeout = new Runnable() {
        @Override public void run() {
            if (!prepared && !tryNextAlt()) giveUp();
        }
    };
    void playUrl(String u) {
        curUrl = u;
        prepared = false;
        status.setText((playName != null ? playName : "Live")
            + (queueIdx > 0 ? "\nTrying another link\u2026" : "\nLoading\u2026"));
        status.setVisibility(View.VISIBLE);
        if (playUa != null && playUa.length() > 0) {
            java.util.HashMap<String, String> headers = new java.util.HashMap<String, String>();
            headers.put("User-Agent", playUa);
            vv.setVideoURI(Uri.parse(u), headers);
        } else {
            vv.setVideoURI(Uri.parse(u));
        }
        loadHandler.removeCallbacks(loadTimeout);
        loadHandler.postDelayed(loadTimeout, 7000);
    }
    boolean tryNextAlt() {
        if (queueIdx + 1 >= queue.length) return false;
        queueIdx++;
        playUrl(queue[queueIdx]);
        return true;
    }
    void giveUp() {
        loadHandler.removeCallbacks(loadTimeout);
        // Cached link proved dead too: forget it so next open starts
        // from the primary again.
        if (playName != null) getSharedPreferences("resolver", MODE_PRIVATE)
            .edit().remove(playName).apply();
        if (webUrl != null && !(Logic.noYoutubeFallback(playName) && Logic.isYoutube(webUrl))) {
            toast("Opening official player\u2026");
            android.content.Intent i = new android.content.Intent(this, WebViewActivity.class);
            i.putExtra("url", webUrl);
            i.putExtra("name", playName);
            startActivity(i);
        } else {
            // 300: temporarily unavailable + Retry (OK retries, Back exits)
            unavailable = true;
            if (vv != null) vv.stopPlayback();
            status.setText((playName != null ? playName : "Live")
                + "\nTemporarily unavailable\n\nPress OK to Retry");
            status.setVisibility(View.VISIBLE);
            return;
        }
        finish();
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        String url = getIntent().getStringExtra("url");
        String name = getIntent().getStringExtra("name");
        String ua = getIntent().getStringExtra("ua");
        isRadio = getIntent().getBooleanExtra("radio", false);
        altUrl = getIntent().getStringExtra("alt");
        playName = name;
        playUa = ua;
        int stColor = getIntent().getIntExtra("color", 0xFF1565C0);
        String stInit = getIntent().getStringExtra("init");
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        if (!isRadio) {
            vv = new VideoView(this);
            root.addView(vv, new FrameLayout.LayoutParams(-1, -1));
        }
        status = new TextView(this);
        status.setText((name != null ? name : "Live") + "\nLoading\u2026");
        status.setTextColor(Color.WHITE);
        status.setTextSize(24);
        status.setGravity(Gravity.CENTER);
        root.addView(status, new FrameLayout.LayoutParams(-1, -1));
        if (isRadio) {
            // v1.1: radio screen -- a big round logo (station initials
            // in the station colour, same as its card), the station
            // name, animated equalizer bars, and the pause hint.
            radioLayout = new android.widget.LinearLayout(this);
            radioLayout.setOrientation(android.widget.LinearLayout.VERTICAL);
            radioLayout.setGravity(Gravity.CENTER);
            int pad = dp(24);
            radioLayout.setPadding(pad, pad, pad, pad);
            // Logo: initials in a coloured circle.
            radioLogo = new TextView(this);
            radioLogo.setText(stInit != null && stInit.length() > 0 ? stInit : "?");
            radioLogo.setTextColor(Color.WHITE);
            radioLogo.setTextSize(64);
            radioLogo.setTypeface(radioLogo.getTypeface(), android.graphics.Typeface.BOLD);
            radioLogo.setGravity(Gravity.CENTER);
            android.graphics.drawable.GradientDrawable circle =
                new android.graphics.drawable.GradientDrawable();
            circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            circle.setColor(stColor);
            radioLogo.setBackground(circle);
            int logoSize = dp(200);
            android.widget.LinearLayout.LayoutParams llp =
                new android.widget.LinearLayout.LayoutParams(logoSize, logoSize);
            llp.gravity = Gravity.CENTER;
            radioLayout.addView(radioLogo, llp);
            // Station name.
            radioName = new TextView(this);
            radioName.setText(name != null ? name : "Radio");
            radioName.setTextColor(Color.WHITE);
            radioName.setTextSize(32);
            radioName.setTypeface(radioName.getTypeface(), android.graphics.Typeface.BOLD);
            radioName.setGravity(Gravity.CENTER);
            android.widget.LinearLayout.LayoutParams nlp =
                new android.widget.LinearLayout.LayoutParams(-2, -2);
            nlp.topMargin = dp(28);
            nlp.gravity = Gravity.CENTER;
            radioLayout.addView(radioName, nlp);
            // Animated equalizer.
            eq = new EqView(this);
            eq.setBarColor(0xFFFFD200);
            android.widget.LinearLayout.LayoutParams elp =
                new android.widget.LinearLayout.LayoutParams(dp(420), dp(90));
            elp.topMargin = dp(36);
            elp.gravity = Gravity.CENTER;
            radioLayout.addView(eq, elp);
            // Hint.
            radioHint = new TextView(this);
            radioHint.setText("\u266B Radio \u2014 press OK to pause");
            radioHint.setTextColor(Color.rgb(175, 180, 200));
            radioHint.setTextSize(20);
            radioHint.setGravity(Gravity.CENTER);
            android.widget.LinearLayout.LayoutParams hlp =
                new android.widget.LinearLayout.LayoutParams(-2, -2);
            hlp.topMargin = dp(28);
            hlp.gravity = Gravity.CENTER;
            radioLayout.addView(radioHint, hlp);
            root.addView(radioLayout, new FrameLayout.LayoutParams(-1, -1));
        }
        setContentView(root);
        if (url == null) { toast("No stream"); finish(); return; }
        if (isRadio) {
            // v1.2: hand the station to RadioService. "play" is set when
            // he picked the station in the guide; without it (opened
            // from the Now Playing bar or the notification) the service
            // already has the station and this screen just shows it.
            status.setVisibility(View.GONE);
            boolean play = getIntent().getBooleanExtra("play", false);
            if (play || !RadioService.hasStation) {
                RadioService.command(this, RadioService.ACTION_PLAY, getIntent());
            }
            expectStation = true;
            syncRadioUi();
            return;
        }
        // 299 resolver queue (Logic.streamQueue, tested): cached
        // working link first, then primary + alts; web-page alts and
        // the official entry become the WebView fallback, last.
        String cached = name != null
            ? getSharedPreferences("resolver", MODE_PRIVATE).getString(name, null) : null;
        queue = Logic.streamQueue(cached, url, altUrl);
        webUrl = Logic.webFallback(altUrl, getIntent().getStringExtra("web"));
        if (Logic.noYoutubeFallback(name) && Logic.isYoutube(webUrl)) webUrl = null;
        if (queue.length == 0) { giveUp(); return; }
        queueIdx = 0;
        playUrl(queue[0]);
        vv.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override public void onPrepared(MediaPlayer mp) {
                prepared = true;
                loadHandler.removeCallbacks(loadTimeout);
                if (playName != null && curUrl != null)
                    getSharedPreferences("resolver", MODE_PRIVATE)
                        .edit().putString(playName, curUrl).apply();
                status.setVisibility(View.GONE);
                vv.start();
            }
        });
        vv.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override public boolean onError(MediaPlayer mp, int what, int extra) {
                // v1.1: fallback -- if this channel has an alternate
                // stream and we have not tried it yet, try it before
                // giving up (his ask 2026-11-29: check other links).
                // 244: keep retrying different links (his ask) --
                // alt carries several URLs, one per line.
                // code 259: same path as the loading timeout.
                if (tryNextAlt()) return true;
                android.util.Log.w("CembaPlayer", "Stream unavailable what=" + what + " extra=" + extra);
                giveUp();
                return true;
            }
        });
        vv.requestFocus();
    }

    /** v1.2: the radio screen mirrors RadioService -- station name and
     *  logo (Prev/Next can change them from the bar), equalizer moving
     *  only while sound is coming out, hint for the OK key. */
    void syncRadioUi() {
        if (!isRadio) return;
        if (RadioService.hasStation) {
            sawStation = true;
            if (radioName != null && RadioService.curName != null)
                radioName.setText(RadioService.curName);
            if (radioLogo != null) {
                radioLogo.setText(RadioService.curInit != null && RadioService.curInit.length() > 0
                        ? RadioService.curInit : "?");
                android.graphics.drawable.GradientDrawable circle =
                    new android.graphics.drawable.GradientDrawable();
                circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
                circle.setColor(RadioService.curColor);
                radioLogo.setBackground(circle);
            }
        }
        boolean playing = RadioService.playing;
        if (eq != null) { if (playing) eq.start(); else eq.stop(); }
        if (radioHint != null) {
            radioHint.setText(RadioService.playing || (RadioService.hasStation && RadioService.wantPlay)
                    ? "\u266B Radio \u2014 press OK to pause"
                    : "Paused \u2014 press OK to resume");
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (!isRadio) return;
        RadioService.setListener(radioListener);
        // The stream died or the radio was stopped while away: close
        // the screen, like the old player finished on error.
        if (expectStation && sawStation && !RadioService.hasStation) { finish(); return; }
        syncRadioUi();
    }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) {
            if (isRadio) {
                // v1.2: OK pauses/resumes the background radio. Leaving
                // the screen (Back/Home) keeps it playing.
                RadioService.command(this, RadioService.ACTION_TOGGLE, null);
                syncRadioUi();
                return true;
            }
            if (unavailable) {
                unavailable = false; queueIdx = 0;
                if (queue.length > 0) playUrl(queue[0]);
                return true;
            }
            if (vv.isPlaying()) {
                vv.pause();
                status.setText("Paused \u2014 press OK to resume");
                status.setVisibility(View.VISIBLE);
            } else {
                status.setVisibility(View.GONE);
                vv.start();
            }
            return true;
        }
        return super.onKeyDown(code, e);
    }

    @Override protected void onPause() {
        super.onPause();
        if (eq != null) eq.stop();
        RadioService.setListener(null);
        // v1.2: radio keeps playing in RadioService when this screen
        // goes away -- only the HLS player pauses here.
        if (!isRadio && vv != null) vv.pause();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        loadHandler.removeCallbacks(loadTimeout);
        if (eq != null) eq.stop();
        RadioService.setListener(null);
        if (!isRadio && vv != null) vv.stopPlayback();
    }

    int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
