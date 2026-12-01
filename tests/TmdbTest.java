package com.bacem.launcher;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Scenario tests for Tmdb (pure JVM, no Android, no network).
 * Run by build_launcher.sh on every build; the build stops on failure.
 * Run manually: javac -d out Logic.java Iptv.java Tmdb.java TmdbTest.java
 *   && java -cp out com.bacem.launcher.TmdbTest
 */
public class TmdbTest {
    static int pass = 0, fail = 0;

    static void eq(String name, Object actual, Object expected) {
        boolean ok = expected == null ? actual == null : expected.equals(actual);
        if (ok) { pass++; System.out.println("PASS  " + name); }
        else { fail++; System.out.println("FAIL  " + name + "  expected=" + expected + "  actual=" + actual); }
    }

    static void isTrue(String name, boolean v) { eq(name, v, true); }

    /** In-memory Store for the cache tests. */
    static class MemStore implements Tmdb.Store {
        Map<String, String> s = new HashMap<String, String>();
        Map<String, Long> l = new HashMap<String, Long>();
        public String getString(String k, String d) { String v = s.get(k); return v == null ? d : v; }
        public void putString(String k, String v) { s.put(k, v); }
        public long getLong(String k, long d) { Long v = l.get(k); return v == null ? d : v; }
        public void putLong(String k, long v) { l.put(k, v); }
    }

    static Tmdb.Title mk(String title, String date, String type) {
        Tmdb.Title t = new Tmdb.Title();
        t.title = title; t.date = date; t.mediaType = type;
        t.poster = "https://image.tmdb.org/t/p/w500/x.jpg";
        return t;
    }

    public static void main(String[] args) throws Exception {
        // ---------- window: 30 days back ----------
        // 2026-11-30 12:00 UTC in ms.
        long nov30 = 1796001600000L;
        eq("Window start is 30 days before Nov 30", Tmdb.windowStart(nov30), "2026-10-31");
        eq("ymd formats UTC", Tmdb.ymd(nov30), "2026-11-30");

        // ---------- poster URL ----------
        eq("Poster URL joins the image base",
            Tmdb.posterUrl("/abc123.jpg"), "https://image.tmdb.org/t/p/w500/abc123.jpg");
        eq("Poster URL empty for null", Tmdb.posterUrl(null), "");
        eq("Poster URL empty for blank", Tmdb.posterUrl(""), "");

        // ---------- discover URLs ----------
        String mu = Tmdb.discoverMovieUrl("KEY123", "2026-10-31", "2026-11-30");
        isTrue("Movie URL is TMDB discover", mu.startsWith("https://api.themoviedb.org/3/discover/movie?"));
        isTrue("Movie URL carries the key", mu.contains("api_key=KEY123"));
        isTrue("Movie URL filters Arabic", mu.contains("with_original_language=ar"));
        isTrue("Movie URL filters the last month", mu.contains("primary_release_date.gte=2026-10-31"));
        isTrue("Movie URL caps at today (no unreleased titles)", mu.contains("primary_release_date.lte=2026-11-30"));
        isTrue("Movie URL sorts newest first", mu.contains("sort_by=primary_release_date.desc"));
        String tu = Tmdb.discoverTvUrl("KEY123", "2026-10-31", "2026-11-30");
        isTrue("TV URL is TMDB discover", tu.startsWith("https://api.themoviedb.org/3/discover/tv?"));
        isTrue("TV URL filters Arabic", tu.contains("with_original_language=ar"));
        isTrue("TV URL filters the last month", tu.contains("first_air_date.gte=2026-10-31"));
        isTrue("TV URL caps at today (no unreleased titles)", tu.contains("first_air_date.lte=2026-11-30"));
        isTrue("TV URL sorts newest first", tu.contains("sort_by=first_air_date.desc"));

        // ---------- external_ids / IMDb ----------
        String eu = Tmdb.externalIdsUrl("KEY123", "movie", "12345");
        isTrue("External IDs URL is TMDB", eu.startsWith("https://api.themoviedb.org/3/movie/12345/external_ids?"));
        isTrue("External IDs URL carries the key", eu.contains("api_key=KEY123"));
        eq("IMDb id out of external_ids",
            Tmdb.imdbIdFromJson("{\"id\":12345,\"imdb_id\":\"tt1234567\",\"tvdb_id\":null}"), "tt1234567");
        eq("IMDb id empty when null",
            Tmdb.imdbIdFromJson("{\"id\":12345,\"imdb_id\":null}"), "");
        eq("IMDb id empty for bad JSON", Tmdb.imdbIdFromJson("not json"), "");

        // ---------- parseDiscover: movies ----------
        String movieJson = "{\"page\":1,\"results\":["
            + "{\"id\":101,\"title\":\"\u0641\u064a\u0644\u0645 \u062c\u062f\u064a\u062f\",\"release_date\":\"2026-11-20\",\"poster_path\":\"/m1.jpg\",\"overview\":\"A new film.\"},"
            + "{\"id\":102,\"title\":\"No Poster Film\",\"release_date\":\"2026-11-18\",\"poster_path\":null,\"overview\":\"No art.\"},"
            + "{\"id\":103,\"title\":\"\",\"release_date\":\"2026-11-15\",\"poster_path\":\"/m3.jpg\",\"overview\":\"No title.\"}"
            + "],\"total_pages\":1,\"total_results\":3}";
        List<Tmdb.Title> movies = Tmdb.parseDiscover(movieJson, "movie");
        eq("Movies: only the titled + poster one survives", movies.size(), 1);
        eq("Movies: title kept", movies.get(0).title, "\u0641\u064a\u0644\u0645 \u062c\u062f\u064a\u062f");
        eq("Movies: date kept", movies.get(0).date, "2026-11-20");
        eq("Movies: poster is a full URL", movies.get(0).poster, "https://image.tmdb.org/t/p/w500/m1.jpg");
        eq("Movies: media type", movies.get(0).mediaType, "movie");
        isTrue("Movies: not a series", !movies.get(0).isSeries());

        // ---------- parseDiscover: TV ----------
        String tvJson = "{\"page\":1,\"results\":["
            + "{\"id\":201,\"name\":\"\u0645\u0633\u0644\u0633\u0644 \u062c\u062f\u064a\u062f\",\"first_air_date\":\"2026-11-25\",\"poster_path\":\"/t1.jpg\",\"overview\":\"A new series.\"},"
            + "{\"id\":202,\"name\":\"Old Series\",\"first_air_date\":\"2026-11-02\",\"poster_path\":\"/t2.jpg\",\"overview\":\"Older.\"}"
            + "],\"total_pages\":1,\"total_results\":2}";
        List<Tmdb.Title> series = Tmdb.parseDiscover(tvJson, "tv");
        eq("TV: both series parse", series.size(), 2);
        eq("TV: name is the title", series.get(0).title, "\u0645\u0633\u0644\u0633\u0644 \u062c\u062f\u064a\u062f");
        eq("TV: first air date", series.get(0).date, "2026-11-25");
        eq("TV: media type", series.get(0).mediaType, "tv");
        isTrue("TV: is a series", series.get(0).isSeries());

        // ---------- parseDiscover: bad input ----------
        eq("Parse: empty JSON gives empty", Tmdb.parseDiscover("", "movie").size(), 0);
        eq("Parse: garbage gives empty", Tmdb.parseDiscover("not json", "movie").size(), 0);
        eq("Parse: no results gives empty", Tmdb.parseDiscover("{\"page\":1}", "movie").size(), 0);

        // ---------- mergeLatest: newest first, dedupe, cap ----------
        List<Tmdb.Title> m = new ArrayList<Tmdb.Title>();
        m.add(mk("Film A", "2026-11-10", "movie"));
        m.add(mk("Film B", "2026-11-28", "movie"));
        List<Tmdb.Title> s = new ArrayList<Tmdb.Title>();
        s.add(mk("Series C", "2026-11-25", "tv"));
        s.add(mk("film a", "2026-11-12", "movie")); // same title, different case
        List<Tmdb.Title> merged = Tmdb.mergeLatest(m, s);
        eq("Merge: dedupe drops the repeat", merged.size(), 3);
        eq("Merge: newest first", merged.get(0).title, "Film B");
        eq("Merge: second newest", merged.get(1).title, "Series C");
        // The newer duplicate wins: "film a" (11-12) is kept, "Film A" (11-10) is dropped.
        eq("Merge: oldest last is the newer duplicate", merged.get(2).title, "film a");
        eq("Merge: null lists give empty", Tmdb.mergeLatest(null, null).size(), 0);

        // ---------- cache round-trip ----------
        List<Tmdb.Title> orig = new ArrayList<Tmdb.Title>();
        orig.add(mk("Film A", "2026-11-10", "movie"));
        orig.get(0).overview = "An overview.";
        orig.add(mk("Series C", "2026-11-25", "tv"));
        String json = Tmdb.titlesToJson(orig);
        List<Tmdb.Title> back = Tmdb.titlesFromJson(json);
        eq("Cache: round-trip keeps both", back.size(), 2);
        eq("Cache: title survives", back.get(0).title, "Film A");
        eq("Cache: overview survives", back.get(0).overview, "An overview.");
        eq("Cache: series type survives", back.get(1).mediaType, "tv");
        eq("Cache: empty JSON gives empty", Tmdb.titlesFromJson("").size(), 0);

        // ---------- fetch with no key: no network, empty ----------
        MemStore store = new MemStore();
        eq("Fetch: no key returns empty", Tmdb.fetchLatestArabic(store, "").size(), 0);
        eq("Fetch: null key returns empty", Tmdb.fetchLatestArabic(store, null).size(), 0);
        eq("Fetch: blank key returns empty", Tmdb.fetchLatestArabic(store, "   ").size(), 0);

        // ---------- cachedTitles reads the store ----------
        store.putString("tmdb_titles", json);
        eq("Cached: reads the stored titles", Tmdb.cachedTitles(store).size(), 2);
        MemStore empty = new MemStore();
        eq("Cached: empty store gives empty", Tmdb.cachedTitles(empty).size(), 0);

        System.out.println("TmdbTest: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
