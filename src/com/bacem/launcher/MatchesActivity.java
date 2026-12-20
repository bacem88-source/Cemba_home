package com.bacem.launcher;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;

/** Full-screen list of today's football matches, opened by tapping the
 *  Matches widget. Grouped by league, kick-off time in Toronto time. */
public class MatchesActivity extends Activity {
    LinearLayout col;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        // 276 (his photo): stadium background on the Matches page
        // too, darkened so the scores stay readable.
        android.widget.FrameLayout frame = new android.widget.FrameLayout(this);
        android.widget.ImageView bg = new android.widget.ImageView(this);
        bg.setImageResource(R.drawable.bg_football);
        bg.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        frame.addView(bg, new android.widget.FrameLayout.LayoutParams(-1, -1));
        android.view.View dim = new android.view.View(this);
        dim.setBackgroundColor(Color.argb(165, 6, 10, 18));
        frame.addView(dim, new android.widget.FrameLayout.LayoutParams(-1, -1));
        ScrollView sv = new ScrollView(this);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(90, 60, 90, 60);
        sv.addView(col);
        frame.addView(sv, new android.widget.FrameLayout.LayoutParams(-1, -1));
        setContentView(frame);
        addText("MATCHES TODAY", 22, Color.rgb(150, 165, 190));
        final TextView rest = addText("Loading matches...", 29, Color.rgb(220, 228, 240));
        new Thread(new Runnable() {
            @Override public void run() {
                final List<Matches.Match> ms = Matches.fetchToday();
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (ms == null || ms.isEmpty()) {
                            rest.setText("No matches available today.");
                            return;
                        }
                        rest.setText("Tap a match to watch");
                        // 276 (his ask): Tunisian section always
                        // first; say it when there is no match.
                        boolean hasTunisian = false;
                        for (Matches.Match m : ms)
                            if (m.league.toLowerCase().contains("tunis")) hasTunisian = true;
                        if (!hasTunisian) {
                            addText("TUNISIAN LIGUE 1", 20, Color.rgb(150, 200, 255));
                            addText("No Tunisian matches today", 27, Color.rgb(200, 208, 220));
                        }
                        String lastLeague = "";
                        for (final Matches.Match m : ms) {
                            if (!m.league.equals(lastLeague)) {
                                addText(m.league.toUpperCase(), 20, Color.rgb(150, 200, 255));
                                lastLeague = m.league;
                            }
                            TextView row = addText(Matches.lineFor(m)
                                + "   -   Watch: " + Matches.watchFor(m.league), 27, Color.rgb(230, 236, 245));
                            row.setFocusable(true);
                            row.setPadding(16, 10, 16, 10);
                            row.setOnClickListener(new android.view.View.OnClickListener() {
                                @Override public void onClick(android.view.View v) { watchDialog(m); }
                            });
                        }
                    }
                });
            }
        }).start();
    }
    void watchDialog(final Matches.Match m) {
        final String[] opts = Matches.watchOptions(m.league);
        new android.app.AlertDialog.Builder(this)
            .setTitle(Matches.lineFor(m) + "\nWhere to watch")
            .setItems(opts, new android.content.DialogInterface.OnClickListener() {
                @Override public void onClick(android.content.DialogInterface d, int w) {
                    String pick = opts[w];
                    try {
                        if (pick.startsWith("Drama Live")) {
                            android.content.Intent li = getPackageManager()
                                .getLaunchIntentForPackage("com.sneig.livedrama");
                            if (li != null) { startActivity(li); return; }
                            android.widget.Toast.makeText(MatchesActivity.this,
                                "Drama Live not installed - Downloader code 9397034",
                                android.widget.Toast.LENGTH_LONG).show();
                            return;
                        }
                        android.content.Intent i = new android.content.Intent();
                        i.setClassName("com.bacem.launcher", "com.bacem.launcher.LiveTvActivity");
                        i.putExtra("play_name", pick);
                        startActivity(i);
                    } catch (Exception e) {}
                }
            }).show();
    }
    TextView addText(String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.35f);
        col.addView(t);
        return t;
    }
}
