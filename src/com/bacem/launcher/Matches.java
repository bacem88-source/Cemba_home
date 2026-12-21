package com.bacem.launcher;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPInputStream;
import org.json.JSONArray;
import org.json.JSONObject;

/** Today's football matches, from ESPN's free scoreboard API (no key).
 *  Leagues: Tunisian Ligue 1, CAF Champions League, UEFA Champions
 *  League, UEFA Europa League, Premier League, La Liga, Serie A,
 *  Bundesliga, Ligue 1. Tunisian Ligue 1 comes back gzip-encoded, so
 *  the reader handles Content-Encoding: gzip. */
public class Matches {
    public static class Match {
        public String home = "", away = "", league = "", detail = "";
        public String time = "";      // Toronto HH:mm kick-off, or "" when live/finished
        public int homeScore = -1, awayScore = -1;
        public boolean live = false, done = false;
        public long kickoffMs = 0;
    }

    static final String[][] LEAGUES = {
        { "tun.1", "Tunisian Ligue 1" },
        { "caf.champions", "CAF Champions League" },
        { "uefa.champions", "Champions League" },
        { "eng.1", "Premier League" },
        { "esp.1", "La Liga" },
        { "ita.1", "Serie A" },
        { "ger.1", "Bundesliga" },
        { "fra.1", "Ligue 1" },
        { "uefa.europa", "Europa League" },
    };

    static String httpGet(String urlStr) throws Exception {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(urlStr).openConnection();
            c.setConnectTimeout(5000);
            c.setReadTimeout(5000);
            c.setRequestProperty("Accept", "application/json");
            c.setRequestProperty("Accept-Encoding", "gzip");
            InputStream in = c.getInputStream();
            String enc = c.getContentEncoding();
            if (enc != null && enc.toLowerCase(Locale.US).contains("gzip")) in = new GZIPInputStream(in);
            try (BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = r.readLine()) != null) sb.append(line);
                return sb.toString();
            }
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** Today's matches across all leagues, sorted by kick-off. Never
     *  throws -- a league that fails is skipped, so a partial list is
     *  better than nothing. Fetches the leagues in parallel so the
     *  whole refresh stays fast. */
    // 281 audit: bounded pool instead of 9 raw threads per refresh.
    static final ExecutorService EX = Executors.newFixedThreadPool(4);

    public static List<Match> fetchToday() {
        final List<Match> out = Collections.synchronizedList(new ArrayList<Match>());
        List<Future<?>> futures = new ArrayList<Future<?>>();
        for (final String[] lg : LEAGUES) {
            futures.add(EX.submit(new Runnable() {
                @Override public void run() {
                    try {
                        String json = httpGet("https://site.api.espn.com/apis/site/v2/sports/soccer/" + lg[0] + "/scoreboard");
                        parseLeague(json, lg[1], out);
                    } catch (Exception e) { /* league skipped */ }
                }
            }));
        }
        // Same wait as the old join(9000) per league thread.
        for (Future<?> f : futures) {
            try { f.get(9000, TimeUnit.MILLISECONDS); }
            catch (InterruptedException e) { break; }
            catch (Exception e) { /* timeout/failed league skipped */ }
        }
        // 273: Tunisian league first, then by kick-off.
        Collections.sort(out, new Comparator<Match>() {
            @Override public int compare(Match a, Match b) {
                boolean at = a.league.startsWith("Tunisian"), bt = b.league.startsWith("Tunisian");
                if (at != bt) return at ? -1 : 1;
                return Long.compare(a.kickoffMs, b.kickoffMs);
            }
        });
        return out;
    }

    /** Parse one league's scoreboard into today's matches. Pure. */
    static void parseLeague(String json, String leagueName, List<Match> out) {
        try {
            JSONObject root = new JSONObject(json);
            JSONArray events = root.optJSONArray("events");
            if (events == null) return;
            String today = todayToronto();
            for (int i = 0; i < events.length(); i++) {
                JSONObject e = events.getJSONObject(i);
                String dateStr = e.optString("date", "");
                if (dateStr.length() == 0) continue;
                Date d = parseIso(dateStr);
                if (d == null) continue;
                if (!dayToronto(d).equals(today)) continue;
                JSONObject status = e.optJSONObject("status");
                JSONObject st = status != null ? status.optJSONObject("type") : null;
                String state = st != null ? st.optString("state", "") : "";
                Match m = new Match();
                m.league = leagueName;
                m.kickoffMs = d.getTime();
                m.time = fmtTorontoTime(d);
                m.detail = st != null ? st.optString("detail", "") : "";
                m.live = "in".equals(state);
                m.done = "post".equals(state);
                JSONArray comps = e.optJSONArray("competitions");
                if (comps != null && comps.length() > 0) {
                    JSONArray teams = comps.getJSONObject(0).optJSONArray("competitors");
                    if (teams != null) {
                        for (int k = 0; k < teams.length(); k++) {
                            JSONObject comp = teams.getJSONObject(k);
                            JSONObject team = comp.optJSONObject("team");
                            String nm = team != null ? team.optString("shortDisplayName", "") : "";
                            if (nm.length() == 0 && team != null) nm = team.optString("displayName", "");
                            int sc = comp.optInt("score", -1);
                            if ("home".equals(comp.optString("homeAway", ""))) { m.home = nm; m.homeScore = sc; }
                            else { m.away = nm; m.awayScore = sc; }
                        }
                    }
                }
                if (m.home.length() == 0 || m.away.length() == 0) continue;
                out.add(m);
            }
        } catch (Exception e) { /* bad league payload, skip */ }
    }

    static Date parseIso(String s) {
        try {
            // ESPN dates look like 2026-11-30T20:00Z.
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            return f.parse(s);
        } catch (Exception e) { return null; }
    }

    static String todayToronto() {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("America/Toronto"));
        return f.format(new Date());
    }

    static String dayToronto(Date d) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("America/Toronto"));
        return f.format(d);
    }

    static String fmtTorontoTime(Date d) {
        SimpleDateFormat f = new SimpleDateFormat("HH:mm", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("America/Toronto"));
        return f.format(d);
    }

    /** 273: where to watch, by league (ESPN broadcast data is
     *  US-only, so this maps to the channels Cemba carries). */
    public static String watchFor(String league) {
        if (league.startsWith("Tunisian")) return "Watania 1 / Watania 2";
        if (league.startsWith("CAF")) return "beIN Sports";
        return "beIN Sports";
    }
    public static String[] watchOptions(String league) {
        if (league.startsWith("Tunisian"))
            return new String[]{"Watania 1", "Watania 2", "Drama Live (app)"};
        return new String[]{"beIN Sports 1","beIN Sports 2","beIN Sports 3","beIN Sports 4",
            "beIN Sports 5","beIN Sports 6","beIN Sports 7","beIN Sports 8","beIN Sports 9",
            "Drama Live (app)"};
    }

    /** One-line label for a match: "Esp\u00e9rance 2 - 1 Club Africain"
     *  when played, "Esp\u00e9rance vs Club Africain - 15:00" when not. */
    public static String lineFor(Match m) {
        if (m.live || m.done) {
            String hs = m.homeScore >= 0 ? String.valueOf(m.homeScore) : "?";
            String as = m.awayScore >= 0 ? String.valueOf(m.awayScore) : "?";
            return m.home + " " + hs + " - " + as + " " + m.away + (m.live ? "  LIVE" : "");
        }
        return m.home + " vs " + m.away + "  " + m.time;
    }
}
