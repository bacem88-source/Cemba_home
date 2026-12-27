package com.bacem.launcher;

/** 293: first MainActivity split -- Kids Games panel (our own games,
 *  picture-only cards) moved out unchanged. History: v1.1 Android
 *  games grid for Jannah; 285 removed those 9, only our games remain
 *  (3ark 7ouwem + Dancing, embedded in assets/games, picture only,
 *  no text under the picture -- his call 2026-12-25). */
import android.content.Intent;
import android.graphics.Color;
import android.view.KeyEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

class KidsGamesPanel {
static void fill(MainActivity host) {
    if (host.kidsGamesPanel == null) return;
    host.kidsGamesPanel.removeAllViews();
    host.firstKidsGameCard = null;
    TextView title = new TextView(host);
    title.setText("Games");
    title.setTextColor(Color.WHITE);
    title.setTextSize(28);
    title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
    title.setPadding(host.dp(16), host.dp(8), host.dp(16), host.dp(12));
    host.kidsGamesPanel.addView(title);
    LinearLayout row = host.newRow();
    host.kidsGamesPanel.addView(row);
    // Picture only, no text under it (his call 2026-12-25). The
    // content description is accessibility/headline only.
    // 289: 3ark 7ouwem v14 (remote special Down+OK/double-OK, HUD bars, single moving hand; v13 recoverable).
    View fight = card(host, R.drawable.game_3ark, "3ark 7ouwem", new Runnable() {
        @Override public void run() {
            Intent i = new Intent(host, WebViewActivity.class);
            i.putExtra("url", "file:///android_asset/games/3ark7ouwem.html");
            i.putExtra("name", "3ark 7ouwem");
            i.putExtra("game", true);
            i.putExtra("asset", "3ark7ouwem.html.gz");
            host.startActivity(i);
        }
    });
    row.addView(fight);
    host.firstKidsGameCard = fight;
    // 291: Back one step in games + root-exit (WebViewActivity), 3ark v16, Dancing v10 root-exit. 290: rhythm/dancing v10 TV-remote replacement (Instinct; Android 6 WebView D-pad/OK passed, physical box test owed; v9 recoverable in previews/rhythm-v10). 288 was v9, 287 was v2.
    // Old placeholder kept in history above: toast coming soon.
    row.addView(card(host, R.drawable.game_dancing, "Dancing game", new Runnable() {
        @Override public void run() {
            Intent i = new Intent(host, WebViewActivity.class);
            i.putExtra("url", "file:///android_asset/games/rhythm.html");
            i.putExtra("name", "Dancing game");
            i.putExtra("game", true);
            i.putExtra("asset", "rhythm.html.gz");
            host.startActivity(i);
        }
    }));
    // Panel focus trap (same fix as v1.1): Down sends focus to the
    // first card, Up stays put.
    host.kidsGamesPanel.setOnKeyListener(new View.OnKeyListener() {
        @Override public boolean onKey(View v, int keyCode, KeyEvent e) {
            if (e.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                if (host.firstKidsGameCard != null) { host.firstKidsGameCard.requestFocus(); return true; }
                return false;
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP) return true;
            return false;
        }
    });
}

static View card(MainActivity host, int pic, String desc, final Runnable open) {
    ImageView card = new ImageView(host);
    card.setImageResource(pic);
    card.setScaleType(ImageView.ScaleType.CENTER_CROP);
    card.setContentDescription(desc);
    host.focusable(card, 1.04f);
    card.setOnClickListener(new View.OnClickListener() {
        @Override public void onClick(View v) { open.run(); }
    });
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(host.dp(430), host.dp(242));
    lp.leftMargin = host.dp(16);
    card.setLayoutParams(lp);
    return card;
}

}
