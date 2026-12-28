package com.bacem.launcher;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure decision logic for Cemba Home - no Android imports, so it can be
 * unit-tested on a plain JVM (see tests/LogicTest.java and tests/PerfTest.java;
 * the build runs both and stops if any scenario fails or a budget is blown).
 *
 * Everything here answers a small question the launcher asks constantly:
 * which row does this card belong in, what video does this link mean,
 * which picture matches this weather, which app comes first.
 */
public class Logic {

    // ---------- 299: Live TV resolver (pure, tested) ----------
    // Order: cached working link, primary, alts. Web pages (YouTube/
    // Facebook/Dailymotion) are NOT streams for VideoView -- they are
    // the official-player fallback, tried last in WebView.
    public static boolean isWebPage(String u) {
        if (u == null) return false;
        String l = u.toLowerCase(java.util.Locale.US);
        return l.contains("youtube.com/") || l.contains("youtu.be/")
            || l.contains("facebook.com/") || l.contains("dailymotion.com/");
    }
    public static String[] streamQueue(String cached, String primary, String altNewline) {
        java.util.ArrayList<String> out = new java.util.ArrayList<String>();
        String[] first = { cached, primary };
        for (String u : first) addStream(out, u);
        if (altNewline != null) for (String u : altNewline.split("\n")) addStream(out, u);
        return out.toArray(new String[0]);
    }
    static void addStream(java.util.ArrayList<String> out, String u) {
        if (u == null) return;
        u = u.trim();
        if (u.length() == 0 || isWebPage(u) || out.contains(u)) return;
        out.add(u);
    }
    // Official WebView fallback: explicit official entry wins, else a
    // web-page alt (e.g. Attessia/Hannibal YouTube live) is last resort.
    // 300: Attessia + El Hiwar get NO YouTube fallback (white Cookies
    // screen on box); other channels keep theirs.
    public static boolean noYoutubeFallback(String name) {
        if (name == null) return false;
        String n = name.toLowerCase(java.util.Locale.US);
        return n.contains("attessia") || n.contains("attassia") || n.contains("hiwar");
    }
    public static boolean isYoutube(String u) {
        if (u == null) return false;
        String l = u.toLowerCase(java.util.Locale.US);
        return l.contains("youtube.com/") || l.contains("youtu.be/");
    }
    public static String webFallback(String altNewline, String official) {
        if (official != null && official.trim().length() > 0) return official.trim();
        if (altNewline != null) for (String u : altNewline.split("\n"))
            if (isWebPage(u)) return u.trim();
        return null;
    }

    // ---------- Continue watching classification ----------

    /**
     * Kids row = explicit children's signals only: a TV-Y rating, an
     * explicit kid/children/preschool/animation genre, or a kids source app.
     * v4.18: "anim" is back -- dropping it in v4.17 moved animated kids
     * titles (Pokemon, Sonic, Addams Family) OUT of the Kids row and into
     * the main rows, which is what he reported ("continue watching family
     * is still giving the kids list", "top picks is giving more about
     * kids"). "family" genre alone stays NOT kids (a family drama is not
     * a kids show). TV-G / G are general-audience, NOT kids.
     * v4.17: NO title/description keyword check any more (the old
     * KIDS_KW list) -- filtering by name was the wrong fix (his call:
     * "we need a final solution to differentiate between both"). A
     * title word matched the wrong thing (MASHA cooking show matched
     * "masha" for Masha and the Bear). Tubi titles are classified by
     * Tubi's own data instead (see Tubi kids IDs in MainActivity).
     */
    // v4.25: the kids titles HE named, as exact titles (normalised:
    // lowercased, accents stripped, so "Pok\u00e9mon" and "Pokemon"
    // match). This is NOT keyword filtering -- it is an exact match
    // against a definitive list of titles that are kids. It is a
    // backstop for Top picks: the PreviewPrograms cards there carry no
    // genre/rating and their links do not always expose a Tubi ID, so
    // neither the genre check nor the Tubi ID/title sets can catch
    // them, even though the same titles ARE caught in Continue
    // watching (WatchNext). The Tubi sets stay the primary signal.
    static final java.util.Set<String> KNOWN_KIDS_TITLES = new java.util.HashSet<String>(java.util.Arrays.asList(
        "pokemon: the first movie",
        "pokemon the series: sun & moon",
        "larva",
        "milo and chip",
        "the addams family 2",
        "sonic boom",
        "masha and the bear",
        "the magic school bus",
        "spongebob squarepants",
        "spongebob",
        "paw patrol",
        "the fish guys",
        "stay wild",
        "air buddies",
        "snow buddies",
        "space buddies",
        "santa buddies",
        "spooky buddies",
        "treasure buddies",
        "super buddies"
    ));

    static String normTitle(String t) {
        if (t == null) return "";
        String n = t.toLowerCase(java.util.Locale.US).trim();
        n = java.text.Normalizer.normalize(n, java.text.Normalizer.Form.NFD)
            .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return n;
    }

    public static boolean isKnownKidsTitle(String title) {
        return KNOWN_KIDS_TITLES.contains(normTitle(title));
    }

    public static boolean isKids(String genre, String rating, String pkg) {
        String r = rating == null ? "" : rating.toUpperCase(Locale.US).replace('_', '-');
        if (r.contains("TV-Y")) return true;
        String g = genre == null ? "" : genre.toLowerCase(Locale.US);
        if (g.contains("kid") || g.contains("children") || g.contains("preschool") || g.contains("anim")) return true;
        if (pkg != null && (pkg.contains("kids") || pkg.contains("pbskids"))) return true;
        return false;
    }

    /** Same as isKids -- kept so callers do not change. The title and
     *  description are ignored on purpose (v4.17, see isKids). */
    public static boolean isKidsFull(String genre, String rating, String pkg, String title, String desc) {
        return isKids(genre, rating, pkg);
    }

    /** Kids timer (v3.87): time-based counting. The old tick-counted minutes
        died when MainActivity was destroyed in the background (e.g. while
        Jannah watched YouTube Kids), so the limit never fired. Now the
        used time is computed from the clock: stored minutes from finished
        sessions + elapsed minutes in the current session. */
    public static long kidsElapsedMin(long sessionStartMillis, long nowMillis) {
        if (sessionStartMillis <= 0 || nowMillis < sessionStartMillis) return 0;
        return (nowMillis - sessionStartMillis) / 60000L;
    }

    public static long kidsUsedTotal(long usedStoredMin, long sessionStartMillis, long nowMillis) {
        return usedStoredMin + kidsElapsedMin(sessionStartMillis, nowMillis);
    }

    public static long kidsRemainingMin(long limitMin, long usedStoredMin, long sessionStartMillis, long nowMillis) {
        long r = limitMin - kidsUsedTotal(usedStoredMin, sessionStartMillis, nowMillis);
        return r < 0 ? 0 : r;
    }

    /** Bedtime (v3.87): minutes until bedtime today. Returns 0 when bedtime
        is already reached (blocked now), -1 when no bedtime is set or the
        value is invalid. nowMin is minutes since midnight. */
    // 280: one validated bedtime check for both paths.
    public static boolean isValidBedtime(String s) {
        if (s == null) return false;
        String[] p = s.split(":");
        if (p.length != 2) return false;
        try {
            int h = Integer.parseInt(p[0].trim());
            int m = Integer.parseInt(p[1].trim());
            return h >= 0 && h <= 23 && m >= 0 && m <= 59;
        } catch (Exception e) { return false; }
    }

    public static long bedtimeRemainingMin(String bedtime, int nowMin) {
        if (!isValidBedtime(bedtime)) return -1;
        String[] parts = bedtime.split(":");
        int bed = Integer.parseInt(parts[0].trim()) * 60 + Integer.parseInt(parts[1].trim());
        long r = (long) bed - (long) nowMin;
        return r < 0 ? 0 : r;
    }

    /** Timer-up lockdown (v4.29): the PowerService (AccessibilityService)
        closes any app that opens while Kids mode is on and the time is up,
        so the remote YouTube / Netflix / Prime buttons cannot bypass the
        timer. This is the pure form of MainActivity.kidsCheck +
        bedtimeBlocked + kidsUsedToday -- same rules, no Android calls, so
        the service and the launcher can never disagree about "time is up".
        nowMin is minutes since midnight. Note: like bedtimeBlocked it does
        NOT range-check the hour (a bad "25:00" simply never matches the
        evening window, but the before-7-AM window still applies). */
    public static boolean kidsTimerUp(boolean kidsMode, int limitMin, int usedStoredMin, long sessionStartMillis, long nowMillis, String bedtime, int nowMin) {
        if (!kidsMode) return false;
        if (isValidBedtime(bedtime)) {
            String[] parts = bedtime.split(":");
            if (parts.length == 2) {
                try {
                    int bed = Integer.parseInt(parts[0]) * 60 + Integer.parseInt(parts[1]);
                    if (nowMin >= bed || nowMin < 420) return true;
                } catch (Exception e) { /* bad bedtime: ignore */ }
            }
        }
        if (limitMin <= 0) return false;
        long used = usedStoredMin + kidsElapsedMin(sessionStartMillis, nowMillis);
        return used >= limitMin;
    }

    // v4.53: Jannah's weekly calendar (Kids only, TV first, tablet next).
    // Her own week, as she and Bacem stated it 2026-11-18 -- NOT the school
    // calendar (none was found in email or Drive). dow is
    // java.util.Calendar.DAY_OF_WEEK: 1 = Sunday, 2 = Monday ... 7 = Saturday.
    public static String calendarDayName(int dow) {
        if (dow == 1) return "Dimanche";
        if (dow == 2) return "Lundi";
        if (dow == 3) return "Mardi";
        if (dow == 4) return "Mercredi";
        if (dow == 5) return "Jeudi";
        if (dow == 6) return "Vendredi";
        if (dow == 7) return "Samedi";
        return "";
    }

    public static String calendarActivity(int dow) {
        if (dow == 2) return "Piscine \u00e0 17h";
        if (dow == 3) return "Madame Robin Jack";
        if (dow == 4) return "Madame Robin Jack";
        if (dow == 5) return "Art";
        if (dow == 6) return "Pizza !";
        if (dow == 7) return "Famille + Popsicle";
        if (dow == 1) return "Famille + Petite s\u0153ur + Popsicle";
        return "";
    }

    // v4.53: Ontario 2027 statutory holidays, tagged in the calendar.
    // month is 1-12, day is 1-31. Returns the holiday name, or null.
    // Civic Holiday (Aug 2) and Easter Monday are NOT statutory in Ontario.
    public static String holiday2027(int month, int day) {
        if (month == 1 && day == 1) return "New Year's Day";
        if (month == 2 && day == 15) return "Family Day";
        if (month == 3 && day == 26) return "Good Friday";
        if (month == 5 && day == 24) return "Victoria Day";
        if (month == 7 && day == 1) return "Canada Day";
        if (month == 9 && day == 6) return "Labour Day";
        if (month == 10 && day == 11) return "Thanksgiving Day";
        if (month == 12 && day == 25) return "Christmas Day";
        if (month == 12 && day == 26) return "Boxing Day";
        return null;
    }

    public static boolean isHoliday2027(int month, int day) {
        return holiday2027(month, day) != null;
    }

    // v4.56: L'Harmonie 2026-2027 school dates, verified 2026-11-20
    // from the official Viamonde board calendar (same for every
    // Viamonde school). PD days (no school): Sep 2, Sep 3, Oct 26,
    // Nov 27, Feb 5, Jun 4, Jun 30. Board holidays (no school):
    // Sep 4, Dec 21-25 + Dec 28-31, Jan 1, Mar 15-19 (March break).
    // Stat holidays: Sep 7 Labour Day, Oct 12 Thanksgiving, Feb 15
    // Family Day, Mar 26 Good Friday, Mar 29 Easter Monday (not a
    // statutory holiday in Ontario, but a no-school day in the
    // Viamonde calendar), May 24 Victoria Day. A PD day shows a
    // purple "Pas d'\u00e9cole \u00b7 Journ\u00e9e p\u00e9dagogique" badge;
    // a holiday shows "Pas d'\u00e9cole \u00b7 <name>". The regular
    // weekly activity still shows underneath the badge.

    /** True on one of the 7 L'Harmonie PD days, 2026-2027. */
    public static boolean isPdDay(int year, int month, int day) {
        if (year == 2026) {
            if (month == 9 && (day == 2 || day == 3)) return true;
            if (month == 10 && day == 26) return true;
            if (month == 11 && day == 27) return true;
            return false;
        }
        if (year == 2027) {
            if (month == 2 && day == 5) return true;
            if (month == 6 && (day == 4 || day == 30)) return true;
            return false;
        }
        return false;
    }

    /** Holiday / board-holiday name for a date in the 2026-2027
        school year, or null when it is a normal school day.
        PD days are NOT covered here - see isPdDay / noSchoolName.
        Summer break (July and August) is a no-school holiday in
        every year - Ontario schools are always out then. */
    public static String schoolHolidayName(int year, int month, int day) {
        if (year == 2026) {
            if (month == 9 && day == 7) return "Labour Day";
            if (month == 10 && day == 12) return "Thanksgiving Day";
            if (month == 9 && day == 4) return "Board holiday";
            if (month == 12 && day == 25) return "Christmas Day";
            if (month == 12 && day >= 21 && day <= 24) return "Christmas break";
            if (month == 12 && day >= 28 && day <= 31) return "Christmas break";
        } else if (year == 2027) {
            if (month == 3 && day == 29) return "Easter Monday";
            if (month == 3 && day >= 15 && day <= 19) return "March break";
            String h = holiday2027(month, day);
            if (h != null) return h;
        }
        // v4.59: summer break (July and August, every year) - checked
        // after the specific holidays, so Canada Day (Jul 1) still shows
        // as Canada Day and not just as summer break.
        if (month == 7 || month == 8) return "Summer break";
        return null;
    }

    /** No-school reason for a date: "PD" on a PD day, the holiday /
        board-holiday name on a holiday, null when school is on. */
    public static String noSchoolName(int year, int month, int day) {
        if (isPdDay(year, month, day)) return "PD";
        return schoolHolidayName(year, month, day);
    }

    /** Badge text for a no-school day, or null when school is on
        (French - the TV calendar is in French). */
    public static String noSchoolBadge(int year, int month, int day) {
        String name = noSchoolName(year, month, day);
        if (name == null) return null;
        if ("PD".equals(name)) return "Pas d'\u00e9cole \u00b7 Journ\u00e9e p\u00e9dagogique";
        return "Pas d'\u00e9cole \u00b7 " + name;
    }

    /** Jannah's birthday: December 29, every year. The calendar shows
        it as a built-in event ("Anniversaire de Jannah", cake picture)
        and the launcher pops a birthday message that day. A custom event
        the grown-ups save on Dec 29 still wins over it. */
    public static boolean isJannahBirthday(int month, int day) {
        return month == 12 && day == 29;
    }

    /** The birthday event text shown on Dec 29 (French). */
    public static String birthdayText() {
        return "Anniversaire de Jannah";
    }

    /** L'Harmonie December 2026 school events, from the school's
     *  December newsletter (added Dec 2026), plus back to school
     *  Mon Jan 4, 2027. French text, shown as a built-in event on
     *  those days (a saved custom event still wins). Returns "" when
     *  there is no school event that day. Dec 7 carries two: the
     *  Scholastic Book Fair opens AND ornament orders are due. */
    public static String schoolEventText(int year, int month, int day) {
        if (year == 2026 && month == 12) {
            if (day == 7) return "Salon du livre Scholastic \u00b7 Ornements \u2014 date limite";
            if (day == 8 || day == 9 || day == 10) return "Salon du livre Scholastic";
            if (day == 14) return "Journ\u00e9e pyjama + cin\u00e9ma et popcorn";
            if (day == 15) return "Jumeaux / groupe \u2014 habillez-vous pareil";
            if (day == 16) return "Rouge, vert et blanc + spectacle d'hiver";
            if (day == 17) return "V\u00eatements de sport";
            if (day == 18) return "Journ\u00e9e chic (or et argent) \u2014 dernier jour avant les vacances";
            return "";
        }
        if (year == 2027 && month == 1 && day == 4) return "Retour \u00e0 l'\u00e9cole";
        return "";
    }

    /** Built-in event text for a date: Jannah's birthday (Dec 29)
     *  or a school event, or "" when neither. A saved custom event
     *  wins over this in the UI. */
    public static String builtinEventText(int year, int month, int day) {
        if (isJannahBirthday(month, day)) return birthdayText();
        return schoolEventText(year, month, day);
    }

    // v4.56: calendar navigation + custom events (port of tablet v1.13).
    // One anchor date; Week shows the anchor's week (Monday first),
    // Month shows the anchor's month. < > moves a week / a month;
    // Today resets to today. Events are one per day, stored in
    // SharedPreferences under keys built from yyyy-MM-dd.

    public static int daysInMonth(int year, int month) {
        if (month == 2) return ((year % 4 == 0 && year % 100 != 0) || year % 400 == 0) ? 29 : 28;
        if (month == 4 || month == 6 || month == 9 || month == 11) return 30;
        if (month >= 1 && month <= 12) return 31;
        return 0;
    }

    /** Day-of-week (Calendar: 1 = Sunday) for a date. */
    public static int dayOfWeek(int year, int month, int day) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.set(year, month - 1, day);
        return c.get(java.util.Calendar.DAY_OF_WEEK);
    }

    /** Blank cells before the 1st, Monday first: Monday = 0, Sunday = 6. */
    public static int firstDayMondayOffset(int year, int month) {
        int dow = dayOfWeek(year, month, 1);
        return (dow + 5) % 7;
    }

    /** Rows the month grid needs: blank cells + days, in weeks of 7. */
    public static int monthGridRows(int year, int month) {
        int cells = firstDayMondayOffset(year, month) + daysInMonth(year, month);
        return (cells + 6) / 7;
    }

    /** The date delta days away: month and year crossings included. */
    public static int[] addDays(int year, int month, int day, int delta) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.set(year, month - 1, day);
        c.add(java.util.Calendar.DAY_OF_YEAR, delta);
        return new int[]{ c.get(java.util.Calendar.YEAR),
                c.get(java.util.Calendar.MONTH) + 1,
                c.get(java.util.Calendar.DAY_OF_MONTH) };
    }

    /** The Monday of the week a date falls in. */
    public static int[] weekMonday(int year, int month, int day) {
        int dow = dayOfWeek(year, month, day);
        return addDays(year, month, day, -((dow + 5) % 7));
    }

    /** The month delta months away: Nov + 1 = Dec, Dec + 1 = Jan next year. */
    public static int[] addMonths(int year, int month, int delta) {
        int total = (year * 12 + (month - 1)) + delta;
        return new int[]{ total / 12, total % 12 + 1 };
    }

    static String pad2(int v) {
        return v < 10 ? "0" + v : String.valueOf(v);
    }

    /** Week range for the nav label: "23/11 \u2013 29/11/2026". */
    public static String weekRangeText(int y1, int m1, int d1, int y2, int m2, int d2) {
        return pad2(d1) + "/" + pad2(m1) + " \u2013 " + pad2(d2) + "/" + pad2(m2) + "/" + y2;
    }

    /** Month name in French for the nav label. */
    public static String monthNameFr(int month) {
        if (month == 1) return "Janvier";
        if (month == 2) return "F\u00e9vrier";
        if (month == 3) return "Mars";
        if (month == 4) return "Avril";
        if (month == 5) return "Mai";
        if (month == 6) return "Juin";
        if (month == 7) return "Juillet";
        if (month == 8) return "Ao\u00fbt";
        if (month == 9) return "Septembre";
        if (month == 10) return "Octobre";
        if (month == 11) return "Novembre";
        if (month == 12) return "D\u00e9cembre";
        return "";
    }

    /** Date key for storage: "2026-11-27". */
    public static String eventDateKey(int year, int month, int day) {
        return year + "-" + pad2(month) + "-" + pad2(day);
    }

    /** SharedPreferences key for a day's event text. */
    public static String eventTextKey(String dateKey) {
        return "evt_" + dateKey;
    }

    /** SharedPreferences key for a day's event picture key. */
    public static String eventPicKey(String dateKey) {
        return "evtpic_" + dateKey;
    }

    /** SharedPreferences key for a day's activity override. */
    public static String eventActivityKey(String dateKey) {
        return "evtact_" + dateKey;
    }

    /** All picture keys the picker offers, in display order.
        The TV's 6 (swim, teacher, art, pizza, family, popsicle)
        plus holiday, cake and school. */
    public static final String[] PICTURE_KEYS = {
        "swim", "teacher", "art", "pizza", "family", "popsicle", "holiday", "cake", "school", "spring", "autumn", "summer"
    };

    /** True only for one of the 12 picture keys. */
    public static boolean isPictureKey(String key) {
        if (key == null) return false;
        for (int i = 0; i < PICTURE_KEYS.length; i++) if (PICTURE_KEYS[i].equals(key)) return true;
        return false;
    }

    /** Picture key for a day-of-week: swim, teacher, art, pizza,
        family or popsicle (Sunday). */
    public static String calendarPicture(int dow) {
        if (dow == 2) return "swim";
        if (dow == 3 || dow == 4) return "teacher";
        if (dow == 5) return "art";
        if (dow == 6) return "pizza";
        if (dow == 7) return "family";
        if (dow == 1) return "popsicle";
        return "";
    }

    /** Picture key for a date: the picture matches the holiday type --
        Christmas tree only for Christmas-season holidays (Christmas Day,
        Christmas break, Boxing Day, New Year's Day), spring flowers for
        March break / Good Friday / Easter Monday, autumn leaves for
        Thanksgiving, a sunny beach for Summer break, family for Family
        Day and the other days off (Labour Day, Victoria Day, Canada Day,
        Board holiday). PD days keep their activity picture - the purple
        badge says "No school". */
    public static String calendarPictureForDate(int year, int month, int day) {
        String h = schoolHolidayName(year, month, day);
        if (h != null) {
            if (h.contains("Christmas") || h.contains("Boxing") || h.contains("New Year")) return "holiday";
            if (h.contains("March break") || h.contains("Good Friday") || h.contains("Easter")) return "spring";
            if (h.contains("Thanksgiving")) return "autumn";
            if (h.contains("Summer break")) return "summer";
            return "family";
        }
        // v1.1: a school-event day shows the school picture.
        if (schoolEventText(year, month, day).length() > 0) return "school";
        return calendarPicture(dayOfWeek(year, month, day));
    }

    /** Short activity word for a small month cell. */
    public static String calendarShortActivity(int dow) {
        if (dow == 2) return "Piscine";
        if (dow == 3 || dow == 4) return "Jack";
        if (dow == 5) return "Art";
        if (dow == 6) return "Pizza";
        if (dow == 7 || dow == 1) return "Famille";
        return "";
    }
    public static boolean isMusic(String genre, String pkg) {
        String g = genre == null ? "" : genre.toLowerCase(Locale.US);
        if (g.contains("music")) return true;
        if (pkg != null && (pkg.contains("music") || pkg.contains("spotify"))) return true;
        return false;
    }

    /** Fuller music test that also reads the title/description. His Watch Next rows
        rarely carry a genre, and his SmartTube song picks are Arabic titles or
        "Artist ft Artist - Song" shapes -- genre alone left the Music row empty.
        v3.68: SmartTube music videos are "Artist - Song" (e.g. "Fadel Chaker -
        Nam El Layl") with no music keyword in the title, so a SmartTube item
        whose title has " - " counts as music -- otherwise songs pollute Top
        picks, which is movies only.
        Speed: same as isKidsFull -- the keyword list is a static constant,
        not rebuilt on every card. */
    private static final String[] MUSIC_KW = { "music", "song", "songs", " remix", "dj ", "album", "concert",
        "playlist", "greatest hits", "top hits", " feat", " ft ", "official audio",
        "\u0627\u063a\u0627\u0646\u064a", "\u0623\u063a\u0627\u0646\u064a",
        "\u0645\u0648\u0633\u064a\u0642\u0649", "\u0637\u0631\u0628", "\u0631\u0627\u062f\u064a\u0648" };

    public static boolean isMusicFull(String genre, String pkg, String title, String desc) {
        if (isMusic(genre, pkg)) return true;
        String t = ((title == null ? "" : title) + " " + (desc == null ? "" : desc)).toLowerCase(Locale.US);
        if (pkg != null && pkg.contains("smarttube") && title != null && title.contains(" - ")) return true;
        for (String k : MUSIC_KW) if (t.contains(k)) return true;
        return false;
    }

    /** Weather ring color: always the theme accent (gold on his theme).
     *  v3.54: the temperature bands are gone -- the ring follows the theme,
     *  the fill fraction still comes from the temperature. */

    /** Theme-aware ring color: the ring is the theme accent at any temperature. */
    public static int wxRingColorFor(int temp, int accent) {
        return accent;
    }

    /** Temperature mapped to ring fill: -10C nearly empty, 35C full. */
    public static float wxRingFrac(int temp) {
        float f = (temp + 10) / 45f;
        return Math.max(0.05f, Math.min(1f, f));
    }

    /** Weather ring diameter in dp for a widget size (0 Small, 1 Medium, 2 Large).
     *  v3.55: the ring box is this size too, so the ring and the centred
     *  temperature always share a centre -- Small used to put a 64dp ring
     *  top-left in a fixed 96dp box while the text was centred in the box. */
    public static int wxRingSize(int size) { return size == 0 ? 64 : size == 2 ? 110 : 96; }

    /** Which Continue watching row a card belongs in: kids first, then music, else films. */
    public static String rowFor(String genre, String rating, String pkg) {
        if (isKids(genre, rating, pkg)) return "kids";
        if (isMusic(genre, pkg)) return "music";
        return "films";
    }

    /** Dedupe key for Top picks rows (title + app). */
    public static String dedupeKey(String title, String pkg) {
        return title + "|" + pkg;
    }

    /** Dedupe key for store rows: the same title from the same app with the same intent is one card. */
    public static String dedupeKey(String title, String pkg, String intentUri) {
        return title + "|" + pkg + "|" + intentUri;
    }

    /** Dedupe key for Continue watching: the same title from the same app with the
     * same poster art is one card (Tubi publishes the same show three times with
     * blank art). Distinct posters survive, so real episodes are kept. */
    public static String watchDedupeKey(String title, String pkg, String poster) {
        // 253: title only -- same show from recorded opens + provider
        // (Sakrat Al Hob twice, his photo) must collapse to one.
        return title == null ? "" : title.trim().toLowerCase(java.util.Locale.US);
    }

    /** Junk Top picks: utility apps publishing status cards, not video
     * (Send Files to TV publishes "Transfer Service Active"). */
    public static boolean isJunkPick(String pkg, String title) {
        if ("com.yablio.sendfilestotv".equals(pkg)) return true;
        if (title != null && "Transfer Service Active".equalsIgnoreCase(title.trim())) return true;
        return false;
    }

    // ---------- YouTube ----------

    // Precompiled once: extractVideoId used to recompile all four patterns on
    // every call, so a row of hundreds of picks paid that cost hundreds of times.
    private static final Pattern VID_WATCH = Pattern.compile("watch\\?v=([a-zA-Z0-9_-]{11})");
    private static final Pattern VID_SHORT = Pattern.compile("youtu\\.be/([a-zA-Z0-9_-]{11})");
    private static final Pattern VID_VND = Pattern.compile("vnd\\.youtube:(?://)?([a-zA-Z0-9_-]{11})");
    private static final Pattern VID_PARAM = Pattern.compile("[?&]video_id=([a-zA-Z0-9_-]{11})");

    /** Pulls the 11-char video ID out of a YouTube URL / intent text; null when there is none. */
    public static String extractVideoId(String s) {
        if (s == null) return null;
        Matcher m;
        m = VID_WATCH.matcher(s);
        if (m.find()) return m.group(1);
        m = VID_SHORT.matcher(s);
        if (m.find()) return m.group(1);
        m = VID_VND.matcher(s);
        if (m.find()) return m.group(1);
        m = VID_PARAM.matcher(s);
        if (m.find()) return m.group(1);
        return null;
    }

    /** v3.94: a card targets YouTube when its package is the YouTube app, or
        its intent text is a YouTube link (youtube.com / youtu.be), or it names
        the YouTube package. The last case is the one that slipped through:
        a YouTube Movies card whose intent targets the app by package
        ("intent:#Intent;...;package=com.google.android.youtube.tv;...;end")
        with no youtube.com URL in it, and the provider leaving the package
        column blank -- so a package-only or URL-only check missed it and OK
        opened the official YouTube app (his video: Meet the Parents in Top
        picks on v3.93). */
    public static boolean isYouTubeTarget(String intentUri, String pkg) {
        if ("com.google.android.youtube.tv".equals(pkg)) return true;
        if (intentUri == null) return false;
        String u = intentUri.toLowerCase(Locale.US);
        // v3.96: also "vnd.youtube" -- a YouTube card can carry a
        // vnd.youtube://VIDEO_ID intent, which has no youtube.com URL and
        // no package/component, so the earlier checks missed it and OK
        // opened the official YouTube app (his report on v3.95: Meet the
        // Parents still opened YouTube). The shell cannot read the TV
        // provider, so the exact intent is unconfirmed, but vnd.youtube is
        // the YouTube intent form the checks did not cover.
        return u.contains("youtube.com") || u.contains("youtu.be")
            || u.contains("vnd.youtube")
            || u.contains("com.google.android.youtube.tv");
    }

    // ---------- Weather ----------

    /** Scene key for an Open-Meteo weather code: clear, night, cloud, fog, rain, snow or storm. */
    public static String wxSceneKey(int code, int isDay) {
        if (code == 0 || code == 1) return isDay == 1 ? "clear" : "night";
        if (code == 2 || code == 3) return "cloud";
        if (code == 45 || code == 48) return "fog";
        if (code >= 95 && code <= 99) return "storm";
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return "snow";
        return "rain";
    }

    /** Short human label for an Open-Meteo weather code; "" for unknown codes. */
    // Icon for a weather code: same bands as the scenes, finer for clear/partly cloudy.
    public static String wxIconKey(int code, int isDay) {
        boolean day = isDay == 1;
        if (code == 0 || code == 1) return day ? "sun" : "moon";
        if (code == 2) return day ? "suncloud" : "mooncloud";
        if (code == 3) return "cloud";
        if (code == 45 || code == 48) return "fog";
        if (code >= 95 && code <= 99) return "storm";
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return "snow";
        if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82)) return "rain";
        return "cloud";
    }

    // "2026-10-20T07:38" -> "7:38 AM"
    public static String sunTimeFmt(String iso) {
        if (iso == null || iso.length() < 16) return "";
        try {
            int hh = Integer.parseInt(iso.substring(11, 13));
            String mm = iso.substring(14, 16);
            String ap = hh < 12 ? "AM" : "PM";
            int h12 = hh % 12;
            if (h12 == 0) h12 = 12;
            return h12 + ":" + mm + " " + ap;
        } catch (Exception e) { return ""; }
    }

    // Day length between two Open-Meteo ISO times -> "10 h 46 min"
    public static String dayLength(String riseIso, String setIso) {
        if (riseIso == null || setIso == null || riseIso.length() < 16 || setIso.length() < 16) return "";
        try {
            int r = Integer.parseInt(riseIso.substring(11, 13)) * 60 + Integer.parseInt(riseIso.substring(14, 16));
            int s = Integer.parseInt(setIso.substring(11, 13)) * 60 + Integer.parseInt(setIso.substring(14, 16));
            int diff = s - r;
            if (diff < 0) return "";
            return (diff / 60) + " h " + (diff % 60) + " min";
        } catch (Exception e) { return ""; }
    }

    // "12 min ago" / "3 h ago" / "2 d ago" for a news timestamp.
    public static String newsAge(long pubMs, long nowMs) {
        long min = (nowMs - pubMs) / 60000;
        if (min < 1) return "just now";
        if (min < 60) return min + " min ago";
        if (min < 1440) return (min / 60) + " h ago";
        return (min / 1440) + " d ago";
    }

    public static String wxLabel(int c) {
        if (c == 0) return "Clear";
        if (c == 1) return "Mainly clear";
        if (c == 2) return "Partly cloudy";
        if (c == 3) return "Overcast";
        if (c == 45 || c == 48) return "Fog";
        if (c >= 51 && c <= 57) return "Drizzle";
        if (c >= 61 && c <= 67) return "Rain";
        if (c >= 71 && c <= 77) return "Snow";
        if (c >= 80 && c <= 82) return "Showers";
        if (c == 85 || c == 86) return "Snow showers";
        if (c >= 95 && c <= 99) return "Thunderstorm";
        return "";
    }

    // ---------- App ordering ----------

    /**
     * App ordering (v3.91, speed): parse the saved order ONCE into a map.
     * The old compareOrder rebuilt "," + orderCsv + "," and scanned it twice
     * on EVERY comparison, so sorting N apps cost O(N log N) string rebuilds
     * on the UI thread (fillApps). Callers that sort must build this map once
     * per refresh and use the map-based compareOrder below -- two HashMap
     * lookups per comparison, no string work at all.
     */
    public static java.util.Map<String, Integer> orderMap(String orderCsv) {
        java.util.Map<String, Integer> pos = new java.util.HashMap<String, Integer>();
        if (orderCsv == null || orderCsv.length() == 0) return pos;
        String[] parts = orderCsv.split(",");
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i];
            if (p.length() > 0 && !pos.containsKey(p)) pos.put(p, Integer.valueOf(i));
        }
        return pos;
    }

    /** Compare two packages by saved order using a prebuilt map. Unknown apps
     *  sort after saved ones, equal among themselves. */
    public static int compareOrder(java.util.Map<String, Integer> pos, String pkgA, String pkgB) {
        Integer ia = pos == null ? null : pos.get(pkgA);
        Integer ib = pos == null ? null : pos.get(pkgB);
        int a = ia == null ? 1000000 : ia.intValue();
        int b = ib == null ? 1000000 : ib.intValue();
        return a - b;
    }

    /**
     * Compares two packages against the saved order (comma-separated, from
     * long-press > Move). Saved apps come first in saved order; unsaved apps
     * go after, equal among themselves. Delimiter-wrapped matching, so
     * "com.tubi" never matches inside "com.tubitv".
     * Single-comparison convenience only -- do NOT use inside a sort; build
     * orderMap once and use compareOrder(Map, ...) instead (see above).
     */
    public static int compareOrder(String orderCsv, String pkgA, String pkgB) {
        return compareOrder(orderMap(orderCsv), pkgA, pkgB);
    }
    // ---------- v3.47: languages, widget sizes/order, themes ----------

    /** Next language in the cycle: English -> French -> Arabic -> English. */
    public static String langNext(String lang) {
        if ("en".equals(lang)) return "fr";
        if ("fr".equals(lang)) return "ar";
        return "en";
    }

    /** Arabic is the only right-to-left language in the launcher. */
    public static boolean isRtl(String lang) { return "ar".equals(lang); }

    /** Launcher label for a language key (en/fr/ar). Unknown keys fall back to the key itself. */
    public static String tr(String lang, String key) {
        if (key == null) return "";
        String l = lang == null ? "en" : lang;
        if ("home".equals(key)) {
            if ("fr".equals(l)) return "Accueil";
            if ("ar".equals(l)) return "\u0627\u0644\u0631\u0626\u064a\u0633\u064a\u0629";
            return "Home";
        }
        if ("categories".equals(key)) {
            if ("fr".equals(l)) return "Cat\u00e9gories";
            if ("ar".equals(l)) return "\u0627\u0644\u0641\u0626\u0627\u062a";
            return "Categories";
        }
        if ("theme".equals(key)) {
            if ("fr".equals(l)) return "Th\u00e8me";
            if ("ar".equals(l)) return "\u0627\u0644\u0633\u0645\u0629";
            return "Theme";
        }
        if ("calendar".equals(key)) {
            if ("fr".equals(l)) return "Calendrier";
            if ("ar".equals(l)) return "\u0627\u0644\u062a\u0642\u0648\u064a\u0645";
            return "Calendar";
        }
        if ("widgets".equals(key)) {
            if ("fr".equals(l)) return "Widgets";
            if ("ar".equals(l)) return "\u0627\u0644\u0648\u062f\u062c\u0627\u062a";
            return "Widgets";
        }
        if ("watching".equals(key)) {
            if ("fr".equals(l)) return "Regarder";
            if ("ar".equals(l)) return "\u0645\u0634\u0627\u0647\u062f\u0629";
            return "Watching";
        }
        if ("settings".equals(key)) {
            if ("fr".equals(l)) return "Param\u00e8tres";
            if ("ar".equals(l)) return "\u0627\u0644\u0625\u0639\u062f\u0627\u062f\u0627\u062a";
            return "Settings";
        }
        if ("language".equals(key)) {
            if ("fr".equals(l)) return "Langue";
            if ("ar".equals(l)) return "\u0627\u0644\u0644\u063a\u0629";
            return "Language";
        }
        if ("your_apps".equals(key)) {
            if ("fr".equals(l)) return "Vos applications";
            if ("ar".equals(l)) return "\u062a\u0637\u0628\u064a\u0642\u0627\u062a\u0643";
            return "Your apps";
        }
        if ("apps".equals(key)) {
            if ("fr".equals(l)) return "Applications";
            if ("ar".equals(l)) return "\u0627\u0644\u062a\u0637\u0628\u064a\u0642\u0627\u062a";
            return "Apps";
        }
        // v4.18: renamed to "Continue watching Family" (his ask) -- the
        // main row is the family's, the kids row follows right after it.
        if ("continue_watching".equals(key)) {
            if ("fr".equals(l)) return "Continuer \u00e0 regarder (Famille)";
            if ("ar".equals(l)) return "\u0645\u062a\u0627\u0628\u0639\u0629 \u0627\u0644\u0645\u0634\u0627\u0647\u062f\u0629 (\u0627\u0644\u0639\u0627\u0626\u0644\u0629)";
            return "Continue watching Family";
        }
        if ("top_picks".equals(key)) {
            if ("fr".equals(l)) return "S\u00e9lection pour vous";
            if ("ar".equals(l)) return "\u0645\u062e\u062a\u0627\u0631\u0627\u062a \u0644\u0643";
            return "Top picks for you";
        }
        if ("live_tv".equals(key)) {
            if ("fr".equals(l)) return "TV en direct";
            if ("ar".equals(l)) return "\u062a\u0644\u0641\u0632\u064a\u0648\u0646 \u0645\u0628\u0627\u0634\u0631";
            return "Live TV";
        }
        // v1.1 (2026-12-10): the Radio tab, next to Live TV.
        if ("radio".equals(key)) {
            if ("fr".equals(l)) return "Radio";
            if ("ar".equals(l)) return "\u0631\u0627\u062f\u064a\u0648";
            return "Radio";
        }
        if ("music".equals(key)) {
            if ("fr".equals(l)) return "Musique";
            if ("ar".equals(l)) return "\u0645\u0648\u0633\u064a\u0642\u0649";
            return "Music";
        }
        // v4.18: renamed to "Continue watching Kids" (his ask) -- it now
        // sits right after Continue watching Family.
        if ("kids".equals(key)) {
            if ("fr".equals(l)) return "Continuer \u00e0 regarder (Enfants)";
            if ("ar".equals(l)) return "\u0645\u062a\u0627\u0628\u0639\u0629 \u0627\u0644\u0645\u0634\u0627\u0647\u062f\u0629 (\u0627\u0644\u0623\u0637\u0641\u0627\u0644)";
            return "Continue watching Kids";
        }
        if ("news".equals(key)) {
            if ("fr".equals(l)) return "Actualit\u00e9s";
            if ("ar".equals(l)) return "\u0627\u0644\u0623\u062e\u0628\u0627\u0631";
            return "News";
        }
        // v1.1: the Arabic tab in Watching (Al Ostora).
        if ("arabic".equals(key)) {
            if ("fr".equals(l)) return "Arabe";
            if ("ar".equals(l)) return "\u0627\u0644\u0639\u0631\u0628\u064a\u0629";
            return "Arabic";
        }
        if ("shortcuts".equals(key)) {
            if ("fr".equals(l)) return "Raccourcis";
            if ("ar".equals(l)) return "\u0627\u062e\u062a\u0635\u0627\u0631\u0627\u062a";
            return "Shortcuts";
        }
        if ("weather".equals(key)) {
            if ("fr".equals(l)) return "M\u00c9T\u00c9O - KITCHENER";
            if ("ar".equals(l)) return "\u0637\u0642\u0633 \u0643\u064a\u062a\u0634\u0646\u0631";
            return "WEATHER - KITCHENER";
        }
        if ("sun".equals(key)) {
            if ("fr".equals(l)) return "SOLEIL - KITCHENER";
            if ("ar".equals(l)) return "\u0627\u0644\u0634\u0645\u0633";
            return "SUN - KITCHENER";
        }
        // v1.1: Matches today + Top movies & series widgets (his ask 2026-11-30).
        if ("matches_today".equals(key)) {
            if ("fr".equals(l)) return "Matchs aujourd'hui";
            if ("ar".equals(l)) return "\u0645\u0628\u0627\u0631\u064a\u0627\u062a \u0627\u0644\u064a\u0648\u0645";
            return "Matches today";
        }
        if ("top_picks".equals(key)) {
            if ("fr".equals(l)) return "Top films & s\u00e9ries";
            if ("ar".equals(l)) return "\u0623\u0641\u0636\u0644 \u0627\u0644\u0623\u0641\u0644\u0627\u0645 \u0648\u0627\u0644\u0645\u0633\u0644\u0633\u0644\u0627\u062a";
            return "Top movies & series";
        }
        if ("box_care".equals(key)) {
            if ("fr".equals(l)) return "ENTRETIEN DU BO\u00ceTIER";
            if ("ar".equals(l)) return "\u0627\u0644\u0639\u0646\u0627\u064a\u0629 \u0628\u0627\u0644\u062c\u0647\u0627\u0632";
            return "BOX CARE";
        }
        if ("clear_ram".equals(key)) {
            if ("fr".equals(l)) return "Lib\u00e9rer la RAM";
            if ("ar".equals(l)) return "\u062a\u062d\u0631\u064a\u0631 \u0627\u0644\u0630\u0627\u0643\u0631\u0629";
            return "Clear RAM";
        }
        if ("speed_test".equals(key)) {
            if ("fr".equals(l)) return "Test de vitesse";
            if ("ar".equals(l)) return "\u0627\u062e\u062a\u0628\u0627\u0631 \u0627\u0644\u0633\u0631\u0639\u0629";
            return "Speed test";
        }
        if ("now_playing".equals(key)) {
            if ("fr".equals(l)) return "EN COURS DE LECTURE";
            if ("ar".equals(l)) return "\u0642\u064a\u062f \u0627\u0644\u062a\u0634\u063a\u064a\u0644";
            return "NOW PLAYING";
        }
        if ("morning".equals(key)) {
            if ("fr".equals(l)) return "BONJOUR";
            if ("ar".equals(l)) return "\u0635\u0628\u0627\u062d \u0627\u0644\u062e\u064a\u0631";
            return "GOOD MORNING";
        }
        if ("afternoon".equals(key)) {
            if ("fr".equals(l)) return "BON APR\u00c8S-MIDI";
            if ("ar".equals(l)) return "\u0637\u0627\u0628 \u064a\u0648\u0645\u0643";
            return "GOOD AFTERNOON";
        }
        if ("evening".equals(key)) {
            if ("fr".equals(l)) return "BONSOIR";
            if ("ar".equals(l)) return "\u0645\u0633\u0627\u0621 \u0627\u0644\u062e\u064a\u0631";
            return "GOOD EVENING";
        }
        return key;
    }

    /** Widget height in dp: 0 small (the new default), 1 medium (the old size), 2 large. */
    public static int widgetHeight(int size) {
        if (size == 0) return 130;
        if (size == 2) return 190;
        return 160;
    }

    public static String widgetSizeName(int size) {
        if (size == 0) return "Small";
        if (size == 2) return "Large";
        return "Medium";
    }

    /** Default widget order for the third line (the widgets row). */
    // v1.1: the Weather card is gone (his ask 2026-11-30) -- the weather
    // lives in the corner block in the header now, so it is not a widget.
    // v1.1: Matches today + Top movies & series added (his ask 2026-11-30).
    public static String widgetOrderDefault() { return "matches,toppicks,nowplaying"; }

    /** Default widget order for the Kids profile (v3.60): the Timer first
     *  so the child always sees the time left, then the Clock (time + day).
     *  No music bar in Kids. v1.1: the Weather card is gone (his ask
     *  2026-11-30) -- weather lives in the header corner block now.
     *  Matches today is in (football scores are fine for kids); Top
     *  movies & series stays Family-only (Tubi trending is not
     *  kids-filtered). */
    public static String widgetOrderDefaultKids() { return "timer,clock"; }

    /** Move one widget one step left (-1) or right (+1) inside a comma order; no-op at the ends. */
    public static String moveWidget(String orderCsv, String widget, int dir) {
        if (orderCsv == null || widget == null || dir == 0) return orderCsv == null ? "" : orderCsv;
        String[] parts = orderCsv.split(",");
        int i = -1;
        for (int k = 0; k < parts.length; k++) if (widget.equals(parts[k])) i = k;
        if (i < 0) return orderCsv;
        int j = i + dir;
        if (j < 0 || j >= parts.length) return orderCsv;
        String tmp = parts[i]; parts[i] = parts[j]; parts[j] = tmp;
        StringBuilder b = new StringBuilder();
        for (int k = 0; k < parts.length; k++) { if (k > 0) b.append(","); b.append(parts[k]); }
        return b.toString();
    }

    /** Continue watching cap per source app (v3.48, v4.13): YouTube gets 20
     *  so his longer history shows; every other app gets 12 so more apps
     *  show up in the row, while one loud app (Tubi) still cannot flood
     *  it and bury YouTube. */
    public static int watchCapFor(String pkg) {
        if ("com.google.android.youtube.tv".equals(pkg)) return 50; // 251: history one by one
        return 12;
    }

    /** SmartTube package candidates, newest first (v3.50): the current
     *  official stable installs as org.smarttube.stable (verified from the
     *  project's own stable link, v32.71) -- the old com.teamsmart package
     *  name is why v3.49 said "not installed" when SmartTube was on the box.
     *  The beta and the legacy package stay as fallbacks. */
    public static String[] youtubeMusicPkgs() {
        return new String[] { "org.smarttube.stable", "org.smarttube.beta", "com.teamsmart.videomanager.tv" };
    }

    /** v3.55: packages whose media notification carries the Now Playing title.
     *  v1.2 code 235 (his report Dec 12, 2026: YouTube Music playing,
     *  widget did not detect it): the official YouTube Music and
     *  YouTube apps were missing from this list. */
    // v1.2 code 240 (his ask Dec 12, 2026): his YouTube Music is
    // the ReVanced build, so it counts as YT Music everywhere.
    // v1.2 code 240 (his ask Dec 12, 2026): themes organized by
    // alphabet -- sort key ignores accents and case, so
    // "Esperance" with an accent still files under E.
    public static String themeSortKey(String name) {
        if (name == null) return "";
        String n = java.text.Normalizer.normalize(name, java.text.Normalizer.Form.NFD);
        return n.replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.US);
    }

    // v1.2 code 240 (his ask Dec 12, 2026): themes by category --
    // Teams, Mosques, Holidays, Kids, Colours; A-Z inside each.
    public static int themeCategory(String key) {
        if (key == null) return 4;
        if (key.equals("esperance") || key.equals("africain") || key.equals("beja")
                || key.equals("arsenal") || key.equals("psg")
                || key.equals("realmadrid") || key.equals("barca")) return 0;
        if (key.equals("nightmosque") || key.equals("mosquesunset")
                || key.equals("mosqueblue") || key.equals("mosquedesert")) return 1;
        if (key.equals("eid") || key.equals("ramadan") || key.equals("mouled")
                || key.equals("christmas") || key.equals("halloween")
                || key.equals("eidadha") || key.equals("hijri")
                || key.equals("ashura") || key.equals("hajj")
                || key.equals("newyear")) return 2;
        if (key.equals("kids") || key.equals("pokemon") || key.equals("conan")
                || key.equals("spongebob") || key.equals("pawpatrol")) return 3;
        return 4;
    }
    public static String themeCategoryName(int cat) {
        return cat == 0 ? "Teams" : cat == 1 ? "Mosques"
                : cat == 2 ? "Holidays" : cat == 3 ? "Kids" : "Colours";
    }

    public static boolean isYtMusicPkg(String pkg) {
        return "com.google.android.apps.youtube.music".equals(pkg)
                || "app.revanced.android.apps.youtube.music".equals(pkg)
                || "app.rvx.android.apps.youtube.music".equals(pkg);
    }

    public static boolean isNowPlayingApp(String pkg) {
        if (pkg == null) return false;
        for (String p : youtubeMusicPkgs()) if (p.equals(pkg)) return true;
        if ("com.google.android.youtube.tv".equals(pkg)) return true;
        if ("com.google.android.youtube".equals(pkg)) return true;
        if (isYtMusicPkg(pkg)) return true;
        if ("com.spotify.tv.android".equals(pkg)) return true;
        if ("com.spotify.music".equals(pkg)) return true;
        return false;
    }

    /** Short app label for the Now Playing bar. */
    public static String nowPlayingAppLabel(String pkg) {
        if (pkg == null) return "YouTube";
        for (String p : youtubeMusicPkgs()) if (p.equals(pkg)) return "YouTube (SmartTube)";
        if ("com.google.android.youtube.tv".equals(pkg)) return "YouTube";
        if ("com.google.android.youtube".equals(pkg)) return "YouTube";
        if (isYtMusicPkg(pkg)) return "YouTube Music";
        if ("com.spotify.tv.android".equals(pkg) || "com.spotify.music".equals(pkg)) return "Spotify";
        // v1.2 (2026-12-11, his ask): background radio -- the launcher's
        // own MediaSession is the radio, so the bar reads
        // "Radio - Mosaique FM" instead of "YouTube - Mosaique FM".
        if ("com.bacem.launcher".equals(pkg)) return "Radio";
        return "YouTube";
    }

    /** v1.2: Prev/Next station index for background radio, wrapping at
     *  both ends of the category list. */
    public static int radioStep(int index, int count, int delta) {
        if (count <= 0) return 0;
        int n = (index + delta) % count;
        return n < 0 ? n + count : n;
    }

    /** Now Playing bar text: "App - Title", or "App - playing in background"
     *  when there is no title yet (listener off, or nothing posted). */
    public static String nowPlayingTitle(String appLabel, String title) {
        if (appLabel == null || appLabel.length() == 0) appLabel = "YouTube";
        if (title == null) title = "";
        title = title.trim();
        if (title.length() == 0) return appLabel + " - playing in background";
        return appLabel + " - " + title;
    }

    /** YouTube thumbnail for a Watch Next / Top picks card whose publisher
     *  gave no poster art (v3.50): derived from the video ID in its intent
     *  URI. The YouTube app publishes no poster in its Watch Next rows, so
     *  without this every Continue watching card stays on the flat fallback.
     *  Null when the intent carries no video ID (non-YouTube cards). */
    public static String ytThumbUrl(String intentUri) {
        String id = extractVideoId(intentUri);
        return id == null ? null : "https://i.ytimg.com/vi/" + id + "/mqdefault.jpg";
    }

    /** Live subline under a hero slogan (v3.49): the line that used to be
     *  painted into the hero picture now lives in the layout, once. */
    public static String heroSubline(String theme) {
        if ("beja".equals(theme)) return "Red and white \u00b7 Stade Boujemaa Kmiti";
        if ("arsenal".equals(theme)) return "Victoria Concordia Crescit";
        if ("psg".equals(theme)) return "Allez Paris Saint-Germain";
        if ("realmadrid".equals(theme)) return "Hala Madrid";
        if ("barca".equals(theme)) return "M\u00e9s que un club";
        return "";
    }

    /** Accent colour for a theme key (0 when the key is unknown - caller falls back to gold). */
    public static int themeAccent(String key) {
        if ("gold".equals(key)) return 0xFFE8C874;
        if ("classic".equals(key)) return 0xFFFFFFFF;
        if ("ocean".equals(key)) return 0xFF4DD0E1;
        if ("midnight".equals(key)) return 0xFF64B5F6;
        if ("crimson".equals(key)) return 0xFFEF5350;
        if ("emerald".equals(key)) return 0xFF66BB6A;
        if ("sunset".equals(key)) return 0xFFFFA726;
        if ("violet".equals(key)) return 0xFFAB47BC;
        if ("sport".equals(key)) return 0xFF00C853;
        if ("forest".equals(key)) return 0xFF2E7D32;
        if ("royal".equals(key)) return 0xFF7C4DFF;
        if ("coral".equals(key)) return 0xFFFF6E40;
        if ("esperance".equals(key)) return 0xFFFFD200;
        if ("africain".equals(key)) return 0xFFE30613;
        if ("beja".equals(key)) return 0xFFD50000;
        if ("arsenal".equals(key)) return 0xFFEF0107;
        if ("psg".equals(key)) return 0xFF004170;
        if ("realmadrid".equals(key)) return 0xFFFEBE10;
        if ("barca".equals(key)) return 0xFFA50044;
        if ("vicesunset".equals(key)) return 0xFFFF4081;
        if ("sky".equals(key)) return 0xFF29B6F6;
        if ("rose".equals(key)) return 0xFFF48FB1;
        // v1.1: bright happy themes -- vivid accents to match the pictures.
        if ("sunshine".equals(key)) return 0xFFFFC107;
        if ("candy".equals(key)) return 0xFFFF4081;
        // v1.2 code 240: joyful themes + IT.
        if ("rainbow".equals(key)) return 0xFFFF4081;
        if ("bubblegum".equals(key)) return 0xFFFF80AB;
        if ("peach".equals(key)) return 0xFFFFAB91;
        if ("mint".equals(key)) return 0xFF69F0AE;
        if ("it".equals(key)) return 0xFF00E5FF;
        if ("aqua".equals(key)) return 0xFF00E5FF;
        if ("lime".equals(key)) return 0xFF76FF03;
        if ("nightmosque".equals(key)) return 0xFF8AB4F8;
        if ("mosquesunset".equals(key)) return 0xFFFF9E57;
        if ("mosqueblue".equals(key)) return 0xFF7FB3FF;
        if ("mosquedesert".equals(key)) return 0xFFE8B04B;
        if ("eid".equals(key)) return 0xFFFFC107;
        if ("ramadan".equals(key)) return 0xFF7C4DFF;
        if ("mouled".equals(key)) return 0xFF2E7D32;
        if ("christmas".equals(key)) return 0xFFFFFFFF;
        if ("halloween".equals(key)) return 0xFFFF6D00;
        if ("eidadha".equals(key)) return 0xFFD84315;
        if ("hijri".equals(key)) return 0xFF283593;
        if ("ashura".equals(key)) return 0xFF37474F;
        if ("hajj".equals(key)) return 0xFF6D4C41;
        if ("newyear".equals(key)) return 0xFF00ACC1;
        if ("kids".equals(key)) return 0xFFEC407A;
        // v4.39: cartoon themes.
        if ("pokemon".equals(key)) return 0xFFF9A825;
        if ("conan".equals(key)) return 0xFFD32F2F;
        if ("spongebob".equals(key)) return 0xFFFFEB3B;
        if ("pawpatrol".equals(key)) return 0xFF1E88E5;
        return 0;
    }

    /** v3.55: how many rolling pictures a theme has -- 4 for the event themes,
     *  1 for the team / mosque themes (their hero, 3 more come later),
     *  0 for the plain colour themes (wallpaper / palette instead).
     *  v3.56: the plain themes have 4 pictures each now too -- every known
     *  theme rolls pictures; only an unknown key returns 0. */
    public static int themePicCount(String key) {
        if ("eid".equals(key) || "ramadan".equals(key) || "mouled".equals(key)
                || "christmas".equals(key) || "halloween".equals(key)
                || "eidadha".equals(key) || "hijri".equals(key) || "ashura".equals(key)
                || "hajj".equals(key) || "newyear".equals(key) || "kids".equals(key)) return 4;
        if ("gold".equals(key) || "classic".equals(key) || "ocean".equals(key)
                || "midnight".equals(key) || "crimson".equals(key) || "emerald".equals(key)
                || "sunset".equals(key) || "violet".equals(key) || "sport".equals(key)
                || "forest".equals(key) || "royal".equals(key) || "coral".equals(key)
                || "vicesunset".equals(key) || "sky".equals(key) || "rose".equals(key)) return 4;
        // v1.1: the bright happy themes have one bright picture each.
        if ("sunshine".equals(key) || "candy".equals(key) || "aqua".equals(key)
                || "lime".equals(key)) return 1;
        if ("esperance".equals(key) || "africain".equals(key) || "beja".equals(key)
                || "arsenal".equals(key) || "psg".equals(key) || "realmadrid".equals(key)
                || "barca".equals(key) || "nightmosque".equals(key) || "mosquesunset".equals(key)
                || "mosqueblue".equals(key) || "mosquedesert".equals(key)) return 1;
        return 0;
    }

    /** Club hero themes: the focus headline stays the club slogan instead of following the card. */
    public static boolean isHeroTheme(String key) {
        return "esperance".equals(key) || "africain".equals(key) || "beja".equals(key) || "arsenal".equals(key) || "psg".equals(key) || "realmadrid".equals(key) || "barca".equals(key);
    }

    // v1.1 (2026-12-10): grouped Live TV sidebar -- which rows are
    // visible. Each row has a level (0 = top group, 1 = sub-list,
    // 2 = sub-sub-list), the group it belongs to (group, -1 for a
    // top-level group header) and, for a header, the group it IS
    // (groupId, -1 for a leaf). parent[g] is the parent group of
    // group g (-1 for a top-level group). A row shows when every
    // ancestor group is expanded. kidsOnly: -1 = show all groups;
    // else only that group (its header and children). Returns the
    // indices of the visible rows, in order. Pure logic, no UI.
    public static int[] visibleSidebarRows(int[] level, int[] group, int[] groupId, int[] parent, boolean[] expanded, int kidsOnly) {
        java.util.ArrayList<Integer> out = new java.util.ArrayList<Integer>();
        for (int i = 0; i < level.length; i++) {
            int g = group[i];
            int gid = groupId[i];
            // Kids filter: only the kids group header and its children.
            if (kidsOnly >= 0) {
                boolean inKids = (gid == kidsOnly) || (g == kidsOnly);
                if (!inKids) continue;
            }
            if (g < 0) { out.add(i); continue; }
            boolean ok = g < expanded.length && expanded[g];
            int p = (g < parent.length) ? parent[g] : -1;
            while (ok && p >= 0) {
                ok = p < expanded.length && expanded[p];
                p = (p < parent.length) ? parent[p] : -1;
            }
            if (ok) out.add(i);
        }
        int[] r = new int[out.size()];
        for (int i = 0; i < out.size(); i++) r[i] = out.get(i);
        return r;
    }

    // v1.1 (2026-12-11, his ask): Kids app blocker -- when the box is in
    // the Kids profile, only the Kids apps may run. Anything else that
    // comes to the foreground (a remote shortcut button, voice, a
    // notification) is blocked. Pure so it is unit-tested: true means
    // block this package. The allow-list is the parent-picked kids_apps
    // plus the packages Cemba's own Kids UI opens itself -- if those
    // were blocked, tapping a Kids card would be blocked too. Cemba
    // itself, the Play Store (the Apps tab offers it first in Kids
    // mode), the official YouTube app (Kids Live TV channels open
    // there, v4.44), YouTube Kids, Cobalt (Kids song/cartoon searches
    // and Watching cards) are always allowed. 285: the nine Android Kids games
    // left this list with the old Games grid; our own games run inside
    // Cemba itself, which is already allowed. System
    // UI, the keyboard and Settings are exempt too: the Usage-access
    // permission screen lives in Settings, and the blocker must never
    // cover the very screen that turns it on. SmartTube is NOT exempt
    // -- the music row is hidden in Kids mode, so nothing in Kids
    // opens it; a remote button opening it gets blocked.
    public static final String[] BLOCKER_ALWAYS_ALLOWED = {
        "com.bacem.launcher",
        "com.android.vending",
        "com.google.android.youtube.tv",
        "com.google.android.youtube",
        "com.google.android.apps.youtube.kids",
        "io.gh.reisxd.tizentube.cobalt",
        "io.gh.reisxd.tizentube.cobalu",
        "com.bacem.youtubekids", // 274: our YouTube Kids
        "io.gh.reisxd.tizentube.cobalt.ab",
        "com.android.systemui",
        "com.google.android.inputmethod.latin",
        "com.android.inputmethod.latin",
        "com.android.tv.settings",
        "com.android.settings"
    };

    public static boolean isBlockerTarget(String pkg, java.util.Set<String> allowed) {
        if (pkg == null || pkg.length() == 0) return false;
        if (allowed != null && allowed.contains(pkg)) return false;
        for (String a : BLOCKER_ALWAYS_ALLOWED) if (a.equals(pkg)) return false;
        return true;
    }

    // v1.2 (2026-12-11, his ask): sleep timer -- the Settings row cycles
    // Off -> 30 -> 60 -> 90 -> Off (minutes). Pure logic, unit-tested.
    public static int sleepNextDuration(int current) {
        if (current == 0) return 30;
        if (current == 30) return 60;
        if (current == 60) return 90;
        return 0;
    }
    // Whole minutes left until the end time, never below 0.
    public static int sleepRemainingMin(long endMs, long nowMs) {
        if (endMs <= nowMs) return 0;
        return (int) ((endMs - nowMs) / 60000L);
    }

    // v1.2 (2026-12-11, his ask): Podcasts row in Watching -- the
    // recently-opened YouTube podcasts, newest first. Newline-separated
    // URLs, deduped (re-opening one moves it to the front), capped at
    // max. Pure string logic, unit-tested.
    public static String recentAdd(String csv, String url, int max) {
        if (url == null || url.length() == 0) return csv == null ? "" : csv;
        java.util.LinkedHashSet<String> set = new java.util.LinkedHashSet<String>();
        set.add(url);
        if (csv != null) for (String s : csv.split("\n")) { s = s.trim(); if (s.length() > 0) set.add(s); }
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (String s : set) {
            if (max > 0 && n >= max) break;
            if (sb.length() > 0) sb.append('\n');
            sb.append(s); n++;
        }
        return sb.toString();
    }

    // v1.2 code 230 (his report Dec 11: the Now Playing bar still
    // showed SmartTube while the radio played): while the radio is
    // playing it owns the bar -- the session feed prefers it and
    // SmartTube / YouTube / Spotify notifications cannot stomp it.
    // A paused radio does not own the bar: SmartTube takes it back.
    public static boolean radioOwnsBar(boolean hasStation, boolean wantPlay) {
        return hasStation && wantPlay;
    }

    // v1.2 code 232 (his ask Dec 12, 2026): Now Playing background
    // styles -- all three from the preview, chosen in Widgets
    // settings, default Moving bars. The animation only runs while
    // something is actually playing; paused/stopped = plain bar.
    public static final int NP_BG_BARS = 0;
    public static final int NP_BG_GLOW = 1;
    public static final int NP_BG_PICTURE = 2;
    public static final int NP_BG_OFF = 3;
    public static int npBgNext(int mode) { return (mode + 1) % 4; }
    public static String npBgName(int mode) {
        switch (mode) {
            case NP_BG_GLOW: return "Colour glow";
            case NP_BG_PICTURE: return "Blurred picture";
            case NP_BG_OFF: return "Off";
            default: return "Moving bars";
        }
    }
    // Equalizer bar height 0..1 for bar i at time tMs. Two sines per
    // bar so neighbours do not move together; deterministic, no
    // state, and never fully flat while playing.
    public static double eqBarHeight(int i, long tMs) {
        double t = tMs / 1000.0;
        double v = 0.5 + 0.32 * Math.sin(t * 5.1 + i * 1.37)
                       + 0.18 * Math.sin(t * 8.7 + i * 2.91);
        if (v < 0.06) v = 0.06;
        if (v > 1.0) v = 1.0;
        return v;
    }

    // v1.2 code 233 (his ask Dec 12, 2026): the Now Playing widget
    // defaults to Radio, not SmartTube. At rest (no source yet) the
    // button reads Radio and tapping the bar opens the Radio tab.
    // Only a real YouTube / SmartTube / Spotify session switches
    // the bar to YouTube. Before this, empty source meant YouTube.
    public static final int NP_OPEN_RADIO_SCREEN = 0;
    public static final int NP_OPEN_RADIO_TAB = 1;
    public static final int NP_OPEN_YOUTUBE = 2;
    public static String npSourceLabel(String pkg, String ownPkg) {
        if (pkg == null || pkg.length() == 0) return "Radio";
        if (pkg.equals(ownPkg)) return "Radio";
        // v1.2 code 235: YouTube Music gets its own button label.
        if (isYtMusicPkg(pkg)) return "YT Music";
        if ("com.spotify.tv.android".equals(pkg) || "com.spotify.music".equals(pkg)) return "Spotify";
        return "YouTube";
    }
    public static int npOpenTarget(String pkg, String ownPkg, boolean hasStation) {
        if (hasStation && ownPkg != null && ownPkg.equals(pkg)) return NP_OPEN_RADIO_SCREEN;
        if (pkg == null || pkg.length() == 0 || pkg.equals(ownPkg)) return NP_OPEN_RADIO_TAB;
        return NP_OPEN_YOUTUBE;
    }
    // v1.2 code 235 (his yes Dec 12, 2026): long-press the widget to
    // switch app by hand -- Radio at rest switches to YouTube
    // (SmartTube History), any other source switches back to Radio.
    // Tap behaviour is unchanged.
    public static int npLongPressTarget(String pkg, String ownPkg) {
        if (pkg == null || pkg.length() == 0 || pkg.equals(ownPkg)) return NP_OPEN_YOUTUBE;
        return NP_OPEN_RADIO_TAB;
    }
    // v1.2 code 235 (his ask Dec 12, 2026): an icon on the source
    // button for each app -- radio, YT Music, SmartTube, Spotify.
    public static String npSourceIconKey(String pkg, String ownPkg) {
        if (pkg == null || pkg.length() == 0 || pkg.equals(ownPkg)) return "radio";
        if (isYtMusicPkg(pkg)) return "ytmusic";
        if ("com.spotify.tv.android".equals(pkg) || "com.spotify.music".equals(pkg)) return "spotify";
        return "smarttube";
    }
    // v1.2 code 235 (his ask Dec 12, 2026): tap the icon and choose
    // the app each time. Code 236 removed the SmartTube entry
    // because it was labelled "YouTube" and confused him; code 237
    // (same day) puts it back named SmartTube, as he asked.
    public static String[] npChooserKeys() {
        return new String[] { "radio", "smarttube", "ytmusic", "spotify" };
    }
    public static String npChooserLabel(String key) {
        if ("radio".equals(key)) return "Radio";
        if ("ytmusic".equals(key)) return "YT Music";
        if ("spotify".equals(key)) return "Spotify";
        return "SmartTube";
    }

    // v1.2 code 234 (his ask Dec 12, 2026): weather per city. The
    // box locates itself from its internet connection; these build
    // the Open-Meteo URLs for wherever it is. timezone=auto makes
    // sunrise/sunset and daily values local to the coordinates --
    // before this, Kitchener coordinates and America/Toronto were
    // written hard into every URL.
    public static String openMeteoUrl(double lat, double lon, String dailyFields) {
        return "https://api.open-meteo.com/v1/forecast?latitude="
            + String.format(java.util.Locale.US, "%.4f", lat)
            + "&longitude=" + String.format(java.util.Locale.US, "%.4f", lon)
            + "&current=temperature_2m,weather_code,is_day,relative_humidity_2m,wind_speed_10m,surface_pressure"
            + "&daily=" + dailyFields
            + "&timezone=auto";
    }
    // v1.2 code 238 (his ask Dec 12, 2026: automatic city must work
    // -- IP lookup said Toronto for his Kitchener box because his
    // provider routes through Toronto). The box now locates itself
    // from nearby Wi-Fi first; these turn coordinates into a city
    // name and a typed city into coordinates.
    public static String reverseGeocodeUrl(double lat, double lon) {
        return "https://nominatim.openstreetmap.org/reverse?lat="
            + String.format(java.util.Locale.US, "%.5f", lat)
            + "&lon=" + String.format(java.util.Locale.US, "%.5f", lon)
            + "&format=json&zoom=10";
    }
    public static String geocodeSearchUrl(String name) {
        try {
            return "https://geocoding-api.open-meteo.com/v1/search?name="
                + java.net.URLEncoder.encode(name, "UTF-8")
                + "&count=5&language=en&format=json";
        } catch (Exception e) { return ""; }
    }
    public static String openMeteoHourlyUrl(double lat, double lon) {
        return "https://api.open-meteo.com/v1/forecast?latitude="
            + String.format(java.util.Locale.US, "%.4f", lat)
            + "&longitude=" + String.format(java.util.Locale.US, "%.4f", lon)
            + "&hourly=temperature_2m"
            + "&daily=temperature_2m_max,temperature_2m_min,weather_code"
            + "&timezone=auto";
    }
}
