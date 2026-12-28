package com.bacem.launcher;

/** Live TV guide, Morph TV style (v3.66): categories in a left sidebar,
 *  channels as a grid of big cards, a red live dot on every card (like the
 *  Wi-Fi green dot). YouTube channels open in TizenTube Cobalt (direct
 *  /live link where verified, search fallback otherwise); the free HLS
 *  channels play in the built-in PlayerActivity from their direct stream
 *  (iptv-org public lists, verified live 2026-11-13). No programme data
 *  is invented: cards show the channel's own label, not a fake now/next.
 *  DPAD only: Left/Right switches column, Up/Down moves, OK selects/plays,
 *  Back exits. */
import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;

public class LiveTvActivity extends Activity {
    // kind 0 = YouTube, opens in Cobalt; kind 1 = free HLS, plays in
    // PlayerActivity; kind 2 = provider HLS; kind 3 = provider hint row.
    // kind 4 = series season, opens the Cemba episode list (v4.36).
    // kind 5 = series title, opens the season list (v4.38).
    // kind 6 = web site, opens the built-in WebViewActivity (v4.44).
    // kind 7 = radio, audio stream in PlayerActivity with the station
    // name kept on screen (v1.1).
    // ua = optional User-Agent override for the player (L'Equipe needs a
    // desktop Chrome UA); null means the default.
    static class Ch {
        String name, sub, url, init, ua, series, alt; int color, logo, kind;
        // v1.1: radio sub-category cards (kind 9) carry their
        // sub-category index here, so OK opens the right one even if
        // the list is filtered by a search.
        int subCat = -1;
        Ch subCat(int s) { subCat = s; return this; }
        // 262: series poster in the icon area -- shown whole
        // (FIT_CENTER) instead of cropped like a channel logo.
        boolean poster;
        Ch poster() { poster = true; return this; }
        Ch(String n, String s, String u, int c, int l, String i, int k) { this(n, s, u, c, l, i, k, null, null); }
        Ch(String n, String s, String u, int c, int l, String i, int k, String ua) {
            this(n, s, u, c, l, i, k, ua, null);
        }
        // v4.37: kind-4 series seasons carry their series key ("choufli" /
        // "khottab") so the episode list knows which show to load.
        Ch(String n, String s, String u, int c, int l, String i, int k, String ua, String series) {
            name = n; sub = s; url = u; color = c; logo = l; init = i; kind = k; this.ua = ua; this.series = series;
        }
        // v1.1: fallback stream -- if the main URL fails, the player
        // tries this one before giving up (his ask 2026-11-29).
        Ch alt(String a) { alt = alt == null ? a : alt + "\n" + a; return this; }
    }
    static final String DESK_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";
    // 293: remote feed override (channels.json), built-in fallback.
    static Ch[] L(String name, Ch[] fallback) { return Channels.list(name, fallback); }
    // Tunisian channels on YouTube (Watania 1/2 moved to direct HLS below).
    // v4.55: direct /live links (verified 2026-11-29). Hiwar had a broken
    // channel ID (missing the UC prefix, so /live was "unavailable");
    // Attessia / Hannibal / Telvza were search URLs, which the YouTube
    // app may not handle -- they fell through to the browser (Google).
    static final Ch[] YT = {
        new Ch("El Hiwar Ettounsi", "Tunisia - talk & news - live", "http://edge02.cdn.omxx.net/live/ar/tn/xx/elhiwar_ettounsi/index.m3u8", 0xFF6A1B9A, R.drawable.lg_hiwar, "HE", 1).alt("http://edge01.cdn.omxx.net/live/ar/tn/xx/elhiwar_ettounsi/index.m3u8").alt("http://edge02.cdn.omxx.net/live/ar/tn/xx/elhiwar_ettounsi/index.m3u8"),
        new Ch("Attessia TV", "Tunisia - general - live", "http://edge02.cdn.omxx.net/live/ar/tn/xx/attessia/index.m3u8", 0xFFAD1457, R.drawable.lg_attessia, "9", 1).alt("https://www.youtube.com/channel/UCQS3ejF2jBAhwmbGD9Q3oeA/live"),
        // 298: official-player route BESIDE the working entries (both
        // together, his Go 2026-12-27) -- ads play in our WebView,
        // nothing working removed. El Hiwar direct omxx stays primary
        // above; official site page is the extra door. Attessia official
        // live is its YouTube channel page.
        new Ch("El Hiwar Ettounsi - Official", "Tunisia - official player - ads", "https://www.elhiwarettounsi.com/", 0xFF6A1B9A, R.drawable.lg_hiwar, "HE", 6),
        new Ch("Star Tunis", "Tunisia - general - live", "https://watch.viloud.tv/wx2ZF0Y0", 0xFFAD1457, R.drawable.lg_star_tunis, "ST", 6),
        new Ch("Nessma", "Maghreb - live", "https://www.youtube.com/@NessmaTV/live", 0xFFC62828, R.drawable.lg_nessma, "N", 0),
        new Ch("Nessma Sport", "Sport - live", "https://www.youtube.com/@NessmaSport/live", 0xFFEF6C00, R.drawable.lc_nessmasport, "NS", 0),
        new Ch("Hannibal TV", "Tunisia - general - live", "http://edge02.cdn.omxx.net/live/ar/tn/xx/hannibal/index.m3u8", 0xFF1565C0, R.drawable.lg_hannibal, "H", 1).alt("https://www.youtube.com/channel/UCMowjs_MJ-oIWEeHUu3DrOQ/live"),
        new Ch("Zitouna TV", "News & faith - live", "https://www.youtube.com/@zitouna_tv_officiel/live", 0xFF1B7A3D, R.drawable.lg_zitouna, "Z", 0),
        new Ch("Telvza TV", "Tunisia - general - live", "http://edge02.cdn.omxx.net/live/ar/tn/xx/telvza/index.m3u8", 0xFF5E35B1, R.drawable.lg_telvza, "T", 1).alt("https://www.youtube.com/channel/UC-HGOVKuUj-erL2IA6FEYpg/live"),
        // 267 (his ask): Tunisna TV direct, verified Dec 20, 2026.
        new Ch("Tunisna TV", "Tunisia - general - live", "http://edge02.cdn.omxx.net/live/ar/tn/xx/tunisna/index.m3u8", 0xFF00897B, R.drawable.lg_tunisna_tv, "TN", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("Jawhara FM TV", "Tunisia - radio studio TV - live", "https://streaming.toutech.net/live/jfm/index.m3u8", 0xFF1565C0, R.drawable.lg_jawhara_fm, "JF", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("Carthage+", "Tunisia - general - YouTube live", "https://www.youtube.com/@carthagepluslive/live", 0xFFC62828, 0, "C+", 0),
    };
    // 268 (his ask): YouTube live keeps the YouTube channel
    // links; the Tunisia list keeps the direct links. Same
    // channels, two doors.
    static final Ch[] YT_TN = {
        new Ch("El Hiwar Ettounsi", "Talk & news - YouTube live", "https://www.youtube.com/channel/UCXzmMkXaHxMVlutDBD8goHA/live", 0xFF6A1B9A, R.drawable.lg_hiwar, "HE", 0),
        new Ch("Attessia TV", "General - YouTube live", "https://www.youtube.com/channel/UCQS3ejF2jBAhwmbGD9Q3oeA/live", 0xFFAD1457, R.drawable.lg_attessia, "9", 0),
        new Ch("Nessma", "Maghreb - YouTube live", "https://www.youtube.com/@NessmaTV/live", 0xFFC62828, R.drawable.lg_nessma, "N", 0),
        new Ch("Nessma Sport", "Sport - YouTube live", "https://www.youtube.com/@NessmaSport/live", 0xFFEF6C00, R.drawable.lc_nessmasport, "NS", 0),
        new Ch("Hannibal TV", "General - YouTube live", "https://www.youtube.com/channel/UCMowjs_MJ-oIWEeHUu3DrOQ/live", 0xFF1565C0, R.drawable.lg_hannibal, "H", 0),
        new Ch("Zitouna TV", "News & faith - YouTube live", "https://www.youtube.com/@zitouna_tv_officiel/live", 0xFF1B7A3D, R.drawable.lg_zitouna, "Z", 0),
        new Ch("Telvza TV", "General - YouTube live", "https://www.youtube.com/channel/UC-HGOVKuUj-erL2IA6FEYpg/live", 0xFF5E35B1, R.drawable.lg_telvza, "T", 0),
    };
    // v1.1 (2026-12-10, his ask): Arabic live channels on YouTube --
    // the Arabic sub-list under YouTube live. Handles verified to
    // resolve 2026-12-10 (@aljazeera, @AlArabiya). /live opens the
    // channel's live stream in Cobalt; if a channel is not live at
    // that moment Cobalt shows its live page instead.
    static final Ch[] YT_AR = {
        new Ch("Al Jazeera", "News - Arabic - live", "https://www.youtube.com/@aljazeera/live", 0xFF0F2A44, R.drawable.lg_aljazeera, "AJ", 0),
        new Ch("Al Arabiya", "News - Arabic - live", "https://www.youtube.com/@AlArabiya/live", 0xFFB71C1C, R.drawable.lg_alarabiya, "AA", 0),
    };
    // Direct HLS streams from the iptv-org public lists (official broadcaster
    // CDNs where possible). Baked in; refresh in a later build if a link dies.
    static final Ch[] FREE = {
        new Ch("Al Jazeera", "News - Arabic - free", "https://live-hls-apps-aja-fa.getaj.net/AJA/01.m3u8", 0xFF0F2A44, R.drawable.lg_aljazeera, "AJ", 1),
        new Ch("Al Jazeera English", "News - English - free", "https://live-hls-apps-aje-fa.getaj.net/AJE/index.m3u8", 0xFF0F2A44, R.drawable.lg_aljazeeraenglish, "AJ", 1),
        new Ch("France 24 Arabic", "News - Arabic - free", "https://live.france24.com/hls/live/2037222-b/F24_AR_HI_HLS/master_5000.m3u8", 0xFF003DA5, R.drawable.lg_france24arabic, "24", 1),
        new Ch("Al Arabiya English", "News - English - free", "https://live.alarabiya.net/alarabiapublish/english/playlist_dvr.m3u8", 0xFFB71C1C, R.drawable.lg_alarabiyaenglish, "AA", 1),
        new Ch("Sky News Arabia", "News - Arabic - free", "https://live-stream.skynewsarabia.com/c-horizontal-channel/horizontal-stream/index.m3u8", 0xFF6A1B9A, R.drawable.lg_skynewsarabia, "SN", 1),
        new Ch("Africanews English", "News - English - free", "https://cdn-euronews.akamaized.net/live/eds/africanews-en/25049/index.m3u8", 0xFF00695C, R.drawable.lg_africanewsenglish, "AN", 1),
        new Ch("ABC News", "News - English - free", "https://abc-news-dmd-streams-1.akamaized.net/out/v1/701126012d044971b3fa89406a440133/index.m3u8", 0xFF0D47A1, R.drawable.lg_abcnews, "AB", 1),
        new Ch("CNN International", "News - English - free", "https://d3bp6dwmpbdajl.cloudfront.net/v1/master/3722c60a815c199d9c0ef36c5b73da68a62b09d1/cc-ury0meh5m4nzm/index.m3u8", 0xFFB71C1C, R.drawable.lg_cnninternational, "CN", 1),
        new Ch("DW English", "News - English - free", "https://amg01644-amg01644c1-amgplt0343.playout.now3.amagi.tv/ts-eu-w1-n2/playlist/amg01644-amg01644c1-amgplt0343/playlist.m3u8", 0xFF1565C0, R.drawable.lg_dwenglish, "DW", 1),
        new Ch("NBC News NOW", "News - English - free", "https://d1si3n1st4nkgb.cloudfront.net/10502/88896001/hls/master.m3u8?ads.xumo_channelId=88896001", 0xFF6A1B9A, R.drawable.lg_nbcnewsnow, "NB", 1),
        new Ch("Bloomberg TV", "Business - English - free", "http://23.237.104.106:8080/USA_BLOOMBERG/index.m3u8", 0xFF00897B, R.drawable.lg_bloombergtv, "BB", 1),
        new Ch("CNews", "News - French - free", "https://raw.githubusercontent.com/Paradise-91/ParaTV/main/streams/canalplus/cnews-dm.m3u8", 0xFF37474F, R.drawable.lg_cnews, "CN", 1),
        new Ch("Euronews French", "News - French - free", "https://2f6c5bf4.wurl.com/master/f36d25e7e52f1ba8d7e56eb859c636563214f541/UmxheHhUVi1ldV9FdXJvbmV3c0ZyYW5jYWlzX0hMUw/playlist.m3u8", 0xFF5D4037, R.drawable.lg_euronewsfrench, "EF", 1),
    };
    // v3.66: free Arabic news (verified live 2026-11-13).
    static final Ch[] AR_NEWS = {
        new Ch("Al Arabiya", "News - Arabic - free", "https://live.alarabiya.net/alarabiapublish/alarabiya.smil/playlist.m3u8", 0xFFB71C1C, R.drawable.lg_alarabiya, "AA", 1),
        new Ch("Al Hadath", "News - Arabic - free", "https://shd-gcp-live.edgenextcdn.net/live/bitmovin-hadath/2ff87ec4c2f3ede35295a20637d9f8fd/index.m3u8", 0xFF8E24AA, R.drawable.lg_alhadath, "AH", 1),
        new Ch("DW Arabic", "News - Arabic - free", "https://dwamdstream103.akamaized.net/hls/live/2015526/dwstream103/master.m3u8", 0xFF1565C0, R.drawable.lg_dwarabic, "DW", 1),
        new Ch("TRT Arabi", "News - Arabic - free", "https://tv-trtarabi.medya.trt.com.tr/master.m3u8", 0xFFC62828, R.drawable.lg_trtarabi, "TA", 1),
        new Ch("Medi1TV", "News - Morocco - free", "https://cdn.live.easybroadcast.io/abr_corp/83_medi1tv-arabic_g90v4ec/playlist.m3u8", 0xFF2E7D32, R.drawable.lg_medi1tv, "M1", 1),
        new Ch("Asharq News", "News - Arabic - free", "https://live-news.asharq.com/asharq.m3u8", 0xFF37474F, R.drawable.lg_asharqnews, "AN", 1),
        new Ch("Al Jazeera 2", "News - Arabic - free", "https://live-hls-web-aja2-gcp.thehlive.com/AJA2/index.m3u8", 0xFF00897B, R.drawable.lg_aljazeera2, "J2", 1),
        new Ch("Al Jazeera Mubasher", "News - Arabic - free", "https://live-hls-apps-ajm-fa.getaj.net/AJM/index.m3u8", 0xFF0F2A44, R.drawable.lg_aljazeeramubasher, "JM", 1),
        new Ch("Al Mayadeen TV", "News - Arabic - free", "https://mdnlv.cdn.octivid.com/almdn/smil:mpegts.stream.smil/playlist.m3u8", 0xFFB71C1C, R.drawable.lg_almayadeen, "MY", 1),
        new Ch("Al Arabiya Business", "Business - Arabic - free", "https://live.alarabiya.net/alarabiapublish/aswaaq.smil/playlist.m3u8", 0xFF6A1B9A, R.drawable.lg_alarabiyabusiness, "AB", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("Al Ghad TV", "News - Arabic - free", "https://eazyvwqssi.erbvr.com/alghadtv/alghadtv.m3u8", 0xFF37474F, 0, "AG", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("Palestine Al Yawm", "News - Palestine - free", "https://live.paltodaytv.com/paltv/live/playlist_sfm4s.m3u8", 0xFF1B5E20, 0, "PY", 1),
    };
    // v3.66: free Arabic general (Watania 1/2 are direct HLS now, no YouTube).
    static final Ch[] AR_GEN = {
        new Ch("Watania 1", "Tunisia - general - free", "https://sw1.tanitweb.net/TunisiaTV/_definst_/watania1/chunklist.m3u8", 0xFF1B5E20, R.drawable.lg_watania1, "W1", 1).alt("https://sw1.tanitweb.net/TunisiaTV/_definst_/watania1/playlist.m3u8"),
        new Ch("Watania 2", "Tunisia - general - free", "https://sw1.tanitweb.net/TunisiaTV/_definst_/watania2/playlist.m3u8?DVR", 0xFF2E7D32, R.drawable.lg_watania2, "W2", 1).alt("https://sw1.tanitweb.net/TunisiaTV/_definst_/watania2/chunklist.m3u8"),
        new Ch("Elyssa TV", "Tunisia - general - free", "https://tv.elyssatv.com/live/master.m3u8", 0xFF6A1B9A, R.drawable.lg_elyssatv, "EL", 1),
        new Ch("StoryChannel TV", "Tunisia - stories - free", "https://136044159.r.cdnsun.net/storychannel.m3u8", 0xFF1565C0, R.drawable.lg_storychannel, "SC", 1),
        new Ch("Mosaique FM", "Tunisia - radio studio TV - free", "https://webcam.mosaiquefm.net/mosatv/_definst_/studio/playlist.m3u8?DVR", 0xFF00897B, R.drawable.lg_mosaiquefm, "MF", 1),
        // v1.1 (2026-11-30, his ask): more Tunisian radios WITH VIDEO --
        // the big radios all stream their studio live on YouTube. IFM
        // (@radioifmtunisia, 1.39M subs, channel UCvPW0VhnTcxYjWIxCvMlw2Q)
        // and Diwan FM Live (@diwanfmlive, 1M subs, channel
        // UCOvTt3b378hpuUXgb46UdMQ) join Mosaique FM's studio cam here.
        // Kind 0 opens the live stream in TizenTube Cobalt. Both show
        // the YouTube logo (lg_youtube.png) -- his call.
        new Ch("IFM", "Tunisia - radio studio TV - free", "https://www.youtube.com/channel/UCvPW0VhnTcxYjWIxCvMlw2Q/live", 0xFFD81B60, R.drawable.lg_youtube, "IF", 0),
        new Ch("Sharjah TV", "UAE - general - free", "https://live.kwikmotion.com/smc1live/smc1tv.smil/playlist.m3u8", 0xFF6A1B9A, R.drawable.lg_sharjahtv, "SH", 1),
        new Ch("Al Saudiya", "Saudi - general - free", "https://shd-gcp-live.edgenextcdn.net/live/bitmovin-saudi-tv/2ad66056b51fd8c1b624854623112e43/index.m3u8", 0xFF00695C, R.drawable.lg_alsaudiya, "SA", 1),
        new Ch("KTV 1", "Kuwait - general - free", "https://kwtktv1ta.cdn.mangomolo.com/ktv1/smil:ktv1.stream.smil/chunklist.m3u8", 0xFF5D4037, R.drawable.lg_ktv1, "K1", 1),
        new Ch("MBC Masr", "Egypt - shows - free", "https://shd-gcp-live.edgenextcdn.net/live/bitmovin-mbc-masr/956eac069c78a35d47245db6cdbb1575/index.m3u8", 0xFFAD1457, R.drawable.lg_mbcmasr, "MM", 1),
        new Ch("MBC 4", "Entertainment - Arabic - free", "https://shd-gcp-live.edgenextcdn.net/live/bitmovin-mbc-4/24f134f1cd63db9346439e96b86ca6ed/index.m3u8", 0xFFAD1457, R.drawable.lg_mbc4, "M4", 1),
        new Ch("MTV Lebanon", "General - Lebanon - free", "https://shd-gcp-live.edgenextcdn.net/live/bitmovin-mtv-lebanon/b8ebb2a5affb812f1541712adde10e26/index.m3u8", 0xFF1565C0, R.drawable.lg_mtvlebanon, "ML", 1),
        new Ch("Al Jadeed", "General - Lebanon - free", "http://185.9.2.18/chid_391/mono.m3u8", 0xFF2E7D32, R.drawable.lg_aljadeed, "JD", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("Jordan TV", "Jordan - general - free", "https://jrtv-live.ercdn.net/jordanhd/jordanhd.m3u8", 0xFFC62828, 0, "JO", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("Jordan Comedy", "Jordan - comedy - free", "https://playlist.fasttvcdn.com/pl/cc0blorawy1ibohhrupraa/Comedy/playlist.m3u8", 0xFFEF6C00, 0, "JC", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("Jordan Kitchen", "Jordan - cooking - free", "https://playlist.fasttvcdn.com/pl/cc0blorawy1ibohhrupraa/cooking/playlist.m3u8", 0xFF00897B, 0, "JK", 1),
    };
    // v3.66: free sport (verified live 2026-11-13). beIN Sports 1 added
    // 2026-11-17 at his explicit request -- he showed it playing in Morph TV
    // (Sports list #5) and asked for it in Cemba Home. It is a free restream,
    // not a licensed beIN feed; the stream below was verified live 2026-11-17.
    // No ESPN/Sky/DAZN -- those are paid channels; only free-to-air sport
    // is bundled here otherwise.
    static final Ch[] SPORT = {
        // v4.37: beIN Sports 1 first in Sport (his ask).
        // code 259: beIN 2-9 mains on the _hd variant (1080p30);
        // _fhd variants are 720p/50fps or dead, fr_hd alts were dead
        // (checked 2026-12-19). _fhd stays as fallback where alive.
        new Ch("beIN Sports 1", "Sport - beIN", "https://cp11.adabmedia.com/hls2/bein1.m3u8", 0xFF6A1B9A, R.drawable.lg_beinsports1, "b1", 1, DESK_UA).alt("http://edge01.cdn.omxx.net/live/ar/qa/bein/bein_sport_1_hd/index.m3u8").alt("http://edge01.cdn.omxx.net/live/ar/qa/bein/bein_sport_1_fr_hd/index.m3u8"),
        // 298: Xtra English alts + Espanol, verified live 2026-12-27.
        new Ch("beIN Sports Xtra", "Sport - beIN - free FAST", "https://bein-xtra-bein.amagi.tv/playlist.m3u8", 0xFF4A148C, R.drawable.lg_beinsports1, "bX", 1, DESK_UA).alt("https://bein-xtra-xumo.amagi.tv/playlist.m3u8").alt("https://bein-beinxtrasports-firetv.amagi.tv/playlist.m3u8"),
        new Ch("beIN Sports Xtra en Espa\u00f1ol", "Sport - beIN - free FAST", "https://bein-esp-xumo.amagi.tv/playlist.m3u8", 0xFF4A148C, R.drawable.lg_beinsports1, "bX", 1, DESK_UA).alt("https://bein-esp-klowdtv.amagi.tv/playlist.m3u8").alt("https://dc1644a9jazgj.cloudfront.net/beIN_Sports_Xtra_Espanol.m3u8"),
        new Ch("beIN Sports News", "Sport news - Arabic - live", "https://www.youtube.com/@beINSPORTS/live", 0xFF7B1FA2, R.drawable.lg_beinsports1, "bN", 0),
        new Ch("beIN Sports 2", "Sport - beIN", "http://edge02.cdn.omxx.net/live/ar/qa/bein/bein_sport_2_hd/index.m3u8", 0xFF6A1B9A, R.drawable.lg_beinsports1, "b2", 1, DESK_UA).alt("http://edge01.cdn.omxx.net/live/ar/qa/bein/bein_sport_2_hd/index.m3u8").alt("http://edge02.cdn.omxx.net/live/ar/qa/bein/bein_sport_2_fhd/index.m3u8").alt("http://edge01.cdn.omxx.net/live/ar/qa/bein/bein_sport_2_fhd/index.m3u8"),
        new Ch("beIN Sports 3", "Sport - beIN", "http://edge02.cdn.omxx.net/live/ar/qa/bein/bein_sport_3_hd/index.m3u8", 0xFF6A1B9A, R.drawable.lg_beinsports1, "b3", 1, DESK_UA).alt("http://edge01.cdn.omxx.net/live/ar/qa/bein/bein_sport_3_hd/index.m3u8").alt("http://edge02.cdn.omxx.net/live/ar/qa/bein/bein_sport_3_fhd/index.m3u8").alt("http://edge01.cdn.omxx.net/live/ar/qa/bein/bein_sport_3_fhd/index.m3u8"),
        new Ch("beIN Sports 4", "Sport - beIN", "http://edge02.cdn.omxx.net/live/ar/qa/bein/bein_sport_4_hd/index.m3u8", 0xFF6A1B9A, R.drawable.lg_beinsports1, "b4", 1, DESK_UA).alt("http://edge01.cdn.omxx.net/live/ar/qa/bein/bein_sport_4_hd/index.m3u8").alt("http://edge02.cdn.omxx.net/live/ar/qa/bein/bein_sport_4_fhd/index.m3u8").alt("http://edge01.cdn.omxx.net/live/ar/qa/bein/bein_sport_4_fhd/index.m3u8"),
        // code 258: beIN 5 main swapped to the _hd variant (1080p30, same
        // as beIN 2). The old _fhd main is really 720p50 and loaded forever
        // on his brother's Xiaomi box (2026-12-19); the old fr_hd alt was
        // dead (404). _fhd stays as the fallback.
        new Ch("beIN Sports 5", "Sport - beIN", "http://edge02.cdn.omxx.net/live/ar/qa/bein/bein_sport_5_hd/index.m3u8", 0xFF6A1B9A, R.drawable.lg_beinsports1, "b5", 1, DESK_UA).alt("http://edge01.cdn.omxx.net/live/ar/qa/bein/bein_sport_5_hd/index.m3u8").alt("http://edge02.cdn.omxx.net/live/ar/qa/bein/bein_sport_5_fhd/index.m3u8").alt("http://edge01.cdn.omxx.net/live/ar/qa/bein/bein_sport_5_fhd/index.m3u8"),
        new Ch("beIN Sports 6", "Sport - beIN", "http://edge02.cdn.omxx.net/live/ar/qa/bein/bein_sport_6_hd/index.m3u8", 0xFF6A1B9A, R.drawable.lg_beinsports1, "b6", 1, DESK_UA).alt("http://edge01.cdn.omxx.net/live/ar/qa/bein/bein_sport_6_hd/index.m3u8").alt("http://edge02.cdn.omxx.net/live/ar/qa/bein/bein_sport_6_fhd/index.m3u8").alt("http://edge01.cdn.omxx.net/live/ar/qa/bein/bein_sport_6_fhd/index.m3u8"),
        new Ch("beIN Sports 7", "Sport - beIN", "http://edge02.cdn.omxx.net/live/ar/qa/bein/bein_sport_7_hd/index.m3u8", 0xFF6A1B9A, R.drawable.lg_beinsports1, "b7", 1, DESK_UA).alt("http://edge01.cdn.omxx.net/live/ar/qa/bein/bein_sport_7_hd/index.m3u8").alt("http://edge02.cdn.omxx.net/live/ar/qa/bein/bein_sport_7_fhd/index.m3u8").alt("http://edge01.cdn.omxx.net/live/ar/qa/bein/bein_sport_7_fhd/index.m3u8"),
        new Ch("beIN Sports 8", "Sport - beIN", "http://edge02.cdn.omxx.net/live/ar/qa/bein/bein_sport_8_hd/index.m3u8", 0xFF6A1B9A, R.drawable.lg_beinsports1, "b8", 1, DESK_UA).alt("http://edge01.cdn.omxx.net/live/ar/qa/bein/bein_sport_8_hd/index.m3u8").alt("http://edge02.cdn.omxx.net/live/ar/qa/bein/bein_sport_8_fhd/index.m3u8").alt("http://edge01.cdn.omxx.net/live/ar/qa/bein/bein_sport_8_fhd/index.m3u8"),
        new Ch("beIN Sports 9", "Sport - beIN", "http://edge02.cdn.omxx.net/live/ar/qa/bein/bein_sport_9_hd/index.m3u8", 0xFF6A1B9A, R.drawable.lg_beinsports1, "b9", 1, DESK_UA).alt("http://edge01.cdn.omxx.net/live/ar/qa/bein/bein_sport_9_hd/index.m3u8").alt("http://edge02.cdn.omxx.net/live/ar/qa/bein/bein_sport_9_fhd/index.m3u8").alt("http://edge01.cdn.omxx.net/live/ar/qa/bein/bein_sport_9_fhd/index.m3u8"),
        new Ch("Arryadia", "Sport - Morocco", "http://149.100.11.252:8000/play/a065/index.m3u8", 0xFF1B7A3D, R.drawable.lg_arryadia, "AR", 1),
        new Ch("KTV Sport", "Kuwait - sport - free", "https://kwtspta.cdn.mangomolo.com/sp/smil:sp.stream.smil/chunklist.m3u8", 0xFF1B5E20, R.drawable.lg_ktvsport, "KS", 1),
        new Ch("KTV Sport Plus", "Kuwait - sport - free", "https://kwtsplta.cdn.mangomolo.com/spl/smil:spl.stream.smil/chunklist.m3u8", 0xFF2E7D32, R.drawable.lg_ktvsportplus, "KP", 1),
        new Ch("Jordan Sport", "Jordan - sport - free", "https://jrtv-live.ercdn.net/jordansporthd/jordansporthd.m3u8", 0xFF1565C0, R.drawable.lg_jordansport, "JS", 1),
        new Ch("Al Iraqia Sport", "Iraq - sport - free", "https://imn-live.esite-lab.com/hls/iraqia-sports-1.m3u8", 0xFF6A1B9A, R.drawable.lg_aliraqiasport, "IS", 1),
        new Ch("Bahrain Sports 1", "Bahrain - sport - free", "https://5c7b683162943.streamlock.net/live/ngrp:sportsone_all/playlist.m3u8", 0xFFEF6C00, R.drawable.lg_bahrainsports1, "B1", 1),
        new Ch("Bahrain Sports 2", "Bahrain - sport - free", "https://5c7b683162943.streamlock.net/live/ngrp:bahrainsportstwo_all/playlist.m3u8", 0xFF00897B, R.drawable.lg_bahrainsports2, "B2", 1),
        new Ch("Red Bull TV", "Action sport - free", "https://3ea22335.wurl.com/master/f36d25e7e52f1ba8d7e56eb859c636563214f541/UmFrdXRlblRWLWdiX1JlZEJ1bGxUVl9ITFM/playlist.m3u8", 0xFFC62828, R.drawable.lg_redbulltv, "RB", 1),
        new Ch("FIFA+", "Football - 24/7 - free", "https://d2w9q46ikgrcwx.cloudfront.net/v1/master/3722c60a815c199d9c0ef36c5b73da68a62b09d1/cc-of5cbk3sav3w5/v1/sysdata_s_p_a_fifa_7/samsungheadend_us/latest/main/hls/playlist.m3u8", 0xFF0D47A1, R.drawable.lg_fifaplus, "F+", 1),
        new Ch("Sportitalia", "Italy - football - free", "https://edge-001.streamup.eu/sportitalia/sihd_abr/playlist.m3u8", 0xFF1B5E20, R.drawable.lg_sportitalia, "SI", 1),
        new Ch("L'Equipe", "France - sport - free", "https://dq37unyetkpcz.cloudfront.net/v1/master/3722c60a815c199d9c0ef36c5b73da68a62b09d1/cc-m04j89j7k5gtp/LEquipe_FR.m3u8", 0xFFB71C1C, R.drawable.lg_lequipe, "LE", 1, DESK_UA),
    };
    // v4.32: free world channels (verified live 2026-11-17) -- French/English
    // general, not news, so they live here instead of the News row.
    static final Ch[] WORLD = {
        new Ch("RMC Decouverte", "Documentary - French - free", "https://d16zzycxcd0m0r.cloudfront.net/v1/master/3722c60a815c199d9c0ef36c5b73da68a62b09d1/cc-hixvx5kymecr9/RMC_Decouverte_FR.m3u8", 0xFF1B5E20, R.drawable.lg_rmcdecouverte, "RD", 1),
        new Ch("RMC Story", "Entertainment - French - free", "https://d15aro46bnpfm8.cloudfront.net/v1/master/3722c60a815c199d9c0ef36c5b73da68a62b09d1/cc-fqkqiax1078up/RMC_Story_FR.m3u8", 0xFFEF6C00, R.drawable.lg_rmcstory, "RS", 1),
        new Ch("TV5Monde", "General - French - free", "https://n-5-2.eu.cdn-redge.media/livehls/oeu/mt/live/tv5_monde_fbs/live.livx/playlist.m3u8", 0xFF0D47A1, R.drawable.lg_tv5monde, "T5", 1),
        new Ch("PBS Kids", "Kids - English - free", "https://livestream.pbskids.org/out/v1/14507d931bbe48a69287e4850e53443c/est.m3u8", 0xFF8E24AA, R.drawable.lg_pbskids, "PK", 1),
    };
    // v4.37: free documentary channels (verified live 2026-11-17).
    // Asharq Documentary/Discovery + Al Arabiya Programs moved here out of
    // the Arabic arrays so they show once (in All and here). Histoire TV
    // and Science & Vie TV use the final n-5-1 host -- the r.eu host 302s.
    static final Ch[] DOC = {
        new Ch("Asharq Documentary", "Documentary - Arabic - free", "https://svs.itworkscdn.net/asharqdocumentarylive/asharqdocumentary.smil/playlist_dvr.m3u8", 0xFF5D4037, R.drawable.lg_asharqdocumentary, "AD", 1),
        new Ch("Asharq Discovery", "Documentary - Arabic - free", "https://svs.itworkscdn.net/asharqdiscoverylive/asharqd.smil/playlist_dvr.m3u8", 0xFF6A1B9A, R.drawable.lg_asharqdiscovery, "AS", 1),
        new Ch("Al Arabiya Programs", "Documentary - Arabic - free", "https://live.alarabiya.net/alarabiapublish/aaprograms.smil/playlist.m3u8", 0xFF37474F, R.drawable.lg_alarabiyaprograms, "AP", 1),
        new Ch("NatureTime France", "Nature - French - free", "https://bamusa-naturetime-emea-fra-rakuten.amagi.tv/playlist.m3u8", 0xFF2E7D32, R.drawable.lg_naturetimefrance, "NT", 1),
        new Ch("Histoire TV", "History - French - free", "https://n-5-1.eu.cdn-redge.media/livehls/oeu/mt/live/histoire/live.livx/playlist.m3u8", 0xFF6D4C41, R.drawable.lg_histoiretv, "HI", 1),
        new Ch("Science & Vie TV", "Science - French - free", "https://n-5-1.eu.cdn-redge.media/livehls/oeu/mt/live/science_et_vie/live.livx/playlist.m3u8", 0xFF1565C0, R.drawable.lg_sciencevie, "SV", 1),
    };
    // v4.37: free movie channels (verified live 2026-11-17, iptv-org lists).
    static final Ch[] MOVIES = {
        new Ch("Aflam", "Movies - Arabic - free", "https://shd-amg-fast.edgenextcdn.net/tx001/playlist.m3u8", 0xFFC62828, R.drawable.lg_aflam, "AF", 1),
        new Ch("iFilm Arabic", "Movies - Arabic - free", "https://live.presstv.co.uk/hls/ifilmar.m3u8", 0xFFAD1457, R.drawable.lg_ifilmarabic, "IF", 1),
        new Ch("Mix Hollywood", "Movies - Hollywood - free", "https://ml-pull-hwc.myco.io/MixTV/hls/index.m3u8", 0xFF6A1B9A, R.drawable.lg_mixhollywood, "MH", 1),
        new Ch("Movies Action", "Action movies - free", "https://shd-amg-fast.edgenextcdn.net/tx011/playlist.m3u8", 0xFFEF6C00, R.drawable.lg_movies_action, "MA", 1),
        new Ch("Movies Thriller", "Thriller movies - free", "https://shd-amg-fast.edgenextcdn.net/tx012/playlist.m3u8", 0xFF37474F, R.drawable.lg_movies_thriller, "MT", 1),
        new Ch("MBC Bollywood", "Bollywood movies - free", "https://shd-gcp-live.edgenextcdn.net/live/bitmovin-mbc-bollywood/546eb40d7dcf9a209255dd2496903764/index.m3u8", 0xFF8E24AA, R.drawable.lg_mbcbollywood, "MB", 1),
        new Ch("Rotana Cinema", "Movies - Arabic - free", "https://r.eu.cdn-redge.media/livehls/oeu/mt/live/rotana_cinema/live.livx/playlist.m3u8", 0xFFC62828, R.drawable.lg_rotanacinema, "RC", 1),
        new Ch("iFilm 2", "Movies - Arabic - free", "https://live.presstv.co.uk/hls/ifilm2.m3u8", 0xFFAD1457, R.drawable.lg_ifilm2, "I2", 1),
        new Ch("iFilm English", "Movies - English - free", "https://live.presstv.co.uk/hls/ifilmen.m3u8", 0xFF1565C0, R.drawable.lg_ifilmenglish, "IE", 1),
        new Ch("MBC+ Drama", "Drama & movies - Arabic - free", "https://shd-gcp-live.edgenextcdn.net/live/bitmovin-mbc-plus-drama/e37251ec2aac8f6c98f75cd0fa37cd28/index.m3u8", 0xFFAD1457, R.drawable.lg_mbcplusdrama, "MD", 1),
        new Ch("Action", "Action movies - French - free", "https://r.eu.cdn-redge.media/livehls/oeu/mt/live/action/live.livx/playlist.m3u8", 0xFFEF6C00, R.drawable.lg_action, "AC", 1),
        new Ch("Cine Western", "Western movies - French - free", "https://amg00711-zylo-amg00711c8-rakuten-uk-2686.playouts.now.amagi.tv/playlist/amg00711-zylofast-cinewestern-rakutenuk/playlist.m3u8", 0xFF6D4C41, R.drawable.lg_cinewestern, "CW", 1),
        new Ch("24 Hour Free Movies", "Movies 24/7 - English - free", "https://d1j2u714xk898n.cloudfront.net/scheduler/scheduleMaster/145.m3u8", 0xFF37474F, R.drawable.lg_24_hour_free_movies, "24", 1),
        new Ch("30A Classic Movies", "Classic movies - English - free", "https://30a-tv.com/feeds/pzaz/30atvmovies.m3u8", 0xFF5D4037, R.drawable.lg_30aclassicmovies, "30", 1),
        new Ch("AMC Thrillers", "Thriller movies - English - free", "https://amc-rushbyamc-1-us.vizio.wurl.tv/playlist.m3u8", 0xFFB71C1C, R.drawable.lg_amcthrillers, "AT", 1),
        new Ch("ARTFLIX Classics", "Classic movies - English - free", "https://amogonetworx-artflix-1-nl.samsung.wurl.tv/playlist.m3u8", 0xFF4E342E, 0, "AX", 1),
        new Ch("Grjngo Westerns", "Western movies - English - free", "https://amogonetworx-grjngo-3-dk.samsung.wurl.tv/playlist.m3u8", 0xFF6D4C41, R.drawable.lg_grjngowesterns, "GW", 1),
        new Ch("70s Cinema", "70s movies - English - free", "https://jmp2.uk/plu-5f4d878d3d19b30007d2e782.m3u8", 0xFF00897B, R.drawable.lg_70scinema, "70", 1),
        new Ch("80s Rewind", "80s movies - English - free", "https://jmp2.uk/plu-5ca525b650be2571e3943c63.m3u8", 0xFF7B1FA2, R.drawable.lg_80srewind, "80", 1),
        new Ch("90s Throwback", "90s movies - English - free", "https://jmp2.uk/plu-5f4d86f519358a00072b978e.m3u8", 0xFF5E35B1, R.drawable.lg_90sthrowback, "90", 1),
        new Ch("Classic Movies", "Classic movies - English - free", "https://jmp2.uk/plu-561c5b0dada51f8004c4d855.m3u8", 0xFF455A64, R.drawable.lg_classicmovies, "CM", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("Rotana Classic", "Movies - Arabic classics - free", "https://r.eu.cdn-redge.media/livehls/oeu/mt/live/rotana_classic/live.livx/playlist.m3u8", 0xFF5D4037, 0, "RC", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("Zee Aflam", "Movies - Arabic - free", "https://amg01117-amg01117c7-amgplt0643.playout.now3.amagi.tv/ts-eu-w1-n2/playlist/amg01117-amg01117c7-amgplt0643/playlist.m3u8", 0xFFAD1457, 0, "ZA", 1),
    };
    // v4.58: free music channels (his ask: music under Movies, Arabic /
    // French / English). All kind 1 direct HLS, verified live 2026-11-29.
    // The 4 Pluto movie channels above go through jmp2.uk which redirects
    // to a signed Pluto URL on each load -- store the jmp2.uk URL, not the
    // redirected one; they were flaky on first fetch, least reliable set.
    static final Ch[] MUSIC = {
        new Ch("Rotana Music", "Music - Arabic - free", "https://r.eu.cdn-redge.media/livehls/oeu/mt/live/rotana_music/live.livx/playlist.m3u8", 0xFFC62828, R.drawable.lg_rotanamusic, "RM", 1),
        new Ch("Melody", "Music - Arabic - free", "https://r.eu.cdn-redge.media/livehls/oeu/mt/live/melody/live.livx/playlist.m3u8", 0xFFAD1457, R.drawable.lg_melody, "ME", 1),
        new Ch("Mazzika", "Music - Arabic - free", "http://149.100.11.235:8080/Mazzika/index.m3u8", 0xFF6A1B9A, R.drawable.lg_mazzika, "MZ", 1),
        new Ch("Arabica TV", "Music - Arabic - free", "http://istream.binarywaves.com:8081/hls/arabica/playlist.m3u8", 0xFF1565C0, R.drawable.lg_arabicatv, "AB", 1),
        new Ch("M6 Music", "Music - French - free", "https://r.eu.cdn-redge.media/livehls/oeu/mt/live/m6_music_hits/live.livx/playlist.m3u8", 0xFFEF6C00, R.drawable.lg_m6music, "M6", 1),
        new Ch("Trace Urban", "Music - French - free", "https://lightning-traceurban-samsungau.amagi.tv/playlist.m3u8", 0xFF00897B, R.drawable.lg_traceurban, "TU", 1),
        new Ch("Trace Urban HD", "Music - French - free", "https://channels.trace.plus/Traceprod/URBAN_FR_hd/index.m3u8", 0xFF00695C, R.drawable.lg_traceurbanhd, "TH", 1),
        new Ch("DBM TV", "Music - French - free", "https://dbmtv.vedge.infomaniak.com/livecast/dbmtv/playlist.m3u8", 0xFF37474F, R.drawable.lg_dbmtv, "DB", 1),
        new Ch("Mezzo", "Classical music - French - free", "http://s7.merlive.am/Mezzo/index.m3u8", 0xFF5D4037, R.drawable.lg_mezzo, "MZ", 1),
        new Ch("Clubbing TV", "Dance music - English - free", "https://a-cdn.klowdtv.com/live3/clubbingtv_720p/playlist.m3u8", 0xFF7B1FA2, R.drawable.lg_clubbingtv, "CT", 1),
        new Ch("Vevo Hip Hop", "Hip hop - English - free", "https://d3vgs3ro3x6v8a.cloudfront.net/Vevo_Hip_Hop.m3u8", 0xFFB71C1C, R.drawable.lg_vevohiphop, "VH", 1),
        new Ch("Dance Television", "Dance music - English - free", "https://m1b2.worldcast.tv/dancetelevisionone/2/dancetelevisionone.m3u8", 0xFF5E35B1, R.drawable.lg_dancetelevision, "DT", 1),
        new Ch("Deluxe Dance", "Dance music - English - free", "https://sdn-global-live-streaming-packager-cache.3qsdn.com/64733/64733_264_live.m3u8", 0xFF455A64, R.drawable.lg_deluxedance, "DD", 1),
        new Ch("Stingray 90s", "90s music - English - free", "https://lotus.stingray.com/manifest/ose-142ads-montreal/samsungtvplus/master.m3u8", 0xFF00897B, R.drawable.lg_stingray90s, "S9", 1),
        new Ch("Stingray 80s", "80s music - English - free", "https://lotus.stingray.com/manifest/ose-128ads-montreal/samsungtvplus/master.m3u8", 0xFF7B1FA2, R.drawable.lg_stingray80s, "S8", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("Jordan Songs", "Music - Jordan - free", "https://playlist.fasttvcdn.com/pl/cc0blorawy1ibohhrupraa/Song/playlist.m3u8", 0xFFAD1457, 0, "JS", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("One TV Lebanon", "Music - Lebanon - free", "https://hms.pfs.gdn/v1/broadcast/one/playlist.m3u8", 0xFF1565C0, 0, "ONE", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("Rotana Clip", "Music - Arabic - free", "https://r.eu.cdn-redge.media/livehls/oeu/mt/live/rotana_clip/live.livx/playlist.m3u8", 0xFFC62828, 0, "RC", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("Falastini TV", "Music - Palestine - free", "https://rp.tactivemedia.com/palestiniantv_source/live/playlist.m3u8", 0xFF2E7D32, 0, "FA", 1),
    };
    // v1.1: Radio -- free live radio stations, kind 7 = audio stream
    // opened in PlayerActivity with the station name kept on screen
    // (audio has no video, so a black screen alone would say nothing).
    // Tunisian is the must-have (his ask): IFM, Diwan FM, Mosaique FM
    // and more. Streams verified 2026-11-29 by GET (audio/mpeg, 200):
    // Diwan, Mosaique (+Tarab/Gold), Jawhara, Express FM, Radio Tunisie
    // Nationale, RTCI, Zitouna, KnOOz, Radio Misk. IFM's official URL
    // did NOT answer from this datacenter (proxy CONNECT ok, no data)
    // -- it may be geo/IP-filtered; on-box test is the verdict.
    // French Radio France streams also did not answer here (likely
    // datacenter IP block); they are the official URLs and should work
    // from a home connection. CBC / ICI HLS verified 200 (m3u8).
    // v1.1: stations that failed verification are at the END of each
    // list (his ask 2026-11-29), working ones first. IFM's server is
    // down (no data, and ifm.tn itself does not load); Radio France /
    // RFI / VOA / SomaFM did not answer from this datacenter (likely IP
    // block) -- they may work from a home connection, so they stay in
    // the list at the end. Each station with a known second stream
    // carries it as a fallback (Ch.alt); the player tries it when the
    // main link fails before giving up.

    // 260 (his ask Dec 20, 2026): country Live TV lists like Tunisia.
    // Streams verified playing Dec 20, 2026 (iptv-org country lists).
    static final Ch[] TV_DZ = {
        new Ch("Ennahar TV", "Algeria - general - free", "http://edge01.cdn.omxx.net/live/ar/dz/xx/ennahar_tv_algerie/index.m3u8", 0xFF2E7D32, R.drawable.lg_ennahar_tv, "EN", 1),
        new Ch("Echorouk TV", "Algeria - general - free", "http://edge01.cdn.omxx.net/live/ar/dz/xx/echoruk/index.m3u8", 0xFFC62828, R.drawable.lg_echorouk_tv, "EC", 1),
        new Ch("Echorouk News", "Algeria - news - free", "http://edge01.cdn.omxx.net/live/ar/dz/xx/echoruk_news/index.m3u8", 0xFFAD1457, R.drawable.lg_echorouk_news, "EN", 1),
        new Ch("El Bilad TV", "Algeria - general - free", "http://edge01.cdn.omxx.net/live/ar/dz/xx/el_bilad/index.m3u8", 0xFF1565C0, R.drawable.lg_el_bilad_tv, "EB", 1),
        new Ch("El Hayat TV", "Algeria - general - free", "http://edge01.cdn.omxx.net/live/ar/dz/xx/el_hayat_algerie/index.m3u8", 0xFFEF6C00, R.drawable.lg_el_hayat_tv, "EH", 1),
        new Ch("AL24 News", "Algeria - news - free", "https://cdn.live.easybroadcast.io/abr_corp/66_al24_u4yga6h/corp/66_al24_u4yga6h_240p/chunks.m3u8", 0xFF00695C, R.drawable.lg_al24_news, "A24", 1),
        new Ch("TV3 Algeria", "Algeria - general - free", "http://edge01.cdn.omxx.net/live/ar/dz/xx/a3/index.m3u8", 0xFF1B7A3D, 0, "TV3", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("TV2 Algeria", "Algeria - general - free", "http://185.9.2.18/chid_347/index.m3u8", 0xFF2E7D32, 0, "TV2", 1),
    };
    static final Ch[] TV_MA = {
        new Ch("2M Monde", "Morocco - general - free", "https://d2qh3gh0k5vp3v.cloudfront.net/v1/master/3722c60a815c199d9c0ef36c5b73da68a62b09d1/cc-n6pess5lwbghr/2M_ES.m3u8", 0xFFC62828, R.drawable.lg_2m_monde, "2M", 1),
        new Ch("Chada TV", "Morocco - general - free", "https://edge13.vedge.infomaniak.com/livecast/ik:chadatv/manifest.m3u8", 0xFF6A1B9A, R.drawable.lg_chada_tv, "CH", 1),
        new Ch("MBC 5", "Morocco - shows - free", "https://shd-gcp-live.edgenextcdn.net/live/bitmovin-mbc-5/ee6b000cee0629411b666ab26cb13e9b/index.m3u8", 0xFFAD1457, R.drawable.lg_mbc_5, "M5", 1),
        new Ch("Medi1TV Maghreb", "Morocco - news - free", "https://cdn.live.easybroadcast.io/abr_corp/83_medi1tv-maghreb_jnbspmg/playlist.m3u8", 0xFF2E7D32, R.drawable.lg_medi1tv_maghreb, "M1", 1),
        new Ch("Arryadia", "Morocco - sport - free", "http://149.100.11.252:8000/play/a065/index.m3u8", 0xFF1B7A3D, R.drawable.lg_arryadia, "AR", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("2M Maroc", "Morocco - general - free", "http://185.9.2.18/chid_218/index.m3u8", 0xFFC62828, R.drawable.lg_2m_monde, "2M", 1),
    };
    static final Ch[] TV_EG = {
        new Ch("CBC Egypt", "Egypt - general - free", "http://edge01.cdn.omxx.net/live/ar/eg/cbc/cbc/index.m3u8", 0xFFC62828, 0, "CBC", 1),
        new Ch("CBC Drama", "Egypt - series - free", "http://edge01.cdn.omxx.net/live/ar/eg/cbc/cbc_drama/index.m3u8", 0xFF6A1B9A, R.drawable.lg_cbc_drama, "CD", 1),
        new Ch("DMC", "Egypt - general - free", "http://edge01.cdn.omxx.net/live/ar/eg/dmc/dmc/index.m3u8", 0xFF1565C0, R.drawable.lg_dmc, "DMC", 1),
        new Ch("DMC Drama", "Egypt - series - free", "http://edge01.cdn.omxx.net/live/ar/eg/dmc/dmc_drama/index.m3u8", 0xFF00897B, R.drawable.lg_dmc_drama, "DD", 1),
        new Ch("Extra News", "Egypt - news - free", "http://edge01.cdn.omxx.net/live/ar/eg/xx/extra_news/index.m3u8", 0xFF37474F, R.drawable.lg_extra_news, "EX", 1),
        new Ch("Al Qahera News", "Egypt - news - free", "http://edge01.cdn.omxx.net/live/ar/eg/xx/alqahera_news/index.m3u8", 0xFFEF6C00, R.drawable.lg_al_qahera_news, "AQ", 1),
        new Ch("MBC Masr 2", "Egypt - shows - free", "https://shd-gcp-live.edgenextcdn.net/live/bitmovin-mbc-masr-2/754931856515075b0aabf0e583495c68/index.m3u8", 0xFFAD1457, R.drawable.lg_mbc_masr_2, "M2", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("Watan TV", "Egypt - general - free", "https://rp.tactivemedia.com/watantv_source/live/playlist.m3u8", 0xFF2E7D32, 0, "WT", 1),
    };
    static final Ch[] TV_SY = {
        new Ch("Syria TV", "Syria - general - free", "https://live.kwikmotion.com/syriatvlive/syriatv.smil/playlist_dvr.m3u8", 0xFF2E7D32, R.drawable.lg_syria_tv, "SY", 1),
        new Ch("Alikhbaria Syria", "Syria - news - free", "http://185.9.2.18/chid_423/index.m3u8", 0xFFC62828, 0, "AS", 1),
        new Ch("Al-Souriya TV", "Syria - general - free", "https://shd-gcp-live.edgenextcdn.net/live/bitmovin-al-souriya-tv/e3150760fa5fd62776225433b8c3d406/index.m3u8", 0xFF1565C0, R.drawable.lg_al_souriya_tv, "SO", 1),
        new Ch("Halab Today TV", "Syria - general - free", "https://halabtoday-live.lg.mncdn.com/halabtoday/livestream/playlist.m3u8", 0xFFEF6C00, 0, "HT", 1),
        new Ch("Syrian News Channel", "Syria - news - free", "http://edge01.cdn.omxx.net/live/ar/sy/xx/syria_news/index.m3u8", 0xFF37474F, R.drawable.lg_syrian_news_channel, "SN", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("Prime Syria", "Syria - general - free", "https://cdn.bestream.io/prime/prime.m3u8", 0xFF6A1B9A, 0, "PS", 1),
    };
    static final Ch[] TV_LB = {
        new Ch("MTV Lebanon", "Lebanon - general - free", "https://r.eu.cdn-redge.media/livehls/oeu/mt/live/mtv_lebanon/live.livx/playlist.m3u8", 0xFF1565C0, R.drawable.lg_mtv_lebanon, "MTV", 1),
        new Ch("Al Jadeed", "Lebanon - general - free", "http://185.9.2.18/chid_391/mono.m3u8", 0xFF2E7D32, R.drawable.lg_al_jadeed, "JD", 1),
        new Ch("OTV Lebanon", "Lebanon - general - free", "https://otv.hibridcdn.net/otv/tv_abr/playlist.m3u8", 0xFFEF6C00, 0, "OTV", 1),
        new Ch("Future TV", "Lebanon - general - free", "https://live.kwikmotion.com/futurelive/ftv.smil/playlist.m3u8", 0xFF6A1B9A, R.drawable.lg_future_tv, "FT", 1),
        new Ch("Aghani Aghani TV", "Lebanon - music - free", "https://cdn.streamlane.tv/hls/aghanitv/index.m3u8", 0xFFD81B60, R.drawable.lg_aghani_aghani_tv, "AG", 1),
        new Ch("Arabica TV", "Lebanon - music - free", "http://istream.binarywaves.com:8081/hls/arabica/playlist.m3u8", 0xFF00897B, R.drawable.lg_arabica_tv, "AR", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("Lana TV", "Lebanon - general - free", "https://cdn.streamlane.tv/hls/ltv/master.m3u8", 0xFFD81B60, 0, "LA", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("LBC", "Lebanon - general - free", "http://185.9.2.18/chid_327/index.m3u8", 0xFFC62828, 0, "LBC", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("Al-Manar", "Lebanon - general - free", "https://edge.fastpublish.me/live/index.m3u8", 0xFFEF6C00, 0, "AM", 1),
    };
    // 269 (his ask): Libyan channels, verified Dec 20, 2026
    // (Libya Al Ahrar link was dead, left out).
    static final Ch[] TV_LY = {
        new Ch("Libya Al Wataniya", "Libya - general - live", "https://cdn-globecast.akamaized.net/live/eds/libya_al_watanya/hls_roku/index.m3u8", 0xFF007A3D, R.drawable.lg_libya_al_wataniya, "LY", 1),
        new Ch("Al Masar TV", "Libya - general - live", "https://starmenajo.com/hls/almasar/index.m3u8", 0xFFB71C1C, R.drawable.lg_al_masar_tv, "AM", 1),
        new Ch("Wasat TV", "Libya - general - live", "https://alwasattv.hibridcdn.net/alwasattv/alwasat_abr/playlist.m3u8", 0xFF1565C0, R.drawable.lg_wasat_tv, "W", 1),
        new Ch("Tanasuh TV", "Libya - faith - live", "https://kilolink.pulsarstarsolutions.com/live/smil:tanasuhtv.smil/manifest.m3u8", 0xFF1B7A3D, R.drawable.lg_tanasuh_tv, "T", 1),
    };

    static final Ch[] RADIO_TN = {
        new Ch("Diwan FM", "Tunisia - news & talk - Sfax", "https://streaming.diwanfm.net/stream", 0xFF1565C0, R.drawable.lg_diwan_fm, "DM", 7),
        new Ch("Mosaique FM", "Tunisia - music & talk", "https://radio.mosaiquefm.net/mosalive", 0xFFEF6C00, R.drawable.lg_mosaique_fm, "MF", 7).alt("http://radio.mosaiquefm.net:8000/mosalive"),
        new Ch("Mosaique FM Tarab", "Tunisia - tarab music", "https://radio.mosaiquefm.net/mosatarab", 0xFFAD1457, R.drawable.lg_mosaique_fm, "MT", 7).alt("http://radio.mosaiquefm.net:8000/mosatarab"),
        new Ch("Mosaique FM Gold", "Tunisia - oldies", "https://radio.mosaiquefm.net/mosagold", 0xFF6A1B9A, R.drawable.lg_mosaique_fm, "MG", 7).alt("http://radio.mosaiquefm.net:8000/mosagold"),
        new Ch("Mosaique FM Tounsi", "Tunisia - tunisian music", "https://radio.mosaiquefm.net/mosatounsi", 0xFF00897B, R.drawable.lg_mosaique_fm, "MU", 7).alt("http://radio.mosaiquefm.net:8000/mosatounsi"),
        new Ch("Mosaique FM DJ", "Tunisia - DJ mixes", "https://radio.mosaiquefm.net/mosadj", 0xFF37474F, R.drawable.lg_mosaique_fm, "DJ", 7).alt("http://radio.mosaiquefm.net:8000/mosadj"),
        new Ch("Jawhara FM", "Tunisia - music & talk - Sousse", "https://streaming2.toutech.net/jawharafm", 0xFF1B7A3D, R.drawable.lg_jawhara_fm, "JF", 7),
        new Ch("Express FM", "Tunisia - business & talk", "https://expressfm.ice.infomaniak.ch/expressfm-64.mp3", 0xFF0F2A44, R.drawable.lg_express_fm, "EF", 7),
        new Ch("Radio Tunisie Nationale", "Tunisia - national radio", "http://rtstream.tanitweb.com/nationale", 0xFF5D4037, R.drawable.lg_radio_tunisie_nationale, "TN", 7),
        new Ch("RTCI", "Tunisia - international, French", "http://rtstream.tanitweb.com/rtci", 0xFF003DA5, R.drawable.lg_rtci, "RT", 7),
        new Ch("Zitouna FM", "Tunisia - coran & religion", "https://radio.radiotunisienne.tn/radiozaitouna", 0xFF2E7D32, R.drawable.lg_zitouna_fm, "ZF", 7),
        new Ch("KnOOz FM", "Tunisia - music", "http://streaming.knoozfm.net:8000/knoozfm", 0xFF7B1FA2, R.drawable.lg_knooz_fm, "KZ", 7),
        new Ch("Radio Misk", "Tunisia - music", "https://live.misk.art/stream", 0xFFC62828, R.drawable.lg_radio_misk, "MK", 7),
        new Ch("Sabra FM", "Tunisia - music & talk", "https://manager5.streamradio.fr:1905/stream", 0xFFEF6C00, R.drawable.lg_sabra_fm, "SB", 7),
        new Ch("IFM", "Tunisia - talk & humour - 100.6 FM", "https://live.ifm.tn/radio/8000/ifmlive", 0xFFC62828, R.drawable.lg_ifm_tn, "IFM", 7),
        new Ch("Mosaique FM Studio", "Tunisia - studio TV", "https://webcam.mosaiquefm.net/mosatv/_definst_/studio/playlist.m3u8?DVR", 0xFF00897B, R.drawable.lg_mosaiquefm, "MF", 1),
        new Ch("IFM Live", "Tunisia - YouTube live studio", "https://www.youtube.com/channel/UCvPW0VhnTcxYjWIxCvMlw2Q/live", 0xFFD81B60, R.drawable.lg_youtube, "IF", 0),
        new Ch("Diwan FM Live", "Tunisia - YouTube live studio", "https://www.youtube.com/channel/UCOvTt3b378hpuUXgb46UdMQ/live", 0xFF1565C0, R.drawable.lg_youtube, "DF", 0),
    };

    // 260: country radio lists like Tunisian (verified Dec 20, 2026;
    // unverified-from-here stations at the end of each list).
    static final Ch[] RADIO_DZ = {
        new Ch("Jil FM", "Algeria - youth & music", "https://webradio1.tda.dz:8001/Jeunesse_64K.mp3", 0xFF2E7D32, R.drawable.lg_jil_fm, "JIL", 7),
        new Ch("El Bahdja", "Algeria - Algiers", "https://webradio3.tda.dz:8001/ElBahdja_64K.mp3", 0xFF1565C0, R.drawable.lg_el_bahdja, "EB", 7),
        new Ch("Algerie Internationale", "Algeria - international", "https://webradio3.tda.dz:8001/Internationale_64K.mp3", 0xFF00695C, R.drawable.lg_algerie_internationale, "AI", 7),
        new Ch("Radio Oran", "Algeria - Oran", "https://webradio2.tda.dz:8001/Oran_64K.mp3", 0xFFEF6C00, R.drawable.lg_radio_oran, "OR", 7),
        new Ch("Zaman FM", "Algeria - oldies", "https://webradio2.tda.dz:8001/Zamen_64K.mp3", 0xFF6A1B9A, R.drawable.lg_zaman_fm, "ZA", 7),
        new Ch("Chaine 1", "Algeria - national, Arabic", "https://webradio1.tda.dz:8001/Chaine1_64K.mp3", 0xFFC62828, R.drawable.lg_chaine_1, "C1", 7),
        new Ch("Chaine 3", "Algeria - French", "https://webradio1.tda.dz:8001/Chaine3_64K.mp3", 0xFF37474F, R.drawable.lg_chaine_3, "C3", 7),
    };
    static final Ch[] RADIO_MA = {
        new Ch("Hit Radio", "Morocco - hits", "https://hitradio-maroc.ice.infomaniak.ch/hitradio-maroc-128.mp3", 0xFFC62828, R.drawable.lg_hit_radio, "HIT", 7),
        new Ch("Radio Mars", "Morocco - sport & talk", "https://radiomars.ice.infomaniak.ch/radiomars-128.mp3", 0xFF2E7D32, R.drawable.lg_radio_mars, "RM", 7),
        new Ch("Radio Aswat", "Morocco - talk", "https://broadcast.ice.infomaniak.ch/aswat-high.mp3", 0xFF1565C0, R.drawable.lg_radio_aswat, "AS", 7),
        new Ch("Med Radio", "Morocco - music & talk", "http://medradio.ice.infomaniak.ch/medradio-128.mp3", 0xFFEF6C00, R.drawable.lg_med_radio, "MED", 7),
        new Ch("Medi1 Radio", "Morocco - news & music", "https://cdn.live.easybroadcast.io/live/83_medi1radio-maghreb_8s9i4bn/playlist.m3u8", 0xFF00695C, R.drawable.lg_medi1_radio, "M1", 7),
        new Ch("MFM Radio", "Morocco - music", "https://a5.asurahosting.com:7980/radio.mp3", 0xFF6A1B9A, R.drawable.lg_mfm_radio, "MFM", 7),
    };
    static final Ch[] RADIO_EG = {
        new Ch("Radio Hits 88.2", "Egypt - hits - Cairo", "https://radiohits882.radioca.st/;", 0xFFC62828, R.drawable.lg_radio_hits_882, "88", 7),
        new Ch("On Sport FM", "Egypt - sport", "https://carina.streamerr.co:2020/stream/OnSportFM", 0xFF2E7D32, R.drawable.lg_on_sport_fm, "ON", 7),
        new Ch("Radio 9090", "Egypt - music & talk", "http://9090streaming.mobtada.com/9090FMEGYPT", 0xFFAD1457, R.drawable.lg_radio_9090, "90", 7),
        new Ch("Nogoum FM", "Egypt - music & talk", "https://stream.zeno.fm/qb1zvsykm98uv", 0xFF1565C0, R.drawable.lg_nogoum_fm, "NG", 7),
    };
    static final Ch[] RADIO_SY = {
        new Ch("Qadim FM", "Syria - oldies", "http://usa6.fastcast4u.com:5109/live", 0xFF6A1B9A, 0, "QD", 7),
        new Ch("Sham FM", "Syria - music & talk", "https://radioshamfm.grtvstream.com:8400/;", 0xFFC62828, R.drawable.lg_sham_fm, "SH", 7),
        new Ch("Syria TV Radio", "Syria - general", "https://stream2.syria.fm/syriatv1live/syriatv_audio/icecast.audio", 0xFF2E7D32, R.drawable.lg_syria_tv_radio, "SY", 7),
        new Ch("Nasaem Syria", "Syria - music", "https://stream.zeno.fm/u1wbm3k7gxquv", 0xFF00897B, R.drawable.lg_nasaem_syria, "NS", 7),
    };
    static final Ch[] RADIO_LB = {
        new Ch("Fairuz", "Lebanon - Fairuz songs all day", "https://stream.zeno.fm/9vrahqqfuuhvv", 0xFFD81B60, R.drawable.lg_fairuz, "FZ", 7).alt("https://stream.zeno.fm/xkhnk4vee18uv"),
        new Ch("Voice of Lebanon", "Lebanon - news & talk", "https://l3.itworkscdn.net/itwaudio/9054/stream", 0xFFC62828, R.drawable.lg_voice_of_lebanon, "VL", 7),
        new Ch("Fame FM Lebanon", "Lebanon - hits", "https://l3.itworkscdn.net/itwaudio/9044/stream", 0xFFEF6C00, R.drawable.lg_fame_fm_lebanon, "FM", 7),
        new Ch("Sawt Kol Lebnan", "Lebanon - general", "https://audio.osina.cloud:9323/stream", 0xFF1565C0, R.drawable.lg_sawt_kol_lebnan, "SK", 7),
        new Ch("Adeem", "Lebanon - oldies", "https://usa19.fastcast4u.com/adeem", 0xFF6A1B9A, R.drawable.lg_adeem, "AD", 7),
    };
    static final Ch[] RADIO_AR = {
        new Ch("Rotana FM", "Arabic - music - Saudi", "http://philae.shoutca.st:8250/stream", 0xFFC62828, R.drawable.lg_rotana_fm, "RF", 7),
        new Ch("MBC FM", "Arabic - music & talk - Saudi", "https://radio-mbcfm.mbc.net/radio-mbcfm_1.m3u8", 0xFF1565C0, R.drawable.lg_mbc_fm, "MB", 7),
        new Ch("Al Arabiya FM", "Arabic - news - Saudi", "https://fm.alarabiya.net/fm/myStream/playlist.m3u8", 0xFF0F2A44, R.drawable.lg_al_arabiya_fm, "AA", 7),
        new Ch("Radio 9090", "Arabic - music & talk - Egypt", "http://9090streaming.mobtada.com/9090FMEGYPT", 0xFFAD1457, R.drawable.lg_radio_9090, "90", 7),
    };
    static final Ch[] RADIO_WORLD = {
        new Ch("BBC World Service", "World - news - English", "https://stream.live.vc.bbcmedia.co.uk/bbc_world_service", 0xFFB71C1C, R.drawable.lg_bbc_world_service, "BBC", 7),
        new Ch("BBC World Service (alt)", "World - news - English", "http://a.files.bbci.co.uk/media/live/manifesto/audio/simulcast/hls/nonuk/sbr_low/ak/bbc_world_service.m3u8", 0xFFB71C1C, R.drawable.lg_bbc_world_service, "BBC", 7),
        new Ch("Voice of America", "World - news - English", "https://voa-28.akacast.akamaized.net/hls/live/2022349/voa-28-en/voa-28-en_720p/chunklist.m3u8", 0xFF1565C0, R.drawable.lg_voice_of_america, "VOA", 7),
    };
    static final Ch[] RADIO_CA = {
        new Ch("CBC Radio 1 Toronto", "Canada - news & talk - English", "https://cbcradiolive.akamaized.net/hls/live/2041036/ES_R1ETR/master.m3u8", 0xFFC62828, R.drawable.lg_cbc_radio_1_toronto, "CBC", 7),
        new Ch("ICI Radio-Canada Premi\u00e8re", "Canada - news & talk - French", "https://rcavliveaudio.akamaized.net/hls/live/2006635/P-2QMTL0_MTL/master.m3u8", 0xFF1565C0, R.drawable.lg_ici_radio_canada_premiere, "SRC", 7),
        new Ch("CFRB News/Talk 1010", "Canada - news & talk - Toronto", "http://18303.live.streamtheworld.com/CFRBAMAAC_SC", 0xFF0F2A44, R.drawable.lg_cfrb_newstalk_1010, "1010", 7),
    };
    static final Ch[] RADIO_FR = {
        new Ch("Chante France", "France - french songs", "http://stream.chantefrance.com/Chante_France", 0xFFAD1457, R.drawable.lg_chante_france, "CF", 7),
        new Ch("France Inter", "France - news & talk", "https://stream.radiofrance.fr/franceinter/franceinter.m3u8", 0xFFC62828, R.drawable.lg_france_inter, "FI", 7).alt("http://icecast.radiofrance.fr/franceinter-midfi.mp3"),
        new Ch("France Info", "France - news 24/7", "http://icecast.radiofrance.fr/franceinfo-hifi.aac", 0xFF1565C0, R.drawable.lg_france_info, "FI", 7).alt("https://stream.radiofrance.fr/franceinfo/franceinfo.m3u8"),
        new Ch("France Culture", "France - culture & talk", "http://icecast.radiofrance.fr/franceculture-hifi.aac", 0xFF6A1B9A, R.drawable.lg_france_culture, "FC", 7).alt("https://stream.radiofrance.fr/franceculture/franceculture.m3u8"),
        new Ch("France Musique", "France - classical music", "http://direct.francemusique.fr/live/francemusique-midfi.mp3", 0xFF00897B, R.drawable.lg_france_musique, "FM", 7).alt("https://stream.radiofrance.fr/francemusique/francemusique.m3u8"),
        new Ch("RFI Afrique", "France - news - Africa", "http://live02.rfi.fr/rfiafrique-96k.mp3", 0xFF0F2A44, R.drawable.lg_rfi_afrique, "RFI", 7).alt("https://stream.radiofrance.fr/rfi/rfi.m3u8"),
    };
    static final Ch[] RADIO_US = {
        new Ch("NPR 24 Hour", "USA - news & talk", "http://npr-ice.streamguys1.com/live.mp3", 0xFFC62828, R.drawable.lg_npr_24_hour, "NPR", 7),
        new Ch("WOSU 89.7 NPR News", "USA - news - Ohio", "https://wosu.streamguys1.com/NPR_128", 0xFF1565C0, R.drawable.lg_wosu_897, "WOSU", 7),
        new Ch("Radio Paradise", "USA - music mix", "http://stream-uk1.radioparadise.com/aac-320", 0xFF6A1B9A, R.drawable.lg_radio_paradise, "RP", 7),
        new Ch("SomaFM Groove Salad", "USA - ambient music", "https://ice2.somafm.com/groovesalad-128-mp3", 0xFF00897B, R.drawable.lg_somafm_groove_salad, "SF", 7),
    };
    static final Ch[] RADIO_QURAN = {
        new Ch("Quran - Mishary Alafasy", "Quran radio", "https://radio.mp3islam.com/listen/mishary/radio.mp3", 0xFF2E7D32, R.drawable.lg_quran_mishary_alafasy, "QA", 7),
        new Ch("Quran - Abdulbasit", "Quran radio", "https://radio.mp3islam.com/listen/abdulbasit/radio.mp3", 0xFF1B5E20, R.drawable.lg_quran_abdulbasit, "QB", 7),
        new Ch("Quran - Sudais", "Quran radio", "https://radio.mp3islam.com/listen/sudais/radio.mp3", 0xFF00695C, R.drawable.lg_quran_sudais, "QS", 7),
        new Ch("Quran Radio Kuwait", "Quran radio", "https://radio.mp3islam.com/listen/quran_radio/radio.mp3", 0xFF33691E, R.drawable.lg_quran_radio_kuwait, "QK", 7),
        new Ch("Quran Radio Nablus", "Quran radio", "http://www.quran-radio.org:8002/", 0xFF558B2F, R.drawable.lg_quran_radio_nablus, "QN", 7),
        new Ch("Zitouna FM", "Tunisia - coran & religion", "https://radio.radiotunisienne.tn/radiozaitouna", 0xFF2E7D32, R.drawable.lg_zitouna_fm, "ZF", 7),
    };
    // v1.1 (2026-11-30, his ask): radios WITH VIDEO -- the Tunisian
    // radios that stream their studio live. IFM and Diwan FM Live are
    // YouTube live streams (kind 0, Cobalt); Mosaique FM is the studio
    // cam HLS (kind 1). They stay in AR_GEN too (the Arabic TV list)
    // and live here as the "Live radio streaming" radio sub-category.
    // 247: live studio streams merged into Tunisian (his ask) --
    // IFM/Diwan keep the YouTube logo, Mosaique is studio TV.
    // v1.1: YouTube podcasts (his ask 2026-11-29). Kind 8: tapping a
    // podcast opens its YouTube channel in Cobalt (Family) so he picks
    // an episode there -- podcasts are series, not a single live
    // stream, so the channel page is the right target (no /live).
    // Tunisian first: Inikass (Hedi Zayem, @inikaspodcast, 100K+ subs),
    // Mestkouzi (@Mistkouzi), Diaspora Talks (@diasporainaction40),
    // ZanZanA metal talk show (/c/ZanZanA).
    static final Ch[] PODCAST_TN = {
        new Ch("Inikass", "Tunisia - talk & interviews - Hedi Zayem", "https://www.youtube.com/@podcastin3ikas", 0xFFC62828, R.drawable.lg_pod_inikass, "IN", 8),
        new Ch("Mestkouzi", "Tunisia - conversations & culture - Omar Saoudi", "https://www.youtube.com/@Mistkouzi", 0xFF1565C0, R.drawable.lg_pod_mestkouzi, "MK", 8),
        new Ch("Diaspora Talks", "Tunisia - diaspora ideas & books - derja", "https://www.youtube.com/@diasporainaction40", 0xFF00897B, R.drawable.lg_pod_diaspora_talks, "DT", 8),
        new Ch("Saad Jmal", "Tunisia - talk & debates - Saad Jmal", "https://www.youtube.com/@SaadJmal", 0xFFAD1457, R.drawable.lg_pod_saad_jmal, "SJ", 8),
        new Ch("ZanZanA", "Tunisia - metal interviews & live sessions", "https://www.youtube.com/c/ZanZanA", 0xFF37474F, R.drawable.lg_pod_zanzana, "ZZ", 8),
    };
    static final Ch[] PODCAST_EN = {
        new Ch("Joe Rogan Experience", "USA - long-form interviews", "https://www.youtube.com/@joerogan", 0xFFC62828, R.drawable.lg_pod_joe_rogan, "JRE", 8),
        new Ch("Lex Fridman", "USA - science, tech & philosophy", "https://www.youtube.com/@lexfridman", 0xFF1565C0, R.drawable.lg_pod_lex_fridman, "LF", 8),
        new Ch("Huberman Lab", "USA - health, brain & performance", "https://www.youtube.com/@hubermanlab", 0xFF00897B, R.drawable.lg_pod_huberman_lab, "HL", 8),
        new Ch("Diary of a CEO", "UK - business & life stories - Steven Bartlett", "https://www.youtube.com/@TheDiaryOfACEO", 0xFF6A1B9A, R.drawable.lg_pod_diary_of_a_ceo, "CEO", 8),
        new Ch("Tim Ferriss Show", "USA - tools, tactics & routines", "https://www.youtube.com/@timferriss", 0xFFEF6C00, R.drawable.lg_pod_tim_ferriss, "TF", 8),
        new Ch("Modern Wisdom", "UK - psychology, health & success - Chris Williamson", "https://www.youtube.com/@ChrisWillx", 0xFF37474F, R.drawable.lg_pod_modern_wisdom, "MW", 8),
    };
    static final Ch[] PODCAST_FR = {
        new Ch("HugoD\u00e9crypte \u2014 Actus du jour", "France - daily news in minutes", "https://www.youtube.com/@hugodecrypteactus", 0xFFC62828, R.drawable.lg_pod_hugodecrypte_actus, "HD", 8),
        new Ch("HugoD\u00e9crypte \u2014 Grands Formats", "France - long interviews & reports", "https://www.youtube.com/@hugodecryptegrandsformats", 0xFF1565C0, R.drawable.lg_pod_hugodecrypte_grands, "HG", 8),
        new Ch("Thinkerview", "France - long interviews - society & tech", "https://www.youtube.com/@Thinkerview", 0xFF00897B, R.drawable.lg_pod_thinkerview, "TV", 8),
        new Ch("G\u00e9n\u00e9ration Do It Yourself", "France - entrepreneur stories - Matthieu Stefani", "https://www.youtube.com/c/MatthieuStefani", 0xFF6A1B9A, R.drawable.lg_pod_generation_diy, "GD", 8),
    };
    // v1.1 (2026-12-10, his ask): live documentary channels on YouTube,
    // under YouTube live > Documentary, by language. Handles verified
    // to resolve 2026-12-10: @aljazeeradocumentary, @natgeoabudhabime,
    // @BBCNewsArabic, @FreeDocumentary, @RealStories, @BBCEarth,
    // @NatGeo, @Discovery, @arte, @NatGeoFrance, @France5, @UshuaiaTV.
    // DW Arabic has no @ handle that resolves -- its channel ID is used
    // (UC30ditU5JI16o5NbFsHde_Q, verified 200). /live opens the live
    // stream in Cobalt when the channel is live; otherwise Cobalt shows
    // the channel page. These are kind 0 (plain YouTube), not kind 8 --
    // they are channels, not podcasts.
    static final Ch[] DOC_YT_AR = {
        new Ch("Al Jazeera Documentary", "Documentary - Arabic - live", "https://www.youtube.com/@aljazeeradocumentary/live", 0xFF0F2A44, 0, "AJ", 0),
        new Ch("Nat Geo Abu Dhabi", "Documentary - Arabic - live", "https://www.youtube.com/@natgeoabudhabime/live", 0xFFC17900, 0, "NG", 0),
        new Ch("DW Arabic", "Documentary - Arabic - live", "https://www.youtube.com/channel/UC30ditU5JI16o5NbFsHde_Q/live", 0xFF1565C0, 0, "DW", 0),
        new Ch("BBC Arabic", "Documentary - Arabic - live", "https://www.youtube.com/@BBCNewsArabic/live", 0xFFBB0000, 0, "BB", 0),
    };
    static final Ch[] DOC_YT_EN = {
        new Ch("Free Documentary", "Documentary - English - live", "https://www.youtube.com/@FreeDocumentary/live", 0xFF1565C0, 0, "FD", 0),
        new Ch("Real Stories", "Documentary - English - live", "https://www.youtube.com/@RealStories/live", 0xFF00897B, 0, "RS", 0),
        new Ch("BBC Earth", "Documentary - English - live", "https://www.youtube.com/@BBCEarth/live", 0xFF0D47A1, 0, "BE", 0),
        new Ch("National Geographic", "Documentary - English - live", "https://www.youtube.com/@NatGeo/live", 0xFFC17900, 0, "NG", 0),
        new Ch("Discovery", "Documentary - English - live", "https://www.youtube.com/@Discovery/live", 0xFF1565C0, 0, "DI", 0),
    };
    static final Ch[] DOC_YT_FR = {
        new Ch("ARTE", "Documentary - French - live", "https://www.youtube.com/@arte/live", 0xFFC62828, 0, "AR", 0),
        new Ch("National Geographic France", "Documentary - French - live", "https://www.youtube.com/@NatGeoFrance/live", 0xFFC17900, 0, "NG", 0),
        new Ch("France 5", "Documentary - French - live", "https://www.youtube.com/@France5/live", 0xFF1565C0, 0, "F5", 0),
        new Ch("Ushua\u00efa TV", "Documentary - French - live", "https://www.youtube.com/@UshuaiaTV/live", 0xFF2E7D32, 0, "UT", 0),
    };
    // v4.39: Kids Movies -- Conan long movies (his ask, a section like
    // Series). Full-length movies on YouTube, kind 0 = opens in Cobalt.
    // All 8 verified public (oEmbed 200) on 2026-11-17. These are fan
    // uploads, not an official channel -- they can disappear; the list
    // lives in ~/workspace/kids-series/conan_movies.txt so a dead one
    // can be swapped. The Spacetoon Go "Conan movies" playlist is
    // trailers/clips only, not full movies.
    // v4.40: like Choufli Hal -- one title card per series (his ask).
    // Tap "Conan Movies" to see the movies list (Series.conanmovies).
    // v4.41: renamed from CARTOON_MOVIES -- this is the Kids Movies
    // section now (his ask: kids movies and family movies, separate).
    static final Ch[] KIDS_MOVIES = {
        new Ch("Conan Movies", "Detective Conan - 8 long movies, Arabic", "https://www.youtube.com/watch?v=7zjQ4kvHUKM", 0xFF7B1FA2, R.drawable.lg_conanmovies, "CM", 5, null, "conanmovies"),
    };
    // v4.39: Kids Live -- free kids live channels for the Kids profile
    // Live TV tab (his ask: Live TV in Kids is only kids channels --
    // learning, fun, etc.). All 25 verified live 2026-11-17 (HTTP 200 +
    // #EXTM3U + a real .ts segment). The 5 marked "restream" are bare-IP
    // third-party restreams -- they work now but are the least stable.
    // Majid Kids, Baraem, Jeem, Karameesh, Toyor Al Janah have NO free
    // HLS (satellite + YouTube/app only). Pluto kids channels cannot play
    // in our HLS player (their links are too long, HTTP 414).
    static final Ch[] KIDS_LIVE = {
        new Ch("Spacetoon Arabic", "Kids - Arabic - Spacetoon", "https://live-uae-next.spacetoongo.com/ST_MENA_NEXT/hls/r9p2hjipmw2kl.m3u8", 0xFF1565C0, R.drawable.lg_spacetoonarabic, "SP", 1),
        new Ch("MBC 3 USA", "Kids - Arabic - MBC 3", "https://shd-gcp-live.edgenextcdn.net/live/bitmovin-mbc-3-usa/5d58265a862a476dc7f97694addb5ded/index.m3u8", 0xFF00695C, R.drawable.lg_mbc3usa, "M3", 1),
        new Ch("Amou Yazid TV", "Kids - Arabic - Algeria", "http://mkstream.servehttp.com:1940/AmouYazid/ay1/playlist.m3u8", 0xFF6A1B9A, R.drawable.lg_amouyazidtv, "AY", 1),
        new Ch("Atfal & Mawaheb TV", "Kids - Arabic - Saudi", "https://5aafcc5de91f1.streamlock.net/atfal1.com/atfal2/playlist.m3u8", 0xFFAD1457, R.drawable.lg_atfalmawaheb, "AM", 1),
        new Ch("BabyFirst", "Preschool - Arabic/English", "https://cdn.fast.jwp.services/v1/channel/1_jB6940Ei_TvhvIHDL/manifest.m3u8", 0xFFEF6C00, R.drawable.lg_babyfirst, "BF", 1),
        new Ch("Sat 7 Kids", "Kids - Arabic", "https://svs.itworkscdn.net/sat7kidslive/sat7kids.smil/playlist_dvr.m3u8", 0xFF37474F, R.drawable.lg_sat7kids, "S7", 1),
        new Ch("Koogi TV", "Kids - Arabic", "https://5d658d7e9f562.streamlock.net/koogi.tv/koogi.smil/playlist.m3u8", 0xFF2E7D32, R.drawable.lg_koogitv, "KO", 1),
        new Ch("Taha TV", "Kids - Arabic - Islamic", "https://stream.starmenajo.com/hls/app/live/ts:fhd.m3u8", 0xFF00897B, R.drawable.lg_tahatv, "TA", 1),
        new Ch("Cartoon Network Arabic", "Kids - Arabic - restream", "http://149.100.11.252:8000/play/a056/index.m3u8", 0xFFC62828, R.drawable.lg_cartoonnetworkarabic, "CN", 1),
        new Ch("Nickelodeon Arabia", "Kids - Arabic - restream", "http://85.237.89.159:3342/ar-s/Nickelodeon/index.m3u8", 0xFFEF6C00, R.drawable.lg_nickelodeonarabia, "NK", 1),
        new Ch("PBS Kids", "Kids - English - PBS", "https://livestream.pbskids.org/out/v1/14507d931bbe48a69287e4850e53443c/est.m3u8", 0xFF1565C0, R.drawable.lg_pbskids, "PK", 1),
        new Ch("Baby Shark TV", "Kids - English - Baby Shark", "https://newidco-babysharktv-1-us.roku.wurl.tv/playlist.m3u8", 0xFF00838F, R.drawable.lg_babysharktv, "BS", 1),
        new Ch("HappyKids", "Kids - English - movies/shows", "https://dil9xdvretp0f.cloudfront.net/index.m3u8", 0xFF6A1B9A, R.drawable.lg_happykids, "HK", 1),
        new Ch("Kartoon Channel", "Kids - English - cartoons", "https://lightning-fnf-samsungaus.amagi.tv/playlist.m3u8", 0xFFAD1457, R.drawable.lg_kartoonchannel, "KC", 1),
        new Ch("Moonbug Kids", "Kids - English - Cocomelon/Blippi", "https://moonbug-rokuus.amagi.tv/playlist.m3u8", 0xFF2E7D32, R.drawable.lg_moonbugkids, "MB", 1),
        new Ch("ducktv HD", "Preschool - English", "https://dash3.antik.sk/live/duck_tv/index.m3u8", 0xFFEF6C00, R.drawable.lg_ducktv, "DK", 1),
        new Ch("Boomerang US", "Kids - English - restream", "http://23.237.104.106:8080/USA_BOOMERANG/index.m3u8", 0xFF37474F, R.drawable.lg_boomerangus, "BU", 1),
        new Ch("France 4", "Kids - French - Okoo", "https://r.eu.cdn-redge.media/livehls/oeu/mt/live/france_4/live.livx/playlist.m3u8", 0xFF1565C0, R.drawable.lg_france4, "F4", 1),
        new Ch("Nickelodeon France", "Kids - French - Nick", "https://r.eu.cdn-redge.media/livehls/oeu/mt/live/nickelodeon/live.livx/playlist.m3u8", 0xFFEF6C00, R.drawable.lg_nickelodeonfrance, "NF", 1),
        new Ch("Nickelodeon Junior FR", "Preschool - French - Nick Jr", "https://r.eu.cdn-redge.media/livehls/oeu/mt/live/nickelodeon_junior/live.livx/playlist.m3u8", 0xFF6A1B9A, R.drawable.lg_nickelodeonjuniorfr, "NJ", 1),
        new Ch("Nicktoons France", "Kids - French - Toons", "https://r.eu.cdn-redge.media/livehls/oeu/mt/live/nicktoons/live.livx/playlist.m3u8", 0xFF00897B, R.drawable.lg_nicktoonsfrance, "NT", 1),
        new Ch("Mr Bean Animated FR", "Kids - French - Mr Bean", "https://amg00627-amg00627c31-rakuten-fr-3991.playouts.now.amagi.tv/playlist/amg00627-banijayfast-mrbeanfrcc-rakutenfr/playlist.m3u8", 0xFF37474F, R.drawable.lg_mrbeanfr, "MR", 1),
        new Ch("JapanimTV", "Kids - French - Anime", "https://foxkidstv.be:3369/stream/play.m3u8", 0xFFAD1457, 0, "JA", 1),
        new Ch("Gulli", "Kids - French - restream", "http://99.27.51.147:8080/Gulli/index.m3u8", 0xFFC62828, R.drawable.lg_gulli, "GU", 1),
        new Ch("Boomerang France HD", "Kids - French - restream", "http://41.205.93.154/BOOMERANG/index.m3u8", 0xFF2E7D32, R.drawable.lg_boomerangfrancehd, "BF", 1),
    };
    // v4.35: series on YouTube (VOD playlists, kind 0 = opens in Cobalt).
    // Choufli Hal: Tunisian sitcom, 6 seasons / 135 episodes, 2005-2009.
    // Season by season (his ask), using the season playlists the
    // Choufli Hal channel itself links to. Watania Replay also has one
    // official playlist for the whole sitcom, but he wants it by season.
    // v4.38: one title card per series (his design) -- tap the series,
    // then its seasons (S1, S2, ...), then the episodes. The per-season
    // cards are gone; the seasons live in Series.seasonsFor.
    // v4.41: Family Series -- Choufli Hal + El Khottab (his ask: kids
    // series and family series, separate). Pokemon + Conan moved to
    // KIDS_SERIES below.
    static final Ch[] SERIES = {
        new Ch("Choufli Hal", "Tunisian sitcom - 5 seasons, 2005-2009", "https://www.youtube.com/playlist?list=PLtKHe7Z2QnnH8hjtv4Ehv4x00ZDIhifUr", 0xFFC62828, R.drawable.lg_poster_choufli, "CH", 5, null, "choufli").poster(),
        new Ch("El Khottab Al Bab", "Tunisian sitcom - 2 seasons, 1996-1997", "https://www.youtube.com/playlist?list=PLS4sEUpuUmKiTVRfH9eqGGBhiKCwJEOhu", 0xFF00695C, R.drawable.lg_poster_khottab, "KB", 5, null, "khottab").poster(),
        // v4.37: free series channels (verified live 2026-11-17) -- live
        // series TV, alongside the season episode lists above.
        new Ch("Bab Al Hara", "Series - Arabic - free", "https://shd-amg-fast.edgenextcdn.net/tx010/playlist.m3u8", 0xFF5D4037, R.drawable.lg_poster_babalhara, "BH", 1).poster(),
        new Ch("Maraya", "Series - Arabic - free", "https://shd-amg-fast.edgenextcdn.net/tx008/playlist.m3u8", 0xFF6A1B9A, R.drawable.lg_poster_maraya, "MR", 1).poster(),
        new Ch("MBC Drama USA", "Series - Arabic - free", "https://shd-gcp-live.edgenextcdn.net/live/bitmovin-mbc-drama-usa/ea2f5db904aff224b7066e59c7f585a2/index.m3u8", 0xFFAD1457, R.drawable.lg_mbcdramausa, "MD", 1),
        new Ch("MBC Masr Drama", "Series - Egypt - free", "https://shd-gcp-live.edgenextcdn.net/live/bitmovin-mbc-masr-drama/567b703c19ede6598222de81b0e4508b/index.m3u8", 0xFF00897B, R.drawable.lg_mbcmasrdrama, "ME", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("Nile Drama", "Series - Egypt - free", "http://185.9.2.18/chid_352/index.m3u8", 0xFF1565C0, 0, "ND", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("Jordan Drama", "Series - Jordan - free", "https://playlist.fasttvcdn.com/pl/cc0blorawy1ibohhrupraa/Drama/playlist.m3u8", 0xFF6A1B9A, 0, "JD", 1),
    };
    // v4.41: Kids Series -- Pokemon + Conan (his ask: kids series and
    // family series, separate). Shown in Kids mode and in Family mode.
    static final Ch[] KIDS_SERIES = {
        // v4.39: Pokemon -- official Pokemon TV channel, S1 Indigo League
        // (50 eps) + S2 Orange Islands (40 eps), Arabic audio track.
        new Ch("Pokemon", "Kids series - 2 seasons, 90 episodes, Arabic audio", "https://www.youtube.com/playlist?list=PLRcHmntfmJ8CnSmj4C284-a1euH518aQa", 0xFFF9A825, R.drawable.lg_pokemon, "PK", 5, null, "pokemon"),
        // v4.40: Conan -- 17 verified full Arabic episodes (the max
        // found on YouTube after a full 1-100 sweep), same title-card
        // flow as Choufli Hal.
        new Ch("Conan", "Kids series - Arabic dubbed, 16 episodes", "https://www.youtube.com/results?search_query=\u0627\u0644\u0645\u062d\u0642\u0642+\u0643\u0648\u0646\u0627\u0646+\u0645\u062f\u0628\u0644\u062c", 0xFFD32F2F, R.drawable.lg_conan, "CN", 5, null, "conan"),
        // v4.43: Smurfs -- official Smurfs Arabic channel, 11 verified
        // full remastered episodes, same title-card flow as Conan.
        new Ch("Smurfs", "Kids series - Arabic dubbed, 11 episodes", "https://www.youtube.com/playlist?list=PL9gKglGE2NdF68U5Oaz6Ncv6qQJdVNwEU", 0xFF2196F3, R.drawable.lg_smurfs, "SM", 5, null, "smurfs"),
        // 271 (his ask): Bluey official YouTube live, one card
        // per language, poster picture like the series cards.
        new Ch("Bluey English", "Kids - Bluey live - English", "https://www.youtube.com/@BlueyOfficialChannel/live", 0xFF29ABE2, R.drawable.lg_poster_bluey, "BL", 0).poster(),
        new Ch("Bluey Francais", "Kids - Bluey live - French", "https://www.youtube.com/@BlueyFrancais/live", 0xFF29ABE2, R.drawable.lg_poster_bluey, "BL", 0).poster(),
        new Ch("Bluey Arabic", "Kids - Bluey live - Arabic", "https://www.youtube.com/@BlueyArabicOfficial/live", 0xFF29ABE2, R.drawable.lg_poster_bluey, "BL", 0).poster(),
        // v4.44: Cartoony -- the whole cartoony.net library (Conan parts
        // 1-7, ~352 episodes, plus many other cartoons) inside Cemba as
        // a full-screen web view; the site's own player plays the video.
        new Ch("Cartoony", "Cartoons site - Conan + more, opens in Cemba", "https://cartoony.net/", 0xFF8E24AA, R.drawable.lg_cartoony, "CT", 6),
    };
    static final Ch[] RELIGIOUS = {
        new Ch("Iqraa", "Religious - Arabic", "https://playlist.fasttvcdn.com/pl/dlkqw1ftuvuuzkcb4pxdcg/Iqraafasttv3/playlist.m3u8", 0xFF2E7D32, 0, "IQ", 1),
        new Ch("Iqraa Quran", "Religious - Quran", "https://playlist.fasttvcdn.com/pl/dlkqw1ftuvuuzkcb4pxdcg/Iqraafasttv2/playlist.m3u8", 0xFF1B5E20, 0, "IQ", 1),
        new Ch("Quran TV", "Religious - Quran", "https://ncdn.telewebion.ir/quran/live/playlist.m3u8", 0xFF33691E, 0, "QT", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("Aghapy TV", "Religious - Christian - Arabic", "https://5b622f07944df.streamlock.net/aghapy.tv/aghapy.smil/playlist.m3u8", 0xFF6A1B9A, 0, "AG", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("Coptic TV", "Religious - Christian - Arabic", "https://ctv.icopts.app/CTV/index.fmp4.m3u8", 0xFF1565C0, 0, "CT", 1),
        // 297: verified live 2026-12-27 (UVOtv-inspired, public free stream).
        new Ch("Charity TV", "Religious - Christian - Arabic", "https://652930de05533.streamlock.net/live/ngrp:livestream_all/playlist.m3u8", 0xFF00897B, 0, "CH", 1),
    };
    static final Ch[] BUSINESS = {
        new Ch("Bloomberg TV", "Business - English", "https://bloomberg.com/media-manifest/streams/us.m3u8", 0xFF0F2A44, 0, "BB", 1).alt("https://bloomberg.com/media-manifest/streams/eu.m3u8").alt("https://bloomberg.com/media-manifest/streams/asia.m3u8"),
        new Ch("Sky News Arabia", "Business & news - Arabic", "https://live-stream.skynewsarabia.com/c-horizontal-channel/horizontal-stream/index.m3u8", 0xFF6A1B9A, R.drawable.lg_skynewsarabia, "SN", 1).alt("https://stream.skynewsarabia.com/hls/sna.m3u8"),
    };
    static final Ch[] EDUCATION = {
        new Ch("DW Documentary", "Education - English", "https://dwamdstream103.akamaized.net/hls/live/2015526/dwstream103/master.m3u8", 0xFF1565C0, 0, "DW", 1).alt("https://dwamdstream102.akamaized.net/hls/live/2015525/dwstream102/master.m3u8"),
        new Ch("Euronews English", "Education & news - English", "https://cdn-euronews.akamaized.net/live/eds/euronews-en/25002/index.m3u8", 0xFF00695C, 0, "EN", 1),
        new Ch("Euronews French", "Education & news - French", "https://cdn-euronews.akamaized.net/live/eds/euronews-fr/25026/index.m3u8", 0xFF00897B, 0, "EF", 1),
    };
    static final String[] CATS = { "All channels", "Tunisia", "News", "Arabic", "Sport", "YouTube live", "World", "Series", "Documentary", "Movies", "Music", "Kids Movies", "Kids Series", "Kids", "Radio", "Podcasts \u2014 Tunisian", "Podcasts \u2014 English", "Podcasts \u2014 French", "YouTube live \u2014 Arabic", "Documentary \u2014 Arabic", "Documentary \u2014 English", "Documentary \u2014 French", "Podcasts", "YouTube live \u2014 All", "Documentary \u2014 All", "Kids \u2014 All", "Favorites", "Religious", "Business", "Education", "Algeria", "Morocco", "Egypt", "Syria", "Lebanon", "Libya" };
    // v4.41: Kids categories in CATS -- Kids Movies (11), Kids Series
    // (12), Kids live channels (13). In Kids mode the guide shows only
    // these three (see kidsMode + buildCats + the UP/DOWN keys). Family
    // mode shows all 14. v4.58: Music added after Movies, shifting Kids +1.
    // v1.1 (2026-11-30, his ask): Radio is ONE sidebar entry now --
    // the six separate Radio categories were a long flat list. Radio
    // opens into sub-categories (Live radio streaming, Tunisian,
    // Arabic, World, Canadian, French, USA); OK opens a sub-category,
    // OK on a station plays it. Podcasts shift down (15-17); Kids
    // (11-13) are unchanged.
    static final int RADIO_CAT = 14;
    // v1.1: YouTube podcasts (his ask 2026-11-29). Kind 8 = a YouTube
    // channel (opens in Cobalt like kind 0) with a PODCAST badge.
    static final int PODCAST_TN_CAT = 15;
    static final int PODCAST_EN_CAT = 16;
    static final int PODCAST_FR_CAT = 17;
    // v1.1 (2026-12-10, his ask): grouped sidebar -- the new leaf and
    // group-combined categories. 18-21 are the new leaves (YouTube
    // live Arabic, Documentary YouTube by language); 22-25 are the
    // group headers' combined views (all podcasts, all YouTube live,
    // all documentary YouTube, all kids).
    static final int YT_AR_CAT = 18;
    static final int DOC_YT_AR_CAT = 19;
    static final int DOC_YT_EN_CAT = 20;
    static final int DOC_YT_FR_CAT = 21;
    static final int PODCASTS_ALL_CAT = 22;
    static final int YT_ALL_CAT = 23;
    static final int DOC_YT_ALL_CAT = 24;
    static final int KIDS_ALL_CAT = 25;
    static final int KIDS_MOVIES_CAT = 11;
    static final int KIDS_SERIES_CAT = 12;
    static final int KIDS_CAT = 13;
    static final int FAV_CAT = 26;
    static final int RELIGIOUS_CAT = 27;
    static final int BUSINESS_CAT = 28;
    static final int EDUCATION_CAT = 29;
    static final int DZ_CAT = 30, MA_CAT = 31, EG_CAT = 32, SY_CAT = 33, LB_CAT = 34, LY_CAT = 35;
    // v1.1: the old KIDS_CATS / isKidsCat flat-list helpers are gone --
    // Kids mode is a group in the grouped sidebar now (see ROWS).

    // v1.1 (2026-12-10, his ask): grouped sidebar -- a list with
    // sub-lists. Each row is a group header (isGroup, with children)
    // or a leaf (selects a CATS index, channels show on the right).
    // Channels NEVER appear in the sidebar -- only on the right.
    // Groups: Podcasts first, then All channels, YouTube live
    // (Tunisian, Arabic, Documentary > Arabic/English/French), Kids.
    // Radio is NOT here any more -- it is its own tab (radio mode).
    static final int G_PODCASTS = 0, G_ALL = 1, G_YT = 2, G_DOC = 3, G_KIDS = 4, G_FAV = 5;
    // parent group of each group (-1 = top level). Documentary lives
    // under YouTube live, so its rows need both groups expanded.
    static final int[] GROUP_PARENT = { -1, -1, -1, G_YT, -1, -1 };
    static class Row {
        String label; int level; int cat; int group; boolean isGroup; int groupId;
        Row(String l, int lv, int c, int g, boolean ig, int gid) {
            label = l; level = lv; cat = c; group = g; isGroup = ig; groupId = gid;
        }
    }
    static final Row[] ROWS = {
        new Row("All channels", 0, 0, -1, true, G_ALL),
        // 265 (his ask): Sport first under All channels, before Tunisia.
        new Row("Sport", 1, 4, G_ALL, false, -1),
        new Row("Tunisia", 1, 1, G_ALL, false, -1),
        new Row("Algeria", 1, DZ_CAT, G_ALL, false, -1),
        new Row("Morocco", 1, MA_CAT, G_ALL, false, -1),
        new Row("Egypt", 1, EG_CAT, G_ALL, false, -1),
        new Row("Syria", 1, SY_CAT, G_ALL, false, -1),
        new Row("Lebanon", 1, LB_CAT, G_ALL, false, -1),
        new Row("Libya", 1, LY_CAT, G_ALL, false, -1),
        new Row("News", 1, 2, G_ALL, false, -1),
        new Row("Arabic", 1, 3, G_ALL, false, -1),
        new Row("World", 1, 6, G_ALL, false, -1),
        new Row("Series", 1, 7, G_ALL, false, -1),
        new Row("Documentary", 1, 8, G_ALL, false, -1),
        new Row("Movies", 1, 9, G_ALL, false, -1),
        new Row("Music", 1, 10, G_ALL, false, -1),
        new Row("Religious", 1, RELIGIOUS_CAT, G_ALL, false, -1),
        new Row("Business", 1, BUSINESS_CAT, G_ALL, false, -1),
        new Row("Education", 1, EDUCATION_CAT, G_ALL, false, -1),
        new Row("\u2605 Favorites", 0, FAV_CAT, -1, false, -1),
        new Row("Podcasts", 0, PODCASTS_ALL_CAT, -1, true, G_PODCASTS),
        new Row("Tunisian", 1, PODCAST_TN_CAT, G_PODCASTS, false, -1),
        new Row("English", 1, PODCAST_EN_CAT, G_PODCASTS, false, -1),
        new Row("French", 1, PODCAST_FR_CAT, G_PODCASTS, false, -1),
        new Row("YouTube live", 0, YT_ALL_CAT, -1, true, G_YT),
        new Row("Tunisian", 1, 5, G_YT, false, -1),
        new Row("Arabic", 1, YT_AR_CAT, G_YT, false, -1),
        new Row("Documentary", 1, DOC_YT_ALL_CAT, G_YT, true, G_DOC),
        new Row("Arabic", 2, DOC_YT_AR_CAT, G_DOC, false, -1),
        new Row("English", 2, DOC_YT_EN_CAT, G_DOC, false, -1),
        new Row("French", 2, DOC_YT_FR_CAT, G_DOC, false, -1),
        new Row("Kids", 0, KIDS_ALL_CAT, -1, true, G_KIDS),
        new Row("Kids Movies", 1, KIDS_MOVIES_CAT, G_KIDS, false, -1),
        new Row("Kids Series", 1, KIDS_SERIES_CAT, G_KIDS, false, -1),
        new Row("Kids", 1, KIDS_CAT, G_KIDS, false, -1),
    };
    // Radio mode rows: the 7 radio sub-categories as a plain list
    // (his ask: the Radio tab is a list like Live TV). Each row's
    // cat is the sub-category index (0-6), not a CATS index.
    // 248: Live radio streaming removed here too (247 missed this
    // list, shifting every row by one -- his photo). Its stations
    // live in Tunisian with YouTube/studio icons.
    static final Row[] RADIO_ROWS = {
        new Row("Tunisian", 0, 0, -1, false, -1),
        new Row("Algerian", 0, 1, -1, false, -1),
        new Row("Moroccan", 0, 2, -1, false, -1),
        new Row("Egyptian", 0, 3, -1, false, -1),
        new Row("Syrian", 0, 4, -1, false, -1),
        new Row("Lebanese", 0, 5, -1, false, -1),
        new Row("Arabic", 0, 6, -1, false, -1),
        new Row("World", 0, 7, -1, false, -1),
        new Row("Canadian", 0, 8, -1, false, -1),
        new Row("French", 0, 9, -1, false, -1),
        new Row("USA", 0, 10, -1, false, -1),
        new Row("Quran", 0, 11, -1, false, -1),
    };

    // v4.39: true when Cemba Home is in the Kids profile. The Live TV
    // guide is kids-only then -- only the Kids category is shown and
    // the sidebar cannot leave it.
    boolean kidsMode() {
        return getSharedPreferences("ui", MODE_PRIVATE).getBoolean("kids_mode", false);
    }
    static final int GRID_COLS = 4;

    LinearLayout catCol, gridCol;
    ScrollView gridScroll, catScroll;
    TextView topTitle, topSub, footCount, searchPill;
    String searchQuery = null;
    ArrayList<Ch> shown = new ArrayList<Ch>();
    int cat = 0, chSel = 0, col = 0; // col 0 = categories, 1 = grid; 245: focus starts on the list, not first channel (his ask)
    // v1.1: grouped sidebar -- rowSel is the index into the VISIBLE
    // rows list (see visibleRows()); cat is still the CATS index the
    // selected row maps to, so buildChannels() is unchanged in shape.
    // expanded[] is per group; all groups start expanded (the previews
    // show the sub-lists open). radioMode = the Radio tab: the sidebar
    // is the 7 radio sub-categories and the grid is their stations.
    int rowSel = 0;
    final android.os.Handler okHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    boolean favHeld = false;
    final Runnable favHold = () -> { favHeld = true; toggleFav(); };
    boolean[] expanded = { false, false, false, false, false, false }; // 243: groups start closed, sub-list opens on click (his ask)
    boolean radioMode = false;
    ArrayList<Row> visibleRows = new ArrayList<Row>();
    // v1.1: Radio drill-down -- -1 = the grid shows the radio
    // sub-categories; 0-6 = the grid shows that sub-category's
    // stations. Reset whenever the category changes (see
    // buildChannels). Only used by the old in-guide Radio category;
    // radio mode uses the sidebar instead, so radioSub stays -1 there.
    int radioSub = -1;
    static final String[] RADIO_SUBS = { "Tunisian", "Algerian", "Moroccan", "Egyptian", "Syrian", "Lebanese", "Arabic", "World", "Canadian", "French", "USA", "Quran" };
    static final int[] RADIO_SUB_COLORS = { 0xFFD32F2F, 0xFF2E7D32, 0xFFC62828, 0xFFAD1457, 0xFF00695C, 0xFFD81B60, 0xFF6A1B9A, 0xFF1565C0, 0xFFC62828, 0xFF1B7A3D, 0xFFEF6C00, 0xFF2E7D32 };
    static final String[] RADIO_SUB_INITS = { "TN", "DZ", "MA", "EG", "SY", "LB", "AR", "W", "CA", "FR", "US", "QR" };
    // v1.1: one view per VISIBLE sidebar row (not per CATS entry --
    // the sidebar is grouped now). Rebuilt by buildCats() whenever
    // a group expands or collapses.
    ArrayList<TextView> rowViews = new ArrayList<TextView>();
    ArrayList<View> cardViews = new ArrayList<View>();
    // v3.54: the user's own provider channels (kind 2 = provider HLS).
    ArrayList<Ch> iptv = new ArrayList<Ch>();
    boolean iptvLoading = false;

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    GradientDrawable rounded(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    GradientDrawable redDotBg() {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0xFFE62832);
        return g;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setBackgroundColor(Color.rgb(20, 24, 48));
        root.setPadding(dp(28), dp(28), dp(28), dp(28));
        // ---- Left sidebar ----
        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setBackground(rounded(Color.rgb(26, 31, 62), 16));
        side.setPadding(dp(24), dp(24), dp(24), dp(24));
        // v3.70: sidebar narrower and fonts smaller, like Morph (his ask:
        // "make the left bar smaller and the font smaller like the morphe").
        // Width 320 -> 260dp; CEMBA 34 -> 26sp; Live TV 24 -> 20sp.
        root.addView(side, new LinearLayout.LayoutParams(dp(260), -1));
        TextView brand = new TextView(this);
        brand.setText("CEMBA");
        brand.setTextColor(Color.WHITE);
        brand.setTextSize(26);
        brand.setTypeface(brand.getTypeface(), android.graphics.Typeface.BOLD);
        side.addView(brand);
        LinearLayout liveRow = new LinearLayout(this);
        liveRow.setOrientation(LinearLayout.HORIZONTAL);
        liveRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lrl = new LinearLayout.LayoutParams(-2, -2);
        lrl.topMargin = dp(6);
        side.addView(liveRow, lrl);
        View dot = new View(this);
        dot.setBackground(redDotBg());
        liveRow.addView(dot, new LinearLayout.LayoutParams(dp(16), dp(16)));
        TextView liveTv = new TextView(this);
        liveTv.setText("Live TV");
        liveTv.setTextColor(0xFFFFD200);
        liveTv.setTextSize(20);
        LinearLayout.LayoutParams ltl = new LinearLayout.LayoutParams(-2, -2);
        ltl.leftMargin = dp(10);
        liveRow.addView(liveTv, ltl);
        catCol = new LinearLayout(this);
        catCol.setOrientation(LinearLayout.VERTICAL);
        catScroll = new ScrollView(this);
        catScroll.setVerticalScrollBarEnabled(false);
        // v1.1: the ScrollViews must never take focus or eat D-pad keys
        // (see dispatchKeyEvent) -- they only scroll programmatically
        // from refresh(). A focused ScrollView scrolls itself on
        // Up/Down and the Activity never sees the key.
        catScroll.setFocusable(false);
        catScroll.addView(catCol);
        LinearLayout.LayoutParams ccl = new LinearLayout.LayoutParams(-1, 0, 1);
        ccl.topMargin = dp(28);
        side.addView(catScroll, ccl);
        footCount = new TextView(this);
        footCount.setTextColor(Color.rgb(175, 180, 200));
        footCount.setTextSize(18);
        side.addView(footCount);
        TextView footPage = new TextView(this);
        footPage.setText("Page 1 \u2014 Next >");
        footPage.setTextColor(Color.rgb(175, 180, 200));
        footPage.setTextSize(18);
        side.addView(footPage);
        // ---- Main area ----
        LinearLayout main = new LinearLayout(this);
        main.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0, -1, 1);
        mlp.leftMargin = dp(32);
        root.addView(main, mlp);
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        main.addView(top, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout topTx = new LinearLayout(this);
        topTx.setOrientation(LinearLayout.VERTICAL);
        top.addView(topTx, new LinearLayout.LayoutParams(0, -2, 1));
        topTitle = new TextView(this);
        topTitle.setTextColor(Color.WHITE);
        topTitle.setTextSize(34);
        topTitle.setTypeface(topTitle.getTypeface(), android.graphics.Typeface.BOLD);
        topTx.addView(topTitle);
        topSub = new TextView(this);
        topSub.setTextColor(Color.rgb(175, 180, 200));
        topSub.setTextSize(20);
        topTx.addView(topSub);
        // v3.69: the search pill WORKS now (Morph style) -- tap it to type a
        // channel name and the grid filters to matches. Tap it again with a
        // query set to clear the search.
        searchPill = new TextView(this);
        searchPill.setText("Search");
        searchPill.setTextColor(Color.rgb(175, 180, 200));
        searchPill.setTextSize(22);
        searchPill.setPadding(dp(28), dp(12), dp(28), dp(12));
        GradientDrawable sg = rounded(Color.rgb(38, 44, 78), 28);
        sg.setStroke(dp(2), Color.rgb(70, 80, 130));
        searchPill.setBackground(sg);
        searchPill.setFocusable(true);
        searchPill.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openSearch(); }
        });
        top.addView(searchPill);
        gridScroll = new ScrollView(this);
        gridScroll.setVerticalScrollBarEnabled(false);
        // v1.1: never take focus or eat D-pad keys (see dispatchKeyEvent).
        gridScroll.setFocusable(false);
        LinearLayout.LayoutParams gsl = new LinearLayout.LayoutParams(-1, -1);
        gsl.topMargin = dp(20);
        main.addView(gridScroll, gsl);
        gridCol = new LinearLayout(this);
        gridCol.setOrientation(LinearLayout.VERTICAL);
        gridScroll.addView(gridCol);
        setContentView(root);
        radioMode = getIntent().getBooleanExtra("radio", false);
        // v1.2 code 230 (his report Dec 11: list started with All
        // channels instead of Podcasts): default -1 = no start cat
        // asked for. The old default 0 IS All channels, so every
        // normal open selected it and the sidebar auto-scroll pushed
        // Podcasts off the top. Nobody passes a "cat" extra today.
        int startCat = getIntent().getIntExtra("cat", -1);
        if (startCat >= 0 && startCat < CATS.length) cat = startCat;
        // v4.39: Kids mode opens straight on the Kids category.
        if (kidsMode()) { cat = KIDS_CAT; expanded[G_KIDS] = true; }
        // v1.1: Radio tab -- the sidebar is the 7 sub-categories and
        // the grid is the first one's stations. radioSub is the
        // selected sub-category (0 = Live radio streaming).
        if (radioMode) { radioSub = 0; rowSel = 0; col = 0; }
        else if (kidsMode()) { rowSel = 0; col = 0; }
        buildCats();
        // v1.1: the selected row drives cat. On open, the first visible
        // row is selected (Podcasts in Family, Kids in Kids mode) --
        // unless a start cat was given, in which case find its row.
        if (!radioMode) {
            int want = startCat;
            if (kidsMode()) want = KIDS_CAT;
            // Code 230: only hunt for a start row when one was asked
            // for (or Kids). want == -1 keeps rowSel 0 -- Podcasts at
            // the top, selected, as designed in 218.
            if (want >= 0) for (int i = 0; i < visibleRows.size(); i++) {
                if (visibleRows.get(i).cat == want) { rowSel = i; cat = want; break; }
            }
            if (visibleRows.size() > 0 && rowSel < visibleRows.size()) cat = visibleRows.get(rowSel).cat;
        }
        buildChannels();
        refresh();
        // 293: apply the remote channel feed when it lands (cache
        // first, then network); rebuild keeps selection/category.
        Channels.load(this, new Runnable() {
            @Override public void run() {
                if (!isFinishing()) { buildChannels(); refresh(); }
            }
        });
        // 273: Matches widget watch option -- play this channel.
        final String playName = getIntent().getStringExtra("play_name");
        if (playName != null && playName.length() > 0) {
            okHandler.postDelayed(new Runnable() {
                @Override public void run() {
                    Ch[][] all = { L("SPORT", SPORT), L("AR_GEN", AR_GEN), L("FREE", FREE) };
                    for (Ch[] arr : all) for (Ch c : arr)
                        if (playName.equals(c.name)) {
                            shown.clear(); shown.add(c); chSel = 0; playSelected(); return;
                        }
                }
            }, 600);
        }
    }

    // v1.1: the rows currently shown in the sidebar. Top-level groups
    // always show; a child shows only when every ancestor group is
    // expanded. Kids mode shows only the Kids group and its leaves.
    // Radio mode shows the 7 radio sub-categories instead of ROWS.
    // The visibility math is Logic.visibleSidebarRows() (unit-tested).
    void computeVisibleRows() {
        visibleRows.clear();
        if (radioMode) {
            for (int i = 0; i < RADIO_ROWS.length; i++) visibleRows.add(RADIO_ROWS[i]);
        } else {
            int n = ROWS.length;
            int[] level = new int[n], group = new int[n], groupId = new int[n];
            for (int i = 0; i < n; i++) {
                level[i] = ROWS[i].level;
                group[i] = ROWS[i].group;
                groupId[i] = ROWS[i].isGroup ? ROWS[i].groupId : -1;
            }
            int kidsOnly = kidsMode() ? G_KIDS : -1;
            int[] idx = Logic.visibleSidebarRows(level, group, groupId, GROUP_PARENT, expanded, kidsOnly);
            for (int i = 0; i < idx.length; i++) visibleRows.add(ROWS[idx[i]]);
        }
        if (rowSel >= visibleRows.size()) rowSel = 0;
        if (rowSel < 0) rowSel = 0;
    }

    void buildCats() {
        // v1.1: grouped sidebar. Group headers get a down/right arrow
        // and bold text; sub-list rows are indented (level 1 = one step,
        // level 2 = two steps) and smaller. Channels never appear
        // here -- only groups and categories; channels are on the
        // right side only (his ask).
        computeVisibleRows();
        catCol.removeAllViews();
        rowViews.clear();
        for (int i = 0; i < visibleRows.size(); i++) {
            Row r = visibleRows.get(i);
            TextView t = new TextView(this);
            String label = r.label;
            if (r.isGroup) label = (expanded[r.groupId] ? "\u25BE  " : "\u25B8  ") + label;
            t.setText(label);
            t.setTextSize(r.level == 0 ? 18 : (r.level == 1 ? 17 : 16));
            if (r.isGroup) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
            int leftPad = dp(18) + r.level * dp(22);
            t.setPadding(leftPad, dp(6), dp(18), dp(6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(4);
            catCol.addView(t, lp);
            rowViews.add(t);
        }
    }

    // v1.1: the full guide list (cat 0) as one helper.
    void addAllGuide() {
        addAll(L("FREE", FREE)); addAll(L("AR_NEWS", AR_NEWS)); addAll(L("AR_GEN", AR_GEN)); addAll(L("TV_DZ", TV_DZ)); addAll(L("TV_MA", TV_MA)); addAll(L("TV_EG", TV_EG)); addAll(L("TV_SY", TV_SY)); addAll(L("TV_LB", TV_LB)); addAll(L("TV_LY", TV_LY)); addAll(L("SPORT", SPORT)); addAll(L("WORLD", WORLD)); addAll(L("SERIES", SERIES)); addAll(L("DOC", DOC)); addAll(L("MOVIES", MOVIES)); addAll(L("MUSIC", MUSIC)); addAll(L("KIDS_MOVIES", KIDS_MOVIES)); addAll(L("KIDS_SERIES", KIDS_SERIES)); addAll(L("YT", YT));
        if (iptvConfiguredHere()) {
            if (iptv.isEmpty()) {
                shown.add(new Ch(iptvLoading ? "Loading provider channels..." : "No provider channels found", iptvLoading ? "Please wait" : "Test the connection in Settings > My IPTV", null, 0xFF3A4152, 0, "?", 3));
                if (!iptvLoading) loadIptv();
            } else { for (Ch c : iptv) shown.add(c); }
        }
    }

    void addAll(Ch[] a) { for (Ch c : a) shown.add(c); }

    /** v1.2 (2026-12-11, his ask): Podcasts row in Watching -- look a
     *  podcast channel up by its URL, so Watching can show its short
     *  name, colour and initials. Null when the URL is not a podcast. */
    static Ch podcastByUrl(String url) {
        if (url == null) return null;
        for (Ch[] arr : new Ch[][] { L("PODCAST_TN", PODCAST_TN), L("PODCAST_EN", PODCAST_EN), L("PODCAST_FR", PODCAST_FR) })
            for (Ch c : arr) if (url.equals(c.url)) return c;
        return null;
    }

    // v1.2 (2026-12-11, his ask): Podcasts row in Watching -- remember
    // the YouTube podcasts he opens, newest first (max 8, deduped).
    void recordPodcast(String url) {
        if (url == null || url.length() == 0) return;
        SharedPreferences p = getSharedPreferences("ui", MODE_PRIVATE);
        // v1.2 code 230 (his report Dec 11: Podcasts row missing after
        // opening a podcast): commit(), not apply() -- the write must
        // be on disk before Cobalt opens, in case the box kills the
        // launcher process while Cobalt is in front (2 GB box).
        p.edit().putString("recent_podcasts", Logic.recentAdd(p.getString("recent_podcasts", ""), url, 8)).commit();
    }

    /** The stations of one radio sub-category, by its index in
     *  RADIO_SUBS. Pure lookup, no UI. */
    static Ch[] radioSubStations(int sub) {
        switch (sub) {
            case 0: return L("RADIO_TN", RADIO_TN);
            case 1: return L("RADIO_DZ", RADIO_DZ);
            case 2: return L("RADIO_MA", RADIO_MA);
            case 3: return L("RADIO_EG", RADIO_EG);
            case 4: return L("RADIO_SY", RADIO_SY);
            case 5: return L("RADIO_LB", RADIO_LB);
            case 6: return L("RADIO_AR", RADIO_AR);
            case 7: return L("RADIO_WORLD", RADIO_WORLD);
            case 8: return L("RADIO_CA", RADIO_CA);
            case 9: return L("RADIO_FR", RADIO_FR);
            case 10: return L("RADIO_US", RADIO_US);
            case 11: return L("RADIO_QURAN", RADIO_QURAN);
            default: return L("RADIO_TN", RADIO_TN);
        }
    }

    java.util.Set<String> favUrls() {
        String v = getSharedPreferences("ui", MODE_PRIVATE).getString("live_favs", "");
        java.util.Set<String> out = new java.util.HashSet<String>();
        if (v != null) for (String u : v.split("\n")) if (u.length() > 0) out.add(u);
        return out;
    }
    void toggleFav() {
        if (shown.isEmpty() || chSel >= shown.size()) return;
        Ch c = shown.get(chSel);
        if (c.url == null || c.url.length() == 0 || c.kind == 3 || c.kind == 9) return;
        java.util.Set<String> favs = favUrls();
        boolean added = !favs.contains(c.url);
        if (added) favs.add(c.url); else favs.remove(c.url);
        StringBuilder sb = new StringBuilder();
        for (String u : favs) sb.append(u).append("\n");
        getSharedPreferences("ui", MODE_PRIVATE).edit().putString("live_favs", sb.toString()).commit();
        Toast.makeText(this, (added ? "\u2605 Added to Favorites: " : "Removed from Favorites: ") + c.name, Toast.LENGTH_SHORT).show();
        if (cat == FAV_CAT) { buildChannels(); refresh(); }
    }
    void buildChannels() {
        // v1.1: Radio tab (radio mode) -- the sidebar IS the list of
        // sub-categories, so the grid is just that sub-category's
        // stations. No drill-down cards any more.
        if (radioMode) {
            shown.clear();
            addAll(radioSubStations(radioSub < 0 ? 0 : radioSub));
            if (searchQuery != null && searchQuery.length() > 0) {
                String q = searchQuery.toLowerCase(java.util.Locale.US);
                java.util.List<Ch> kept = new java.util.ArrayList<Ch>();
                for (Ch c : shown) if (c.name != null && c.name.toLowerCase(java.util.Locale.US).contains(q)) kept.add(c);
                shown.clear(); shown.addAll(kept);
            }
            buildGridCards();
            return;
        }
        // v1.1: leaving Radio drops the drill-down, so coming back to
        // Radio always shows the sub-categories first.
        if (cat != RADIO_CAT) radioSub = -1;
        shown.clear();
        if (cat == 0) {
            addAllGuide();
        }
        else if (cat == 1) { Ch[] tn = L("AR_GEN", AR_GEN); for (int i = 0; i < tn.length && i < 5; i++) shown.add(tn[i]); addAll(L("YT", YT)); }
        else if (cat == 2) { addAll(L("FREE", FREE)); addAll(L("AR_NEWS", AR_NEWS)); }
        else if (cat == 3) { addAll(L("AR_NEWS", AR_NEWS)); addAll(L("AR_GEN", AR_GEN)); }
        else if (cat == 4) { addAll(L("SPORT", SPORT)); }
        else if (cat == 5) { addAll(L("YT_TN", YT_TN)); }
        else if (cat == 6) { addAll(L("WORLD", WORLD)); }
        else if (cat == 7) { addAll(L("SERIES", SERIES)); }
        else if (cat == 8) { addAll(L("DOC", DOC)); }
        else if (cat == 9) { addAll(L("MOVIES", MOVIES)); }
        else if (cat == 10) { addAll(L("MUSIC", MUSIC)); }
        else if (cat == 11) { addAll(L("KIDS_MOVIES", KIDS_MOVIES)); }
        else if (cat == 12) { addAll(L("KIDS_SERIES", KIDS_SERIES)); }
        else if (cat == 13) { addAll(L("KIDS_LIVE", KIDS_LIVE)); }
        else if (cat == RADIO_CAT) {
            // v1.1: Radio drill-down. With no sub-category chosen, the
            // grid shows the 7 sub-categories as cards (kind 9); OK on
            // one opens its stations. With one chosen, the grid shows
            // that sub-category's stations.
            if (radioSub < 0) {
                for (int i = 0; i < RADIO_SUBS.length; i++) {
                    Ch[] arr = radioSubStations(i);
                    shown.add(new Ch(RADIO_SUBS[i], arr.length + " stations", "", RADIO_SUB_COLORS[i], 0, RADIO_SUB_INITS[i], 9).subCat(i));
                }
            } else {
                addAll(radioSubStations(radioSub));
            }
        }
        else if (cat == PODCAST_TN_CAT) { addAll(L("PODCAST_TN", PODCAST_TN)); }
        else if (cat == PODCAST_EN_CAT) { addAll(L("PODCAST_EN", PODCAST_EN)); }
        else if (cat == PODCAST_FR_CAT) { addAll(L("PODCAST_FR", PODCAST_FR)); }
        else if (cat == YT_AR_CAT) { addAll(L("YT_AR", YT_AR)); }
        else if (cat == DOC_YT_AR_CAT) { addAll(L("DOC_YT_AR", DOC_YT_AR)); }
        else if (cat == DOC_YT_EN_CAT) { addAll(L("DOC_YT_EN", DOC_YT_EN)); }
        else if (cat == DOC_YT_FR_CAT) { addAll(L("DOC_YT_FR", DOC_YT_FR)); }
        else if (cat == PODCASTS_ALL_CAT) { addAll(L("PODCAST_TN", PODCAST_TN)); addAll(L("PODCAST_EN", PODCAST_EN)); addAll(L("PODCAST_FR", PODCAST_FR)); }
        else if (cat == YT_ALL_CAT) { addAll(L("YT_TN", YT_TN)); addAll(L("YT_AR", YT_AR)); }
        else if (cat == DOC_YT_ALL_CAT) { addAll(L("DOC_YT_AR", DOC_YT_AR)); addAll(L("DOC_YT_EN", DOC_YT_EN)); addAll(L("DOC_YT_FR", DOC_YT_FR)); }
        else if (cat == FAV_CAT) {
            java.util.Set<String> favs = favUrls();
            if (favs.isEmpty()) shown.add(new Ch("No favorites yet", "Hold OK on a channel to add it here", null, 0xFF3A4152, 0, "\u2605", 3));
            else {
                java.util.List<Ch> all = new java.util.ArrayList<Ch>();
                for (Ch[] a : new Ch[][]{L("FREE",FREE),L("AR_NEWS",AR_NEWS),L("AR_GEN",AR_GEN),L("TV_DZ",TV_DZ),L("TV_MA",TV_MA),L("TV_EG",TV_EG),L("TV_SY",TV_SY),L("TV_LB",TV_LB),L("SPORT",SPORT),L("WORLD",WORLD),L("SERIES",SERIES),L("DOC",DOC),L("MOVIES",MOVIES),L("MUSIC",MUSIC),L("RELIGIOUS",RELIGIOUS),L("BUSINESS",BUSINESS),L("EDUCATION",EDUCATION),L("KIDS_MOVIES",KIDS_MOVIES),L("KIDS_SERIES",KIDS_SERIES),L("KIDS_LIVE",KIDS_LIVE),L("YT",YT),L("YT_AR",YT_AR),L("PODCAST_TN",PODCAST_TN),L("PODCAST_EN",PODCAST_EN),L("PODCAST_FR",PODCAST_FR)}) for (Ch c : a) all.add(c);
                for (Ch c : iptv) all.add(c);
                java.util.Set<String> seen = new java.util.HashSet<String>();
                for (Ch c : all) if (c.url != null && favs.contains(c.url) && seen.add(c.url)) shown.add(c);
            }
        }
        else if (cat == RELIGIOUS_CAT) { addAll(L("RELIGIOUS", RELIGIOUS)); }
        else if (cat == BUSINESS_CAT) { addAll(L("BUSINESS", BUSINESS)); }
        else if (cat == EDUCATION_CAT) { addAll(L("EDUCATION", EDUCATION)); }
        else if (cat == DZ_CAT) { addAll(L("TV_DZ", TV_DZ)); }
        else if (cat == MA_CAT) { addAll(L("TV_MA", TV_MA)); }
        else if (cat == EG_CAT) { addAll(L("TV_EG", TV_EG)); }
        else if (cat == SY_CAT) { addAll(L("TV_SY", TV_SY)); }
        else if (cat == LB_CAT) { addAll(L("TV_LB", TV_LB)); }
        else if (cat == LY_CAT) { addAll(L("TV_LY", TV_LY)); }
        else if (cat == KIDS_ALL_CAT) { addAll(L("KIDS_MOVIES", KIDS_MOVIES)); addAll(L("KIDS_SERIES", KIDS_SERIES)); addAll(L("KIDS_LIVE", KIDS_LIVE)); }
        else { addAll(L("KIDS_LIVE", KIDS_LIVE)); }
        // 300: YouTube channels move to end of list, stable order
        // (direct streams first, relative order preserved).
        {
            java.util.List<Ch> direct = new java.util.ArrayList<Ch>();
            java.util.List<Ch> yt = new java.util.ArrayList<Ch>();
            for (Ch c : shown) (c.kind == 0 && Logic.isYoutube(c.url) ? yt : direct).add(c);
            shown.clear(); shown.addAll(direct); shown.addAll(yt);
        }
        // v3.69: search filter -- when a query is set, keep only channels
        // whose name contains it (case-insensitive), across the category.
        if (searchQuery != null && searchQuery.length() > 0) {
            String q = searchQuery.toLowerCase(java.util.Locale.US);
            java.util.List<Ch> kept = new java.util.ArrayList<Ch>();
            for (Ch c : shown) if (c.name != null && c.name.toLowerCase(java.util.Locale.US).contains(q)) kept.add(c);
            shown.clear(); shown.addAll(kept);
        }
        buildGridCards();
    }

    // v1.1: the card grid, shared by the normal path and radio mode.
    void buildGridCards() {
        if (chSel >= shown.size()) chSel = 0;
        gridCol.removeAllViews();
        cardViews.clear();
        for (int r = 0; r * GRID_COLS < shown.size(); r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
            rlp.bottomMargin = dp(20);
            gridCol.addView(row, rlp);
            for (int c = 0; c < GRID_COLS; c++) {
                int idx = r * GRID_COLS + c;
                if (idx >= shown.size()) {
                    View sp = new View(this);
                    row.addView(sp, new LinearLayout.LayoutParams(0, -2, 1));
                    continue;
                }
                Ch ch = shown.get(idx);
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(14), dp(14), dp(14), dp(14));
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -2, 1);
                if (c > 0) clp.leftMargin = dp(20);
                row.addView(card, clp);
                cardViews.add(card);
                // Logo area with initials + red live dot (top-right).
                FrameLayout logo = new FrameLayout(this);
                GradientDrawable lbg = rounded(ch.color, 12);
                logo.setBackground(lbg);
                LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-1, dp(130));
                card.addView(logo, llp);
                if (ch.logo != 0) {
                    android.widget.ImageView iv = new android.widget.ImageView(this);
                    iv.setImageResource(ch.logo);
                    iv.setScaleType(ch.poster ? android.widget.ImageView.ScaleType.FIT_CENTER : android.widget.ImageView.ScaleType.CENTER_CROP);
                    logo.addView(iv, new FrameLayout.LayoutParams(-1, -1));
                } else {
                    TextView init = new TextView(this);
                    init.setText(ch.init);
                    init.setTextColor(Color.WHITE);
                    init.setTextSize(44);
                    init.setTypeface(init.getTypeface(), android.graphics.Typeface.BOLD);
                    init.setGravity(Gravity.CENTER);
                    logo.addView(init, new FrameLayout.LayoutParams(-1, -1));
                }
                // v1.1: no red live dot on a radio sub-category card
                // (kind 9) -- it is a folder, not a live channel.
                if (ch.kind != 9) {
                    View rdot = new View(this);
                    rdot.setBackground(redDotBg());
                    FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(dp(20), dp(20));
                    dlp.gravity = Gravity.TOP | Gravity.END;
                    dlp.topMargin = dp(10);
                    dlp.rightMargin = dp(10);
                    logo.addView(rdot, dlp);
                }
                // Name row: YouTube channels get a small red YouTube
                // badge (play triangle) before the name, so it is clear
                // they open in YouTube and Back behaves differently.
                LinearLayout nrow = new LinearLayout(this);
                nrow.setOrientation(LinearLayout.HORIZONTAL);
                nrow.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout.LayoutParams nrlp = new LinearLayout.LayoutParams(-1, -2);
                nrlp.topMargin = dp(12);
                card.addView(nrow, nrlp);
                if (ch.kind == 0) {
                    TextView yb = new TextView(this);
                    yb.setText("\u25B6");
                    yb.setTextColor(Color.WHITE);
                    yb.setTextSize(13);
                    yb.setGravity(Gravity.CENTER);
                    yb.setBackground(rounded(0xFFFF0000, 6));
                    LinearLayout.LayoutParams ylp = new LinearLayout.LayoutParams(dp(30), dp(22));
                    ylp.rightMargin = dp(8);
                    nrow.addView(yb, ylp);
                }
                // v1.1: Radio stations get a small amber RADIO badge
                // before the name, so they are not mistaken for TV.
                if (ch.kind == 7) {
                    TextView rb = new TextView(this);
                    rb.setText("RADIO");
                    rb.setTextColor(Color.WHITE);
                    rb.setTextSize(11);
                    rb.setTypeface(rb.getTypeface(), android.graphics.Typeface.BOLD);
                    rb.setGravity(Gravity.CENTER);
                    rb.setBackground(rounded(0xFFFF8F00, 6));
                    rb.setPadding(dp(6), dp(2), dp(6), dp(2));
                    LinearLayout.LayoutParams rblp = new LinearLayout.LayoutParams(-2, dp(22));
                    rblp.rightMargin = dp(8);
                    nrow.addView(rb, rblp);
                }
                // v1.1: YouTube podcasts get a small purple PODCAST
                // badge before the name.
                if (ch.kind == 8) {
                    TextView pb = new TextView(this);
                    pb.setText("PODCAST");
                    pb.setTextColor(Color.WHITE);
                    pb.setTextSize(11);
                    pb.setTypeface(pb.getTypeface(), android.graphics.Typeface.BOLD);
                    pb.setGravity(Gravity.CENTER);
                    pb.setBackground(rounded(0xFF7B1FA2, 6));
                    pb.setPadding(dp(6), dp(2), dp(6), dp(2));
                    LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(-2, dp(22));
                    pblp.rightMargin = dp(8);
                    nrow.addView(pb, pblp);
                }
                TextView n = new TextView(this);
                n.setText(ch.name);
                n.setTextColor(Color.WHITE);
                // v1.1: 24sp clipped long names to a stub ("Al" for
                // "Al Jazeera") -- 21sp fits more, and ellipsize degrades
                // gracefully to "..." instead of a hard cut.
                n.setTextSize(21);
                n.setTypeface(n.getTypeface(), android.graphics.Typeface.BOLD);
                n.setMaxLines(1);
                n.setEllipsize(android.text.TextUtils.TruncateAt.END);
                nrow.addView(n, new LinearLayout.LayoutParams(0, -2, 1));
                // v1.1: a radio sub-category card opens -- a ">" at the
                // end of the name says so.
                if (ch.kind == 9) {
                    TextView chev = new TextView(this);
                    chev.setText("\u203A");
                    chev.setTextColor(Color.rgb(255, 210, 0));
                    chev.setTextSize(28);
                    chev.setTypeface(chev.getTypeface(), android.graphics.Typeface.BOLD);
                    nrow.addView(chev, new LinearLayout.LayoutParams(-2, -2));
                }
                TextView s = new TextView(this);
                s.setText(ch.sub);
                s.setTextColor(Color.rgb(175, 180, 200));
                s.setTextSize(18);
                s.setMaxLines(1);
                s.setEllipsize(android.text.TextUtils.TruncateAt.END);
                card.addView(s);
            }
        }
    }

    void refresh() {
        for (int i = 0; i < rowViews.size(); i++) {
            TextView t = rowViews.get(i);
            if (t == null) continue;
            GradientDrawable g = rounded(Color.TRANSPARENT, 12);
            if (i == rowSel) {
                g.setColor(col == 0 ? 0xFFFFD200 : Color.rgb(58, 68, 120));
                t.setTextColor(col == 0 ? Color.rgb(20, 20, 20) : Color.WHITE);
                t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
            } else {
                t.setTextColor(Color.rgb(225, 230, 240));
                t.setTypeface(t.getTypeface(), android.graphics.Typeface.NORMAL);
            }
            t.setBackground(g);
        }
        for (int i = 0; i < cardViews.size(); i++) {
            View card = cardViews.get(i);
            GradientDrawable g;
            if (i == chSel && col == 1) {
                // v1.1: the focused card must be unmistakable from the
                // couch -- the old 3dp yellow stroke was too thin to spot
                // (his report: "the yellow one gets lost"). Thicker
                // 5dp yellow border + a much brighter card background.
                g = rounded(Color.rgb(96, 106, 170), 16);
                g.setStroke(dp(5), 0xFFFFD200);
            } else {
                g = rounded(Color.rgb(38, 44, 78), 16);
                g.setStroke(dp(2), Color.rgb(70, 80, 130));
            }
            card.setBackground(g);
        }
        int shownCount = shown.size();
        topTitle.setText(radioMode ? "Radio \u2014 " + RADIO_SUBS[radioSub < 0 ? 0 : radioSub] : (cat == RADIO_CAT && radioSub >= 0 ? "Radio \u2014 " + RADIO_SUBS[radioSub] : CATS[cat]));
        if (radioMode)
            topSub.setText(shown.size() + " stations \u2014 choose one to play");
        else if (cat == RADIO_CAT && radioSub < 0)
            topSub.setText(RADIO_SUBS.length + " categories \u2014 choose one to open");
        else
            topSub.setText(shown.size() + " titles \u2014 choose a channel to play"
                + ((searchQuery != null && searchQuery.length() > 0) ? ("  \u2022  searching: " + searchQuery) : ""));
        footCount.setText(shownCount + (radioMode ? " stations" : (cat == RADIO_CAT && radioSub < 0 ? " categories" : " channels")) + " \u2022 free");
        if (searchPill != null) searchPill.setText((searchQuery != null && searchQuery.length() > 0) ? ("X  " + searchQuery) : "Search");
        // v1.1: scroll to the ACTUAL selected row, not a hardcoded 270dp
        // per row. The real row is ~253dp (card ~233dp + 20dp margin),
        // so the old 270dp drifted ~17dp per row -- after a few rows down
        // the focused card scrolled off the top and the yellow highlight
        // "got lost" (his report). The row's own getTop() is exact.
        // v1.1 fix 2: scroll ONLY enough to keep the row visible. The
        // first version always put the selected row at the very top, so
        // every Down press shoved the whole list up a full row -- the
        // channels "go down as well" with each press (his report). Now
        // the list only moves when the row would leave the screen.
        gridScroll.post(new Runnable() {
            @Override public void run() {
                if (cardViews.isEmpty() || chSel < 0 || chSel >= cardViews.size()) return;
                View selCard = cardViews.get(chSel);
                View rowV = selCard.getParent() instanceof View ? (View) selCard.getParent() : null;
                if (rowV == null) return;
                int y = rowV.getTop();
                int rowH = rowV.getHeight();
                int visH = gridScroll.getHeight();
                int curY = gridScroll.getScrollY();
                int maxY = Math.max(0, gridCol.getHeight() - visH);
                if (y < curY) {
                    gridScroll.scrollTo(0, y);
                } else if (y + rowH > curY + visH) {
                    gridScroll.scrollTo(0, Math.min(y + rowH - visH, maxY));
                }
            }
        });
        // v1.1: sidebar auto-scroll. The v3.69 "no sidebar scroll" was
        // for 6 categories that all fit; there are 14 now, so the
        // selected one can sit below the fold. Scroll the sidebar so
        // the selected row stays visible (same getTop approach
        // as the grid -- no fixed per-item height).
        catScroll.post(new Runnable() {
            @Override public void run() {
                if (rowSel < 0 || rowSel >= rowViews.size()) return;
                TextView sel = rowViews.get(rowSel);
                if (sel == null) return;
                int y = sel.getTop();
                int visH = catScroll.getHeight();
                int curY = catScroll.getScrollY();
                int itemH = sel.getHeight();
                if (y < curY) {
                    catScroll.scrollTo(0, y);
                } else if (y + itemH > curY + visH) {
                    catScroll.scrollTo(0, y + itemH - visH);
                }
            }
        });
        // v3.69: no sidebar auto-scroll -- all six categories now fit, so
        // the selected one never hides. (The v3.67 auto-scroll made the
        // name hide and come back when he moved down.)
    }

    // v3.69: functional search (Morph style). Tapping the search pill opens
    // a text box; typing a name filters the grid to matches in this
    // category. Tapping it again while a search is active clears it.
    void openSearch() {
        if (searchQuery != null && searchQuery.length() > 0) {
            searchQuery = null; chSel = 0; buildChannels(); refresh(); return;
        }
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setHint("Channel name...");
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(Color.rgb(150, 155, 175));
        new android.app.AlertDialog.Builder(this)
            .setTitle("Search channels")
            .setView(input)
            .setPositiveButton("Search", new android.content.DialogInterface.OnClickListener() {
                @Override public void onClick(android.content.DialogInterface d, int w) {
                    String q = String.valueOf(input.getText()).trim();
                    if (q.length() > 0) { searchQuery = q; chSel = 0; buildChannels(); refresh(); }
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
        input.requestFocus();
    }

    @Override public void onBackPressed() {
        // v1.1: in Radio, Back from a station list goes up to the
        // sub-category list first; Back from there goes to the sidebar.
        // (Radio mode has no drill-down -- the sidebar IS the list --
        // so this branch is for the old in-guide Radio category only.)
        if (!radioMode && col == 1 && cat == RADIO_CAT && radioSub >= 0) {
            radioSub = -1;
            chSel = 0;
            buildChannels();
            refresh();
            return;
        }
        // v3.67: Back from the grid goes to the sidebar first; Back from
        // the sidebar exits the guide. (Before, Back exited straight away.)
        if (col == 1) { col = 0; refresh(); return; }
        super.onBackPressed();
    }

    // v1.1: Kids mode UP/DOWN now cycles the visible rows (Kids group
    // + its 3 leaves) via moveRow() -- the old nextKidsCat() flat-list
    // cycler is gone with the flat sidebar.

    // v1.1 fix: intercept D-pad keys BEFORE any view gets them. The
    // Activity used onKeyDown, which only fires AFTER the focused view
    // declines the key. When the sidebar grew to 20 categories (Radio
    // added 6), the catScroll ScrollView could scroll, so it ATE
    // Up/Down to scroll itself -- the sidebar moved but the category
    // never changed and the grid stayed on "All channels" (his video
    // 2026-11-29: sidebar scrolls through Sport, Series, Kids, Radio
    // while the grid sits on All channels). dispatchKeyEvent runs
    // first, so the Activity owns the D-pad and the ScrollViews never
    // see these keys. Back and text input are left alone.
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int code = e.getKeyCode();
        if (e.getAction() == KeyEvent.ACTION_DOWN
                && (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT
                || code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN)) {
            return onKeyDown(code, e);
        }
        // v1.2 fix (2026-12-11, his photo): OK must belong to the guide,
        // not to the Search pill. The pill is the only focusable view,
        // so it held the framework focus and ate every OK press as a
        // click -- pressing OK on a group header opened Search instead
        // of folding/unfolding the list. Intercept OK here, like the
        // arrows; the pill stays clickable by touch/air-mouse, and the
        // remote's Search key opens it too. Key repeats are ignored so
        // holding OK does not fold/unfold over and over.
        if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) {
            // 246 fix: 243 played on the first press, so holding OK
            // never reached the favorite toggle (his report). In the
            // grid, OK now waits: release = play, hold = favorite.
            if (col == 1 && !radioMode) {
                if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
                    favHeld = false;
                    okHandler.postDelayed(favHold, 650);
                } else if (e.getAction() == KeyEvent.ACTION_UP) {
                    okHandler.removeCallbacks(favHold);
                    if (!favHeld) playSelected();
                }
                return true;
            }
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0)
                return onKeyDown(code, e);
            return true;
        }
        if (e.getAction() == KeyEvent.ACTION_DOWN && code == KeyEvent.KEYCODE_SEARCH) {
            openSearch();
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_DPAD_LEFT) {
            // v3.68: back to the NORMAL way (his correction) -- Left in the
            // grid moves left to the previous channel; only at the leftmost
            // column does it go to the sidebar. v3.67 made Left jump to the
            // sidebar from any column, so he could not move left inside the
            // grid at all -- "it should work normal way".
            if (col == 1) {
                if (chSel % GRID_COLS == 0) col = 0;
                else chSel--;
                refresh();
            }
            return true;
        }
        if (code == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (col == 0) { col = 1; refresh(); }
            else if (chSel % GRID_COLS < GRID_COLS - 1 && chSel + 1 < shown.size()) { chSel++; refresh(); }
            return true;
        }
        if (code == KeyEvent.KEYCODE_DPAD_UP) {
            if (col == 0) { moveRow(-1); }
            else if (chSel >= GRID_COLS) chSel -= GRID_COLS;
            refresh(); return true;
        }
        if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (col == 0) { moveRow(1); }
            else if (chSel + GRID_COLS < shown.size()) chSel += GRID_COLS;
            refresh(); return true;
        }
        if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) {
            if (col == 0) {
                // v1.1: OK on a group header expands/collapses its
                // sub-list (the grid stays); OK on a leaf goes to the
                // grid. Radio mode has no groups -- every row is a leaf.
                if (!radioMode && rowSel >= 0 && rowSel < visibleRows.size() && visibleRows.get(rowSel).isGroup) {
                    Row g = visibleRows.get(rowSel);
                    expanded[g.groupId] = !expanded[g.groupId];
                    buildCats();
                    // Keep the highlight on the same group header.
                    for (int i = 0; i < visibleRows.size(); i++) {
                        if (visibleRows.get(i) == g) { rowSel = i; break; }
                    }
                    refresh(); return true;
                }
                col = 1; refresh(); return true;
            }
            playSelected(); return true;
        }
        return super.onKeyDown(code, e);
    }

    // v1.1: move the sidebar selection one visible row up/down
    // (wrapping at the ends, like the old flat category list). The
    // selected row drives cat (or radioSub in radio mode) and the grid.
    void moveRow(int dir) {
        if (visibleRows.isEmpty()) return;
        rowSel = (rowSel + dir + visibleRows.size()) % visibleRows.size();
        Row r = visibleRows.get(rowSel);
        if (radioMode) {
            radioSub = r.cat;
        } else {
            cat = r.cat;
        }
        chSel = 0;
        buildChannels();
    }

    boolean iptvConfiguredHere() {
        android.content.SharedPreferences p = getSharedPreferences("ui", MODE_PRIVATE);
        String t = p.getString("iptv_type", "");
        if ("xtream".equals(t)) return p.getString("iptv_server", "").length() > 0
            && p.getString("iptv_user", "").length() > 0 && p.getString("iptv_pass", "").length() > 0;
        if ("m3u".equals(t)) return p.getString("iptv_m3u", "").length() > 0;
        return false;
    }

    // v3.54: cached channels first (guide opens instantly), then a fresh
    // fetch in the background; the raw reply is cached on the box.
    void loadIptv() {
        if (iptvLoading) return;
        iptvLoading = true;
        new Thread(new Runnable() {
            @Override public void run() {
                android.content.SharedPreferences p = getSharedPreferences("ui", MODE_PRIVATE);
                final String type = p.getString("iptv_type", "");
                final String server = p.getString("iptv_server", "");
                final String user = p.getString("iptv_user", "");
                final String pass = p.getString("iptv_pass", "");
                final String m3u = p.getString("iptv_m3u", "");
                final ArrayList<Ch> cached = readIptvCache(type, server, user, pass);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (!cached.isEmpty()) { iptv = cached; if (cat == 0) { buildChannels(); refresh(); } }
                    }
                });
                ArrayList<Ch> fresh = new ArrayList<Ch>();
                try {
                    if ("xtream".equals(type)) {
                        String catsJson = Iptv.fetchText(Iptv.xtreamApiUrl(server, user, pass, "get_live_categories"), 10000);
                        java.util.Map<String, String> cats = Iptv.parseLiveCategories(catsJson);
                        String streamsJson = Iptv.fetchText(Iptv.xtreamApiUrl(server, user, pass, "get_live_streams"), 20000);
                        writeFile("iptv_cache.txt", streamsJson);
                        writeFile("iptv_cats.txt", catsJson);
                        for (Iptv.Chan c : Iptv.parseLiveStreams(streamsJson, cats, server, user, pass))
                            fresh.add(new Ch(c.name, c.sub, c.url, 0xFF1E3A5F, 0, Iptv.initials(c.name), 2));
                    } else {
                        String text = Iptv.fetchText(m3u, 20000);
                        writeFile("iptv_cache.txt", text);
                        for (Iptv.Chan c : Iptv.parseM3u(text))
                            fresh.add(new Ch(c.name, c.sub, c.url, 0xFF1E3A5F, 0, Iptv.initials(c.name), 2));
                    }
                } catch (Exception e) { /* keep the cached list */ }
                if (fresh.isEmpty()) fresh = cached;
                final ArrayList<Ch> done = fresh;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        iptvLoading = false; iptv = done;
                        if (cat == 0) { buildChannels(); refresh(); }
                    }
                });
            }
        }).start();
    }

    void writeFile(String name, String text) {
        try {
            java.io.FileWriter w = new java.io.FileWriter(new java.io.File(getFilesDir(), name));
            w.write(text); w.close();
        } catch (Exception e) { /* cache is best-effort */ }
    }

    String readFile(String name) {
        try {
            java.io.File f = new java.io.File(getFilesDir(), name);
            if (!f.exists()) return "";
            StringBuilder sb = new StringBuilder();
            java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(f));
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
            r.close();
            return sb.toString();
        } catch (Exception e) { return ""; }
    }

    ArrayList<Ch> readIptvCache(String type, String server, String user, String pass) {
        ArrayList<Ch> out = new ArrayList<Ch>();
        String raw = readFile("iptv_cache.txt");
        if (raw.length() == 0) return out;
        if ("xtream".equals(type)) {
            java.util.Map<String, String> cats = Iptv.parseLiveCategories(readFile("iptv_cats.txt"));
            for (Iptv.Chan c : Iptv.parseLiveStreams(raw, cats, server, user, pass))
                out.add(new Ch(c.name, c.sub, c.url, 0xFF1E3A5F, 0, Iptv.initials(c.name), 2));
        } else {
            for (Iptv.Chan c : Iptv.parseM3u(raw))
                out.add(new Ch(c.name, c.sub, c.url, 0xFF1E3A5F, 0, Iptv.initials(c.name), 2));
        }
        return out;
    }

    void playSelected() {
        if (shown.isEmpty()) return;
        Ch c = shown.get(chSel);
        if (c.kind == 9) {
            // v1.1: a radio sub-category card -- OK opens it, showing
            // its stations. The index travels on the card itself, so a
            // search filter cannot shift it.
            int sub = c.subCat;
            if (sub >= 0 && sub < RADIO_SUBS.length) radioSub = sub;
            chSel = 0;
            buildChannels();
            refresh();
            return;
        }
        if (c.kind == 3) {
            Toast.makeText(this, "Add your provider in Settings > My IPTV", Toast.LENGTH_SHORT).show();
            return;
        }
        if (c.kind == 6) {
            // v4.52: Cemba's own WebView is the default again (it has the
            // red-circle mouse and Back returns to Cemba). But if the box
            // has no WebView provider at all, the built-in view cannot
            // work -- open the site in an external browser instead.
            // If the WebView exists but is too old to render the site,
            // WebViewActivity itself detects the failure and redirects
            // out (see its onConsoleMessage).
            boolean hasWebView = false;
            try {
                hasWebView = android.webkit.WebView.getCurrentWebViewPackage() != null;
            } catch (Exception e) { hasWebView = false; }
            if (!hasWebView) {
                // No WebView at all: open the Cartoony app itself; if it
                // is not installed, fall back to the browser chooser.
                try {
                    Intent i = getPackageManager().getLaunchIntentForPackage("tv.ufogrendizer.twa");
                    if (i != null) { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); }
                    else {
                        Intent b = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(c.url));
                        b.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(b);
                    }
                } catch (Exception e) {
                    Toast.makeText(this, "No browser found for this link", Toast.LENGTH_SHORT).show();
                }
            } else {
                Intent i = new Intent(this, WebViewActivity.class);
                i.putExtra("url", c.url);
                i.putExtra("name", c.name);
                startActivity(i);
            }
        } else if (c.kind == 5) {
            // v4.38: a series title opens its season list.
            String series = c.series != null ? c.series : "choufli";
            Intent i = new Intent(this, SeasonListActivity.class);
            i.putExtra("series", series);
            i.putExtra("title", c.name);
            startActivity(i);
        } else if (c.kind == 4) {
            // v4.36: a series season opens the Cemba episode list.
            // v4.37: the series key travels too (choufli / khottab); the
            // season is the last 4 chars for Choufli Hal (the year) and
            // the last 2 chars for El Khottab ("S1" / "S2").
            String series = c.series != null ? c.series : "choufli";
            String season;
            if ("khottab".equals(series)) season = c.name.length() >= 2 ? c.name.substring(c.name.length() - 2) : "";
            else season = c.name.length() >= 4 ? c.name.substring(c.name.length() - 4) : "";
            Intent i = new Intent(this, EpisodeListActivity.class);
            i.putExtra("series", series);
            i.putExtra("season", season);
            i.putExtra("title", c.name);
            startActivity(i);
        } else if (c.kind == 0 || c.kind == 8) {
            // v1.2: Podcasts row in Watching -- remember the YouTube
            // podcasts he opens, newest first (max 8, deduped).
            if (c.kind == 8) recordPodcast(c.url);
            // v4.44: Kids profile opens YouTube in the official app;
            // Family keeps Cobalt. Kind 8 (podcast) opens the channel
            // page the same way -- the user picks an episode there.
            if (kidsMode()) {
                if (!openYouTube(c.url)) Toast.makeText(this, "YouTube is not installed", Toast.LENGTH_SHORT).show();
            } else if (!tryCobalt(c.url)) Toast.makeText(this, "TizenTube Cobalt not installed", Toast.LENGTH_SHORT).show();
        } else if (c.kind == 7) {
            // v1.1: Radio -- audio stream in PlayerActivity. The "radio"
            // flag keeps the station name on screen (audio has no video,
            // so a black screen alone would say nothing) and OK pauses.
            // v1.1 fix: ALWAYS send a desktop browser User-Agent for
            // radio. Android's MediaPlayer cannot read Shoutcast/Icecast
            // streams that answer "ICY 200 OK" instead of "HTTP 200 OK"
            // -- it errors out ("Stream unavailable"). With a browser UA
            // the server answers proper HTTP and the same stream plays.
            // That is why many stations failed on the box even though the
            // streams themselves are live (verified by curl).
            Intent i = new Intent(this, PlayerActivity.class);
            i.putExtra("url", c.url);
            i.putExtra("name", c.name);
            i.putExtra("radio", true);
            i.putExtra("ua", c.ua != null ? c.ua : DESK_UA);
            i.putExtra("color", c.color);
            i.putExtra("init", c.init);
            if (c.alt != null) i.putExtra("alt", c.alt);
            // v1.2 (2026-12-11, his ask): background radio -- hand the
            // service this category's stations so Prev/Next on the Now
            // Playing bar can switch, and mark this as a fresh pick so
            // the radio screen starts it (leaving the screen then keeps
            // it playing; see RadioService).
            Ch[] stations = radioSubStations(radioSub < 0 ? 0 : radioSub);
            int idx = -1;
            for (int s = 0; s < stations.length; s++)
                if (stations[s].url != null && stations[s].url.equals(c.url)) { idx = s; break; }
            if (idx < 0) { stations = new Ch[] { c }; idx = 0; }
            RadioService.pendingList = stations;
            RadioService.pendingIndex = idx;
            i.putExtra("play", true);
            startActivity(i);
        } else {
            Intent i = new Intent(this, PlayerActivity.class);
            i.putExtra("url", c.url);
            i.putExtra("name", c.name);
            if (c.ua != null) i.putExtra("ua", c.ua);
            // 278 audit P0: alt fallback links were dropped for TV,
            // only radio got them -- beIN/Hiwar retry never ran.
            if (c.alt != null) i.putExtra("alt", c.alt);
            // 299 resolver: official-player entry ("<name> - Official",
            // kind 6) travels as the LAST fallback -- PlayerActivity
            // tries cached/primary/alts first, WebView official last.
            String web = null;
            for (Ch o : shown)
                if (o.kind == 6 && o.name != null && o.name.equals(c.name + " - Official")) web = o.url;
            if (web == null) for (Ch o : L("YT", YT))
                if (o.kind == 6 && o.name != null && o.name.equals(c.name + " - Official")) web = o.url;
            if (web != null) i.putExtra("web", web);
            startActivity(i);
        }
    }

    // v4.44: open a YouTube URL in the official YouTube app (Kids
    // profile). TV build first, then the phone build.
    // v4.55: NO raw (no-package) fallback. A plain ACTION_VIEW for a
    // youtube.com URL falls through to the browser (Google) when the
    // YouTube app rejects it -- that is the "opens Google" bug. If the
    // YouTube app cannot open it, report it instead of opening Google.
    boolean openYouTube(String url) {
        String[] pkgs = { "com.google.android.youtube.tv", "com.google.android.youtube" };
        for (String pk : pkgs) {
            try {
                Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                i.setPackage(pk);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
                return true;
            } catch (Exception e) { /* try next */ }
        }
        return false;
    }

    // v1.1 fix (his report 2026-11-29: tapping a Conan movie opens
    // YouTube home instead of the movie): do NOT convert a watch URL
    // to the youtube.com/tv#/watch?v= form. The video ID lives after
    // the "#" fragment there, and Cobalt does not route it -- it lands
    // on the TV home page with recommended videos instead of playing
    // the video. The plain watch URL (ID in the query string) is passed
    // through unchanged, like every other URL Cobalt opens (channels,
    // search, live) -- those all work. Cobalt is a TV client, so it
    // serves the TV watch page for a plain watch URL.
    static String cobaltTvUrl(String url) {
        return url;
    }

    // v4.57: REVERTED the v4.56 always-CLEAR_TASK. CLEAR_TASK makes
    // Cobalt open to its home page (random videos) instead of the
    // /live channel -- the v4.44 note warned exactly this ("if a video
    // opens to Cobalt home, revert the flag", same failure as v4.37).
    // v1.1: CLEAR_TASK is gone for watch URLs too. It now breaks
    // episodes the same way (his report: Conan / Kids Series opens
    // YouTube home instead of the episode). Plain launch opens the
    // video right; Back walks YouTube as before.
    // v1.1: Back from a YouTube live channel should return to the
    // Live TV list in one press, not walk through Cobalt's screens.
    // Cobalt owns its own Back button, so Cemba cannot force it --
    // the only lever is the launch. NO_HISTORY finishes Cobalt's
    // MainActivity as soon as the user leaves it, so Back in the
    // player has no Cobalt screen to go back to and exits to Cemba.
    // CANDIDATE (Dec 4, 2026): resolving the /live URL to a video ID
    // was the first idea, but it does not work -- YouTube loads the
    // live video ID dynamically (the /live page HTML only carries
    // other videos, no redirect, oEmbed returns Not Found), so there
    // is no watch URL to open. If Back still walks YouTube on the
    // box, or a /live channel stops opening, revert this flag.
    boolean tryCobalt(String url) {
        String[] pkgs = { "io.gh.reisxd.tizentube.cobalt", "io.gh.reisxd.tizentube.cobalt.ab" };
        String tv = cobaltTvUrl(url);
        String open = tv != null ? tv : url;
        for (String pk : pkgs) {
            try {
                Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(open));
                i.setComponent(new ComponentName(pk, "dev.cobalt.app.MainActivity"));
                i.putExtra("url", open);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_HISTORY);
                startActivity(i);
                return true;
            } catch (Exception e) { /* try next */ }
        }
        return false;
    }
}

