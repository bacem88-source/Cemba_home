package com.bacem.launcher;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** Full-screen top movies & series, opened by tapping the Top picks
 *  widget. Two sections: English and Arabic, from Tubi's trending
 *  feed (no key). Tapping a title opens it in the Tubi app. The
 *  Arabic shelf is what Tubi carries -- mostly English, some
 *  international -- so it can be short; a TMDB key would fill it. */
public class TopPicksActivity extends Activity {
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
        addText("TOP MOVIES & SERIES", 22, Color.rgb(150, 165, 190));
        final TextView rest = addText("Loading top picks...", 29, Color.rgb(220, 228, 240));
        new Thread(new Runnable() {
            @Override public void run() {
                List<Tubi.Title> titles = new ArrayList<Tubi.Title>();
                try {
                    Tubi.Store st = tubiStore();
                    titles = Tubi.fetchHomescreenTitles(st, false, false);
                } catch (Exception e) { titles = new ArrayList<Tubi.Title>(); }
                final List<Tubi.Title> en = new ArrayList<Tubi.Title>();
                final List<Tubi.Title> ar = new ArrayList<Tubi.Title>();
                for (Tubi.Title t : titles) {
                    if (t == null || t.title == null || t.title.length() == 0) continue;
                    if (isArabic(t)) ar.add(t); else en.add(t);
                }
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        col.removeView(rest);
                        if (en.isEmpty() && ar.isEmpty()) {
                            addText("No top picks available right now.", 29, Color.rgb(220, 228, 240));
                            return;
                        }
                        addSection("ENGLISH", en);
                        addSection("ARABIC", ar);
                        if (ar.isEmpty()) {
                            TextView n = addText("No Arabic titles in Tubi's trending feed right now -- the Arabic shelf fills from what Tubi carries.", 22, Color.rgb(150, 165, 190));
                            n.setPadding(0, 24, 0, 0);
                        }
                    }
                });
            }
        }).start();
    }
    void addSection(String name, List<Tubi.Title> list) {
        TextView h = addText(name, 26, Color.rgb(232, 200, 116));
        h.setPadding(0, 28, 0, 10);
        if (list.isEmpty()) {
            addText("Nothing here right now.", 24, Color.rgb(190, 195, 205));
            return;
        }
        for (final Tubi.Title t : list) {
            String kind = t.isMovie() ? "Movie" : "Series";
            String yr = t.year > 0 ? "  (" + t.year + ")" : "";
            TextView row = addText(t.title + yr + "  -  " + kind, 26, Color.WHITE);
            row.setFocusable(true);
            row.setPadding(0, 8, 0, 8);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { openTubi(t.id); }
            });
        }
    }
    void openTubi(String id) {
        try {
            Intent i = Intent.parseUri(Tubi.movieIntentUri(id), Intent.URI_INTENT_SCHEME);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            try {
                Intent i = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(Tubi.movieUrl(id)));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            } catch (Exception e2) { /* nothing to open */ }
        }
    }
    /** Arabic when the title itself is in Arabic script, or the genre
     *  tags say Arabic / Middle Eastern. */
    static boolean isArabic(Tubi.Title t) {
        if (t.title != null) {
            for (int i = 0; i < t.title.length(); i++) {
                char c = t.title.charAt(i);
                if (c >= 0x0600 && c <= 0x06FF) return true;
            }
        }
        if (t.genre != null) {
            String g = t.genre.toLowerCase(java.util.Locale.US);
            if (g.contains("arab")) return true;
        }
        return false;
    }
    Tubi.Store tubiStore() {
        final SharedPreferences sp = getSharedPreferences("tubi", MODE_PRIVATE);
        return new Tubi.Store() {
            public String getString(String k, String d) { try { return sp.getString(k, d); } catch (Throwable t) { return d; } }
            public void putString(String k, String v) { try { sp.edit().putString(k, v).apply(); } catch (Throwable t) { } }
            public long getLong(String k, long d) { try { return sp.getLong(k, d); } catch (Throwable t) { return d; } }
            public void putLong(String k, long v) { try { sp.edit().putLong(k, v).apply(); } catch (Throwable t) { } }
        };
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
