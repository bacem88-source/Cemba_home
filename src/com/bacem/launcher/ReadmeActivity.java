package com.bacem.launcher;

import android.app.Activity;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** v4.55: the in-app Read me. A scrollable help page opened from
 *  Settings > Read me. It explains every part of Cemba Home in plain
 *  words: widgets, background music, home tabs, Live TV, profiles,
 *  themes and wallpaper, Kids, and Settings. Text is one big ASCII
 *  string (the build compiles US-ASCII) with blank lines between
 *  sections; the ScrollView makes it remote-friendly (Up/Down scroll,
 *  Back exits). */
public class ReadmeActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFF141414);
        TextView tv = new TextView(this);
        tv.setTextColor(0xFFFFFFFF);
        tv.setTextSize(18);
        tv.setPadding(48, 32, 48, 32);
        tv.setText(readmeText());
        sv.addView(tv);
        setContentView(sv);
    }

    static String readmeText() {
        StringBuilder s = new StringBuilder();
        s.append("CEMBA HOME - READ ME\n\n");
        s.append("WIDGETS\n");
        s.append("The home screen has widgets you can move, resize or hide (Settings > Widgets):\n");
        s.append("- Weather - today's weather and the forecast.\n");
        s.append("- Sun - sunrise and sunset times.\n");
        s.append("- Box Care - the box's storage and memory.\n");
        s.append("- Now Playing - what is playing right now, with its title. The YouTube button opens SmartTube so the music keeps playing in the background.\n");
        s.append("- Timer - the Kids timer, how much time is left today.\n");
        s.append("- Clock - the time and date.\n\n");
        s.append("BACKGROUND MUSIC\n");
        s.append("Music can keep playing while you use other apps:\n");
        s.append("- SmartTube - for background music. The Now Playing widget's YouTube button opens SmartTube, and SmartTube keeps playing in a small picture-in-picture window. (In SmartTube: Settings > General > Background playback > Picture in picture, turn it on.)\n");
        s.append("- TizenTube Cobalt - for YouTube videos. In the Family profile, YouTube always means TizenTube Cobalt.\n");
        s.append("- YouTube Music - for songs from YouTube. Open it from the Music row.\n\n");
        s.append("HOME TABS\n");
        s.append("The home screen has tabs:\n");
        s.append("- Movies - Top picks and new films.\n");
        s.append("- Series - Continue watching and series.\n");
        s.append("- Music - songs from your apps.\n");
        s.append("- Kids - YouTube Kids and kids shows.\n");
        s.append("- News - CBC, Radio-Canada and Mosaique FM.\n\n");
        s.append("LIVE TV\n");
        s.append("The Live TV guide has all the channels, in categories: All channels, Tunisia, News, Arabic, Sport, YouTube live, World, Series, Documentary, Movies, Kids Movies, Kids Series, Kids.\n");
        s.append("- Tunisia - Watania 1 and 2, El Hiwar Ettounsi, Attessia TV, Nessma, Hannibal TV, Zitouna TV, Telvza TV.\n");
        s.append("- Sport - beIN Sports 1 first, then the free sport channels.\n");
        s.append("- News - Al Jazeera, France 24, Al Arabiya, Sky News Arabia and more, free.\n");
        s.append("Tap a channel to watch it. YouTube channels open in TizenTube Cobalt (Family) or the official YouTube app (Kids).\n\n");
        s.append("PROFILES\n");
        s.append("There are two profiles:\n");
        s.append("- Family - everything, all apps and all channels.\n");
        s.append("- Kids - only the apps and shows allowed for Jannah.\n");
        s.append("Tap the profile picture to switch. Going from Kids back to Family asks for the PIN. Long-press the profile picture to set a photo for that profile - Family and Kids each keep their own photo.\n\n");
        s.append("THEMES AND WALLPAPER\n");
        s.append("Themes change the colours and the background of the home screen (Theme tab):\n");
        s.append("- Football - Esperance, Club Africain, Olympique de Beja, Arsenal, Paris Saint-Germain, Real Madrid, FC Barcelona. A team theme also sets its own background.\n");
        s.append("- Mosque and holidays - Night Mosque, Sunset Mosque, Blue Night Mosque, Desert Mosque, Eid, Ramadan, Mouled, Christmas, Halloween, Eid al-Adha, Islamic New Year, Ashura, Hajj, New Year.\n");
        s.append("- Kids - Kids, Pokemon, Detective Conan, SpongeBob, PAW Patrol.\n");
        s.append("- Colours - Gold, Classic, Ocean, Midnight, Crimson, Emerald, Sunset, Violet, Sport, Forest, Royal, Coral, Vice Sunset, Sky, Rose.\n");
        s.append("Wallpaper (Settings > Wallpaper) cycles the background pictures: Photos, Cinema, Sunset, Emerald, Night City, Graphite, Crimson. Picking a team theme shows that team's background instead.\n\n");
        s.append("KIDS\n");
        s.append("The Kids profile is Jannah's space:\n");
        s.append("- Only the apps you allow (Settings > Kids > Kids apps).\n");
        s.append("- Daily limit and bedtime (Settings > Kids). When time is up, the timer pulls YouTube and the apps closed and shows the Time's up screen.\n");
        s.append("- Calendar - Jannah's week, school holidays and PD days from L'Harmonie, and her birthday on December 29. Tap a day (with the PIN) to change it or add an event with a picture.\n");
        s.append("- Kids Series opens Cemba's own viewer for cartoons (Detective Conan, Smurfs, Pokemon).\n");
        s.append("- In Kids, YouTube opens in the official YouTube app, not TizenTube.\n\n");
        s.append("SETTINGS\n");
        s.append("- Check for updates - tap to check GitHub for a newer Cemba Home.\n");
        s.append("- Language - English, French, Arabic.\n");
        s.append("- Wallpaper - change the background pictures.\n");
        s.append("- Widgets - move, resize or hide the home widgets.\n");
        s.append("- Tabs - choose which home tabs to show.\n");
        s.append("- Provider - your IPTV provider (server, username, password or playlist link). The password goes straight into the box.\n");
        s.append("- Kids YouTube switch - the Bridge turns off in Kids and on in Family.\n");
        s.append("- Time-up app blocker - allow \"Display over other apps\" so the timer can close apps when time is up.\n");
        s.append("- App PIN - the 4-digit PIN that locks apps and Kids mode.\n");
        s.append("- Backup setup / Restore setup - save and bring back your Cemba settings.\n");
        s.append("- Box Settings - the box's own system settings. Play Store - get and update apps.\n");
        return s.toString();
    }
}
