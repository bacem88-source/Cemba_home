package com.bacem.launcher;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/** TMDB latest Arabic movies & series (v1.1, 2026-11-30, his ask): the
 *  Arabic tab in Watching now proposes Arabic movies and series from
 *  the internet, always the latest month, and keeps updating. The
 *  source is TMDB (The Movie Database) -- the standard internet
 *  catalogue. Two discover calls, both filtered to original language
 *  Arabic and to releases in the last 30 days, newest first:
 *    GET /3/discover/movie?with_original_language=ar
 *        &primary_release_date.gte=<30 days ago>
 *        &sort_by=primary_release_date.desc&include_adult=false
 *    GET /3/discover/tv?with_original_language=ar
 *        &first_air_date.gte=<30 days ago>
 *        &sort_by=first_air_date.desc&include_null_first_air_dates=false
 *  A free TMDB API key is required (themoviedb.org, Settings > API).
 *  The key lives in SharedPreferences (Settings > TMDB API key), so it
 *  can be changed on the box with no rebuild; the Arabic tab reads it
 *  from there. No key = the tab falls back to the Netfly titles only.
 *
 *  Pure logic, no Android imports (no org.json either -- Iptv.parseJson
 *  is reused), so the unit tests run on a plain JVM. The caller runs
 *  the network calls on a background thread. Any failure throws and
 *  the caller falls back to the cached titles, then to Netfly -- never
 *  blank, never a crash. A title with no poster is skipped (he does
 *  not want picture-less cards). */
public class Tmdb {

    public static final String API_BASE = "https://api.themoviedb.org/3";
    public static final String IMG_BASE = "https://image.tmdb.org/t/p/w500";
    /** Re-fetch at most this often; between fetches the disk cache rules. */
    public static final long TITLES_TTL_MS = 6L * 3600 * 1000;
    /** The Arabic tab shows at most this many TMDB cards. */
    public static final int MAX_TITLES = 30;
    /** How far back "the latest month" reaches. */
    public static final int WINDOW_DAYS = 30;

    static final int CONNECT_TIMEOUT_MS = 8000;
    static final int READ_TIMEOUT_MS = 20000;

    // ---------- persistence (caller supplies SharedPreferences) ----------
    public interface Store {
        String getString(String key, String def);
        void putString(String key, String val);
        long getLong(String key, long def);
        void putLong(String key, long val);
    }

    // ---------- model ----------
    public static class Title {
        public String id = "", title = "", date = "", poster = "", overview = "", backdrop = "";
        public double rating;
        public String mediaType = ""; // "movie" or "tv"
        public boolean isSeries() { return "tv".equals(mediaType); }
    }

    // ---------- dates ----------
    /** yyyy-MM-dd, UTC, for the given time. Pure, unit-tested. */
    static String ymd(long ms) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(ms));
    }

    /** The first day of the "latest month" window: 30 days before now. */
    public static String windowStart(long nowMs) {
        return ymd(nowMs - (long) WINDOW_DAYS * 24L * 3600L * 1000L);
    }

    /** The last day of the "latest month" window: today. Without this
     *  upper bound TMDB sorts far-future unreleased titles first
     *  (verified live 2026-11-30: the top hits were dated 2027-2028),
     *  so the Arabic tab would show movies that are not out yet. */
    public static String windowEnd(long nowMs) {
        return ymd(nowMs);
    }

    static String enc(String s) {
        try { return URLEncoder.encode(s == null ? "" : s, "UTF-8"); }
        catch (Exception e) { return s == null ? "" : s; }
    }

    /** The full poster URL for a TMDB poster_path ("/abc.jpg"), or ""
     *  when there is no poster. */
    public static String posterUrl(String posterPath) {
        if (posterPath == null || posterPath.length() == 0) return "";
        return IMG_BASE + posterPath;
    }

    // ---------- discover URLs ----------
    static String discoverMovieUrl(String apiKey, String since, String until) {
        return API_BASE + "/discover/movie?api_key=" + enc(apiKey)
            + "&with_original_language=ar"
            + "&primary_release_date.gte=" + enc(since)
            + "&primary_release_date.lte=" + enc(until)
            + "&sort_by=primary_release_date.desc"
            + "&include_adult=false&language=en-US&page=1";
    }

    static String discoverTvUrl(String apiKey, String since, String until) {
        return API_BASE + "/discover/tv?api_key=" + enc(apiKey)
            + "&with_original_language=ar"
            + "&first_air_date.gte=" + enc(since)
            + "&first_air_date.lte=" + enc(until)
            + "&sort_by=first_air_date.desc"
            + "&include_null_first_air_dates=false&language=en-US&page=1";
    }

    // ---------- IMDb id ----------
    /** The external_ids URL for one title (movie or tv). */
    static String externalIdsUrl(String apiKey, String mediaType, String tmdbId) {
        return API_BASE + "/" + mediaType + "/" + enc(tmdbId)
            + "/external_ids?api_key=" + enc(apiKey);
    }

    /** The IMDb id (tt...) for one TMDB title, via the external_ids
     *  endpoint. Returns "" when there is none or the fetch fails.
     *  A network call -- the caller runs it off the UI thread. */
    public static String fetchImdbId(String apiKey, String mediaType, String tmdbId) {
        try {
            return imdbIdFromJson(httpGet(externalIdsUrl(apiKey, mediaType, tmdbId)));
        } catch (Exception e) {
            return "";
        }
    }

    /** The imdb_id out of one external_ids response, or "". Pure,
     *  unit-tested. */
    public static String imdbIdFromJson(String json) {
        Object v = Iptv.parseJson(json);
        if (!(v instanceof Map)) return "";
        Object imdb = ((Map<String, Object>) v).get("imdb_id");
        return imdb instanceof String ? (String) imdb : "";
    }

    // ---------- HTTP ----------
    static String readBody(HttpURLConnection c) throws Exception {
        BufferedReader r = new BufferedReader(
            new InputStreamReader(c.getInputStream(), "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) sb.append(line).append('\n');
        r.close();
        return sb.toString();
    }

    static String httpGet(String urlStr) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(urlStr).openConnection();
        c.setConnectTimeout(CONNECT_TIMEOUT_MS);
        c.setReadTimeout(READ_TIMEOUT_MS);
        c.setRequestMethod("GET");
        c.setRequestProperty("Accept", "application/json");
        int code = c.getResponseCode();
        if (code >= 400) throw new Exception("HTTP " + code + " GET " + urlStr);
        return readBody(c);
    }

    // ---------- parsing ----------
    /** Parse one TMDB discover response into titles. Movies carry
     *  "title" + "release_date"; TV carries "name" +
     *  "first_air_date". Titles with no poster are skipped. Pure,
     *  unit-tested. */
    @SuppressWarnings("unchecked")
    public static List<Title> parseDiscover(String json, String mediaType) {
        List<Title> out = new ArrayList<Title>();
        Object v = Iptv.parseJson(json);
        if (!(v instanceof Map)) return out;
        Map<String, Object> root = (Map<String, Object>) v;
        Object res = root.get("results");
        if (!(res instanceof List)) return out;
        for (Object o : (List<Object>) res) {
            if (!(o instanceof Map)) continue;
            Map<String, Object> m = (Map<String, Object>) o;
            Title t = new Title();
            t.mediaType = mediaType;
            Object id = m.get("id");
            t.id = id == null ? "" : String.valueOf(id);
            if ("tv".equals(mediaType)) {
                t.title = Iptv.jstr(m, "name");
                t.date = Iptv.jstr(m, "first_air_date");
            } else {
                t.title = Iptv.jstr(m, "title");
                t.date = Iptv.jstr(m, "release_date");
            }
            t.overview = Iptv.jstr(m, "overview");
            t.poster = posterUrl(Iptv.jstr(m, "poster_path"));
            t.backdrop = posterUrl(Iptv.jstr(m, "backdrop_path"));
            Object va = m.get("vote_average");
            if (va instanceof Number) t.rating = ((Number) va).doubleValue();
            if (t.title.length() == 0 || t.poster.length() == 0) continue;
            out.add(t);
        }
        return out;
    }

    /** Merge the movie + TV lists, newest first (by date, yyyy-MM-dd
     *  sorts as a string), cap 30, dedupe by title. Pure, unit-tested. */
    public static List<Title> mergeLatest(List<Title> movies, List<Title> series) {
        List<Title> all = new ArrayList<Title>();
        if (movies != null) all.addAll(movies);
        if (series != null) all.addAll(series);
        // Newest first: insertion sort by date desc (lists are small).
        for (int i = 1; i < all.size(); i++) {
            Title t = all.get(i);
            int j = i - 1;
            while (j >= 0 && all.get(j).date.compareTo(t.date) < 0) {
                all.set(j + 1, all.get(j));
                j--;
            }
            all.set(j + 1, t);
        }
        List<Title> out = new ArrayList<Title>();
        java.util.Set<String> seen = new java.util.HashSet<String>();
        for (Title t : all) {
            String k = t.title.toLowerCase(Locale.US).trim();
            if (!seen.add(k)) continue;
            out.add(t);
            if (out.size() >= MAX_TITLES) break;
        }
        return out;
    }

    // ---------- fetch + cache ----------
    /** The latest Arabic movies + series, from the disk cache when it is
     *  still fresh, else from TMDB. Throws on any failure (bad key,
     *  network down, TMDB error) -- the caller falls back to the cache,
     *  then to Netfly. Returns an empty list when there is no API key. */
    public static List<Title> fetchLatestArabic(Store store, String apiKey) throws Exception {
        if (apiKey == null || apiKey.trim().length() == 0) return new ArrayList<Title>();
        long now = System.currentTimeMillis();
        long cachedAt = store.getLong("tmdb_cached_at", 0);
        String cached = store.getString("tmdb_titles", "");
        if (cached.length() > 0 && now - cachedAt < TITLES_TTL_MS) {
            List<Title> fromCache = titlesFromJson(cached);
            if (!fromCache.isEmpty()) return fromCache;
        }
        String since = windowStart(now);
        String until = windowEnd(now);
        String movieJson = httpGet(discoverMovieUrl(apiKey.trim(), since, until));
        String tvJson = httpGet(discoverTvUrl(apiKey.trim(), since, until));
        List<Title> out = mergeLatest(parseDiscover(movieJson, "movie"),
            parseDiscover(tvJson, "tv"));
        if (!out.isEmpty()) {
            store.putString("tmdb_titles", titlesToJson(out));
            store.putLong("tmdb_cached_at", now);
        }
        return out;
    }

    /** The cached titles, if any (used when the live fetch fails). */
    public static List<Title> cachedTitles(Store store) {
        return titlesFromJson(store.getString("tmdb_titles", ""));
    }

    // ---------- disk cache (titles as one compact JSON string) ----------
    static String jsonStr(String s) {
        if (s == null) return "\"\"";
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"') sb.append("\\\"");
            else if (c == '\\') sb.append("\\\\");
            else if (c == '\n') sb.append("\\n");
            else if (c == '\r') sb.append("\\r");
            else if (c == '\t') sb.append("\\t");
            else if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
            else sb.append(c);
        }
        sb.append("\"");
        return sb.toString();
    }

    public static String titlesToJson(List<Title> titles) {
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (Title t : titles) {
            if (!first) sb.append(",");
            first = false;
            sb.append("{\"id\":").append(jsonStr(t.id));
            sb.append(",\"title\":").append(jsonStr(t.title));
            sb.append(",\"date\":").append(jsonStr(t.date));
            sb.append(",\"poster\":").append(jsonStr(t.poster));
            sb.append(",\"overview\":").append(jsonStr(t.overview));
            sb.append(",\"media_type\":").append(jsonStr(t.mediaType));
            sb.append(",\"backdrop\":").append(jsonStr(t.backdrop));
            sb.append(",\"rating\":").append(t.rating);
            sb.append("}");
        }
        sb.append("]");
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    public static List<Title> titlesFromJson(String json) {
        List<Title> out = new ArrayList<Title>();
        Object v = Iptv.parseJson(json);
        if (!(v instanceof List)) return out;
        for (Object o : (List<Object>) v) {
            if (!(o instanceof Map)) continue;
            Map<String, Object> m = (Map<String, Object>) o;
            Title t = new Title();
            t.id = Iptv.jstr(m, "id");
            t.title = Iptv.jstr(m, "title");
            t.date = Iptv.jstr(m, "date");
            t.poster = Iptv.jstr(m, "poster");
            t.overview = Iptv.jstr(m, "overview");
            t.mediaType = Iptv.jstr(m, "media_type");
            t.backdrop = Iptv.jstr(m, "backdrop");
            Object rv = m.get("rating");
            if (rv instanceof Number) t.rating = ((Number) rv).doubleValue();
            if (t.title.length() == 0) continue;
            out.add(t);
        }
        return out;
    }
}
