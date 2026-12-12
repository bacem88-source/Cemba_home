package com.bacem.launcher;

/** Open-Meteo client for wherever the box is (v1.2 code 234, his ask
 *  Dec 12, 2026: weather per city): the box locates itself from its
 *  internet connection via ipwho.is (free, no key), cached a day in
 *  prefs; Kitchener is only the fallback until a lookup succeeds.
 *  Before this, Kitchener coordinates were written hard into every
 *  URL, so a box in Tunisia showed Kitchener weather and sunrise. */
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
public class Weather {
    public int temp, hi, lo, code, isDay = 1, hum = -1, pres = -1;
    public double wind = Double.NaN;
    public String label = "";
    public static final double DEF_LAT = 43.4516, DEF_LON = -80.4925;
    static android.content.SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences("ui", Context.MODE_PRIVATE);
    }
    public static String city(Context ctx) {
        return prefs(ctx).getString("wx_city", "Kitchener");
    }
    public static double lat(Context ctx) {
        return Double.longBitsToDouble(prefs(ctx).getLong("wx_lat",
                Double.doubleToLongBits(DEF_LAT)));
    }
    public static double lon(Context ctx) {
        return Double.longBitsToDouble(prefs(ctx).getLong("wx_lon",
                Double.doubleToLongBits(DEF_LON)));
    }
    public static String tz(Context ctx) {
        return prefs(ctx).getString("wx_tz", "America/Toronto");
    }
    /** Find the box's city from its internet connection. Background
     *  thread only. Cached 24 h; on any failure the last known city
     *  (or Kitchener) stays. Returns the city name. */
    public static String locate(Context ctx) {
        try {
            android.content.SharedPreferences p = prefs(ctx);
            long ts = p.getLong("wx_loc_ts", 0);
            if (System.currentTimeMillis() - ts < 86400000L
                    && p.contains("wx_city")) return city(ctx);
            JSONObject j = new JSONObject(get("https://ipwho.is/"));
            if (!j.optBoolean("success", true)) return city(ctx);
            String c = j.optString("city", "");
            double la = j.optDouble("latitude", Double.NaN);
            double lo = j.optDouble("longitude", Double.NaN);
            String t = "";
            try { t = j.getJSONObject("timezone").optString("id", ""); } catch (Exception e) {}
            if (c.length() == 0 || Double.isNaN(la) || Double.isNaN(lo)) return city(ctx);
            android.content.SharedPreferences.Editor e = p.edit();
            e.putString("wx_city", c);
            e.putLong("wx_lat", Double.doubleToLongBits(la));
            e.putLong("wx_lon", Double.doubleToLongBits(lo));
            if (t.length() > 0) e.putString("wx_tz", t);
            e.putLong("wx_loc_ts", System.currentTimeMillis());
            e.apply();
            return c;
        } catch (Exception e) { return city(ctx); }
    }
    public static String labelFor(int c) {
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
        if (c >= 95) return "Thunderstorm";
        return "";
    }
    public static String get(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(6000);
        c.setReadTimeout(6000);
        BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream()));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) sb.append(line);
        r.close();
        return sb.toString();
    }
    public static Weather fetch(Context ctx) {
        try {
            locate(ctx);
            JSONObject j = new JSONObject(get(Logic.openMeteoUrl(lat(ctx), lon(ctx),
                    "temperature_2m_max,temperature_2m_min,weather_code")));
            JSONObject cur = j.getJSONObject("current");
            Weather w = new Weather();
            w.temp = (int) Math.round(cur.getDouble("temperature_2m"));
            w.code = cur.getInt("weather_code");
            try { w.isDay = cur.getInt("is_day"); } catch (Exception e) { w.isDay = 1; }
            w.label = labelFor(w.code);
            try { w.hum = cur.getInt("relative_humidity_2m"); } catch (Exception e) { }
            try { w.wind = cur.getDouble("wind_speed_10m"); } catch (Exception e) { }
            try { w.pres = (int) Math.round(cur.getDouble("surface_pressure")); } catch (Exception e) { }
            JSONObject d = j.getJSONObject("daily");
            w.hi = (int) Math.round(d.getJSONArray("temperature_2m_max").getDouble(0));
            w.lo = (int) Math.round(d.getJSONArray("temperature_2m_min").getDouble(0));
            return w;
        } catch (Exception e) { return null; }
    }
    public static int sceneFor(int code, int isDay) {
        if (code == 0 || code == 1) return isDay == 1 ? R.drawable.wx_clear : R.drawable.wx_night;
        if (code == 2 || code == 3) return R.drawable.wx_cloud;
        if (code == 45 || code == 48) return R.drawable.wx_fog;
        if (code >= 95) return R.drawable.wx_storm;
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return R.drawable.wx_snow;
        return R.drawable.wx_rain;
    }
    public static File pngFile(Context ctx) { return new File(ctx.getFilesDir(), "weather.png"); }
    public static void refreshArt(Context ctx, Weather w) {
        try {
            Bitmap bmp = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Bitmap scene = null;
            try { scene = android.graphics.BitmapFactory.decodeResource(ctx.getResources(), sceneFor(w.code, w.isDay)); }
            catch (Throwable t) { scene = null; }
            if (scene != null) {
                float sc2 = Math.max(320f / scene.getWidth(), 180f / scene.getHeight());
                int sw = Math.round(scene.getWidth() * sc2), sh = Math.round(scene.getHeight() * sc2);
                Bitmap scaled = Bitmap.createScaledBitmap(scene, sw, sh, true);
                c.drawBitmap(scaled, (320 - sw) / 2, (180 - sh) / 2, null);
                Paint sh3 = new Paint();
                sh3.setShader(new LinearGradient(0, 0, 0, 180, 0x40000000, 0xA6000000, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, 320, 180, sh3);
            } else {
                Paint bg = new Paint();
                bg.setShader(new LinearGradient(0, 0, 320, 180, Color.rgb(18, 32, 58), Color.rgb(8, 12, 22), Shader.TileMode.CLAMP));
                c.drawRect(0, 0, 320, 180, bg);
            }
            Paint p = new Paint();
            p.setAntiAlias(true);
            p.setShadowLayer(4, 0, 1, Color.BLACK);
            p.setColor(Color.rgb(160, 180, 205));
            p.setTextSize(16);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            c.drawText("WEATHER - KITCHENER", 18, 30, p);
            p.setColor(Color.WHITE);
            p.setTextSize(82);
            c.drawText(w.temp + "\u00B0", 16, 112, p);
            p.setTextSize(26);
            c.drawText(w.label, 20, 150, p);
            p.setColor(Color.rgb(190, 200, 215));
            p.setTextSize(20);
            String hl = "H " + w.hi + "\u00B0   L " + w.lo + "\u00B0";
            c.drawText(hl, 320 - p.measureText(hl) - 16, 150, p);
            FileOutputStream out = new FileOutputStream(pngFile(ctx));
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
            out.close();
        } catch (Exception e) { /* keep old art */ }
    }
}
