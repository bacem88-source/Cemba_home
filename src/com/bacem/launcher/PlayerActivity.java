package com.bacem.launcher;

/** Minimal full-screen HLS player for the guide's free-playlist channels:
 *  framework VideoView (MediaPlayer, no new dependency). OK pauses/resumes,
 *  Back stops and exits. */
import android.app.Activity;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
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
        vv = new VideoView(this);
        root.addView(vv, new FrameLayout.LayoutParams(-1, -1));
        status = new TextView(this);
        status.setText((name != null ? name : "Live") + "\nLoading\u2026");
        status.setTextColor(Color.WHITE);
        status.setTextSize(24);
        status.setGravity(Gravity.CENTER);
        root.addView(status, new FrameLayout.LayoutParams(-1, -1));
        if (isRadio) {
            // v1.1: radio screen -- a big round logo (station initials
            // in the station colour, same as its card), the station
            // name, animated equalizer bars, and the pause hint. The
            // VideoView stays black behind it (audio has no video).
            radioLayout = new android.widget.LinearLayout(this);
            radioLayout.setOrientation(android.widget.LinearLayout.VERTICAL);
            radioLayout.setGravity(Gravity.CENTER);
            radioLayout.setVisibility(View.GONE);
            int pad = dp(24);
            radioLayout.setPadding(pad, pad, pad, pad);
            // Logo: initials in a coloured circle.
            TextView logo = new TextView(this);
            logo.setText(stInit != null && stInit.length() > 0 ? stInit : "?");
            logo.setTextColor(Color.WHITE);
            logo.setTextSize(64);
            logo.setTypeface(logo.getTypeface(), android.graphics.Typeface.BOLD);
            logo.setGravity(Gravity.CENTER);
            android.graphics.drawable.GradientDrawable circle =
                new android.graphics.drawable.GradientDrawable();
            circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            circle.setColor(stColor);
            logo.setBackground(circle);
            int logoSize = dp(200);
            android.widget.LinearLayout.LayoutParams llp =
                new android.widget.LinearLayout.LayoutParams(logoSize, logoSize);
            llp.gravity = Gravity.CENTER;
            radioLayout.addView(logo, llp);
            // Station name.
            TextView rname = new TextView(this);
            rname.setText(name != null ? name : "Radio");
            rname.setTextColor(Color.WHITE);
            rname.setTextSize(32);
            rname.setTypeface(rname.getTypeface(), android.graphics.Typeface.BOLD);
            rname.setGravity(Gravity.CENTER);
            android.widget.LinearLayout.LayoutParams nlp =
                new android.widget.LinearLayout.LayoutParams(-2, -2);
            nlp.topMargin = dp(28);
            nlp.gravity = Gravity.CENTER;
            radioLayout.addView(rname, nlp);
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
        if (ua != null && ua.length() > 0) {
            // v3.66: some CDNs (L'Equipe) only answer a desktop browser UA.
            java.util.HashMap<String, String> headers = new java.util.HashMap<String, String>();
            headers.put("User-Agent", ua);
            vv.setVideoURI(Uri.parse(url), headers);
        } else {
            vv.setVideoURI(Uri.parse(url));
        }
        vv.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override public void onPrepared(MediaPlayer mp) {
                if (isRadio) {
                    // v1.1: show the radio screen (logo + name +
                    // equalizer) and start the bars moving.
                    status.setVisibility(View.GONE);
                    if (radioLayout != null) radioLayout.setVisibility(View.VISIBLE);
                    if (eq != null) eq.start();
                } else {
                    status.setVisibility(View.GONE);
                }
                vv.start();
            }
        });
        vv.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override public boolean onError(MediaPlayer mp, int what, int extra) {
                // v1.1: fallback -- if this station has an alternate
                // stream and we have not tried it yet, try it before
                // giving up (his ask 2026-11-29: check other links).
                if (altUrl != null && !triedAlt) {
                    triedAlt = true;
                    status.setText((playName != null ? playName : "Radio") + "\nTrying another link\u2026");
                    status.setVisibility(View.VISIBLE);
                    if (radioLayout != null) radioLayout.setVisibility(View.GONE);
                    if (eq != null) eq.stop();
                    if (playUa != null && playUa.length() > 0) {
                        java.util.HashMap<String, String> headers = new java.util.HashMap<String, String>();
                        headers.put("User-Agent", playUa);
                        vv.setVideoURI(Uri.parse(altUrl), headers);
                    } else {
                        vv.setVideoURI(Uri.parse(altUrl));
                    }
                    return true;
                }
                toast("Stream unavailable right now");
                finish();
                return true;
            }
        });
        vv.requestFocus();
    }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) {
            if (vv.isPlaying()) {
                vv.pause();
                if (isRadio) {
                    if (eq != null) eq.stop();
                    if (radioHint != null) radioHint.setText("Paused \u2014 press OK to resume");
                } else {
                    status.setText("Paused \u2014 press OK to resume");
                    status.setVisibility(View.VISIBLE);
                }
            } else {
                if (isRadio) {
                    if (eq != null) eq.start();
                    if (radioHint != null) radioHint.setText("\u266B Radio \u2014 press OK to pause");
                } else {
                    status.setVisibility(View.GONE);
                }
                vv.start();
            }
            return true;
        }
        return super.onKeyDown(code, e);
    }

    @Override protected void onPause() {
        super.onPause();
        if (eq != null) eq.stop();
        if (vv != null) vv.pause();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        if (eq != null) eq.stop();
        if (vv != null) vv.stopPlayback();
    }

    int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
