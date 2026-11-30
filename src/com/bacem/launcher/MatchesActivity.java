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
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Color.rgb(10, 14, 22));
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(90, 60, 90, 60);
        sv.addView(col);
        setContentView(sv);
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
                        StringBuilder sb = new StringBuilder();
                        String lastLeague = "";
                        for (Matches.Match m : ms) {
                            if (!m.league.equals(lastLeague)) {
                                if (sb.length() > 0) sb.append("\n");
                                sb.append(m.league.toUpperCase()).append("\n");
                                lastLeague = m.league;
                            }
                            sb.append(Matches.lineFor(m)).append("\n");
                        }
                        rest.setText(sb.toString());
                    }
                });
            }
        }).start();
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
