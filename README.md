# Cemba Home

An Android TV launcher made for the living-room TV box. One home for live
TV, radio, movies, apps and the kids — built to work with a remote, not a
touchscreen.

Current version: **1.2 (code 304)**

## Install

Download `CembaHome.apk` from the
[latest release](https://github.com/bacem88-source/Cemba_home/releases/latest)
and install it on the box. To update, use **Settings > Check for updates**
inside Cemba Home — if it shows nothing right after a new release, wait a
few minutes and check again (the download link takes a moment to catch up).

Works on the Xiaomi TV Box S (Android TV 14), the N5 Max (Android 9) and
the X96mini (Android 7). Minimum Android 7.0.

## What is inside

- **Home** — Now Playing, Matches today, Top picks for you, weather and
  clock widgets, and your apps.
- **Live TV** — Tunisian, Arabic, French and English live channels in a
  grouped sidebar (Podcasts, All channels, YouTube live, Kids).
- **Radio** — Tunisian, Arabic, French, Canadian, US and world stations.
  Radio keeps playing in the background and shows in the Now Playing
  bar — Pause, Prev and Next work from there.
- **Watching** — Continue watching and Top picks from the box's apps,
  plus movies and series with TMDB details. A **Podcasts** row under
  Continue watching shows the YouTube podcasts you opened most
  recently — tap one to open it again.
- **Apps** — every installed app, with hide and lock.
- **Theme** — light and dark themes, team themes, wallpapers.
- **Kids profile** — its own apps, games, calendar and stories, a timer
  that pulls Jannah home at time-up, and an app blocker that keeps
  non-Kids apps out.
- **Sleep timer** — Settings > Sleep timer: 30, 60 or 90 minutes, then
  playback stops and a good-night screen comes up. It cannot cut the
  power (the box blocks that), so the TV and box fall asleep on their
  own screen-off timer after that.
- **Box Care** — storage and RAM, under Settings > Box.

YouTube channels open in TizenTube Cobalt; free streams play in the
built-in player.

## Version history

- 304: Misk voice in both TV-lite games (Instinct seq720, 6 files embedded MP3 64k: fighting win/sleep lines, hit + special cues; dancing line, combo cue, sleep line) + synth fight-music loop in عرك حوم (dancing keeps its synth backing track). TV-lite kept.

- 303: Misk hands move in both TV-lite games (Cemb@ layers, approved preview): fighting punch arm is a separate thrust layer (scale/rotate/offset around pivot, idle hand sway), dancing arms alternate 26/0 and 0/-26 with the beat. Same Misk sprite, TV-lite sizes.

- 302: Misk player in both TV-lite games (11th fighter in عرك حوم, 4th dancer; gold bow, pink glasses, diaper sprite from Bacem preview, checker background cut to transparent).
- 301: both games TV-lite (Antigravity v19 fighting 7.3MB->1.4MB, dancing 751KB->422KB) for TV/Android box; Misk player pending sprite (not in files/Pachat replies yet).

- 300: Live TV YouTube channels move to end of list (stable order, direct first); Attessia + El Hiwar no YouTube fallback, white Cookies screen replaced by Temporarily unavailable + Retry (OK retries). Working channels untouched, OK interception preserved.
- 299: full Live TV resolver -- tries cached working link, primary, then alts (7s fast timeout each, auto next on error/stall), official WebView player last; working link cached per channel. Style unchanged, OK interception preserved.
- 298: official-player entries beside the working ones (both together) for El Hiwar Ettounsi (official site, WebView, ads; direct omxx entry kept) and Attessia TV (official YouTube live page, WebView, ads); beIN Sports Xtra English fallback links + beIN Sports Xtra en Español in Sport.
- 297: 24 new verified free channels in right categories (Jawhara FM TV, 2M Maroc, TV2 Algeria, Nile/Jordan Drama, Rotana Classic, Zee Aflam, Watan, Lana, LBC, Al-Manar, Prime Syria, Jordan TV/Comedy/Kitchen/Songs, One TV Lebanon, Rotana Clip, Falastini, Al Ghad, Palestine Al Yawm, Aghapy, Coptic, Charity) + Carthage+ YouTube candidate; Watania 1/2 fallback links. Style unchanged.
- 296: عرك حوم v18 gestures, face motion, screams, special move per character (on v17 moving hands).
- 295: عرك حوم v17 moving hands (punch-pose sprite per fighter, one pair only, Mahrous claw extends).
- 294: games Back twice exits to chooser (root exit never fired on box); clear how-to-play hint both games.
- 293: WebView Menu/Info game-only guard, path .. block; remote channel feed (channels.json in repo root, cached, built-in fallback) so dead streams can be replaced without an APK; Kids Games panel split out of MainActivity (KidsGamesPanel.java).
- 292: audit fixes -- game WebView (Back/Menu/Info UP consumed, no repeat flood, 40ms synthetic tap, off-thread game load, asset/file allowlist, pause/resume timers, clean destroy, per-game hint), ArtProvider not exported + executor, updater sha256 pin, radio screen callback instead of polling. PIN unchanged. New Dancing logo (our 3 characters, picture-only).
- 291: Back goes one step inside both games (launcher forwards Back as Escape; root screen exits via #cemba-exit), Menu = special; 3ark 7ouwem v16 (hands as drawn, no added/stretched hand), Dancing v10 + root-exit.
- 290: Dancing rhythm v10 TV-remote replacement (Instinct; starts in old Android WebView, D-pad/OK passed in Android 6 emulator; physical box test owed) + 3ark 7ouwem v14 from 289; rhythm v9 kept recoverable.
- 289: 3ark 7ouwem v14 — one moving hand (no stick/double hands), special on remote (Down+OK or double-OK, not Back), HP/SPECIAL bars in TV-safe area with arena bar and on-screen controls; v13 kept recoverable.
- 288: Dancing rhythm game v9 (Bluey face removed, text box fixed) in the Dancing card; v2 kept recoverable.
- 287: Dancing rhythm game v2 embedded; both games in Kids Games.
- 286: 3ark 7ouwem v13 remote OK fix.
- 285: Kids Games tab: 9 old Android games removed; picture-only cards for our own games — عرك حوم (3ark 7ouwem, all 10 players, embedded full-screen, remote/keyboard/gamepad) and Dancing game picture (coming soon).
- 284: Christmas theme v2 — 4 new bright pictures (village, living room, blue winter, Santa sleigh), rolling slideshow.
- 283: Wi-Fi icon green when connected (recomputed on resume/tick, ethernet too), Bluetooth headline clears on blur.
- **1.2 (code 282)** — External v281 audit patch applied (updater
  UpdateProvider, PowerService signature permission, performance and
  cleanup fixes) without PIN hashing; plaintext app PIN kept.

- **1.2 (code 281)** — Radio (66/67) and podcast (15/15) logos;
  performance quick wins (Img cache, DynBg visibility, sleep timer
  main process, CembaDream, Matches executor); updater 416 retry
  and RadioService catch fallback.

- **1.2 (code 280)** — Logos for 35 TV channels; updater part-file
  bound to URL + seekable installer FD + install permission check;
  beIN desktop UA, 12s timeout, error codes; radio loading timeout,
  Iptv disconnect, bedtime validation.

- **1.2 (code 279)** — Audit P1 fixes: sleep timer reset for
  second timer, RedirectActivity https YouTube guard, ArtProvider
  streams closed in finally, Kids daily limit checked even with
  bad bedtime, update download https only with correct query
  separator, WebView user agent cached on UI thread.

- **1.2 (code 278)** — Audit P0 fixes: TV alt fallback links now
  passed to player (beIN/Hiwar retry works), sleep timer fire()
  reachable, radio multi-link fallback split per line.

- **1.2 (code 277)** — Drama Live logo on missing tile; beIN and
  El Hiwar many direct links, player keeps trying (8s per link,
  list looped twice). No YouTube fallback for El Hiwar.

- **1.2 (code 276)** — Stadium background on the Matches page;
  Tunisian Ligue 1 section always first, with a no-match line.

- **1.2 (code 275)** — YouTube Kids logo tile first in Kids
  Your apps (placeholder tap-to-install when missing).

- **1.2 (code 274)** — Our YouTube Kids in Kids profile:
  placeholder tap-to-install when missing, opens it when
  installed; Kids blocker allows it.

- **1.2 (code 273)** — Matches widget: new stadium background,
  rotates matches every 5 seconds (Tunisian league first),
  shows where to watch; tap a match in the list to play it on
  Watania / beIN / Drama Live.

- **1.2 (code 272)** — Bluey cards: English, Francais, Arabic
  only.

- **1.2 (code 271)** — Bluey cards in Kids Series with poster
  picture: English, Francais, Deutsch, Espanol, Italiano
  official YouTube live.

- **1.2 (code 270)** — Drama Live pinned in Your apps; grey
  tile with Downloader code 9397034 when not installed.

- **1.2 (code 269)** — Libya list in Live TV: Libya Al
  Wataniya, Al Masar TV, Wasat TV, Tanasuh TV.

- **1.2 (code 268)** — Update download runs in a background
  service, so it survives the home screen restarting and opens
  the installer itself. YouTube live keeps the YouTube channel
  links; the Tunisia list keeps the direct links.

- **1.2 (code 267)** — Attessia TV, Hannibal TV and Telvza TV
  play direct inside Cemba like El Hiwar Ettounsi; Tunisna TV
  added.

- **1.2 (code 266)** — Update check asks several mirrors so
  it finds a new version on the first try (no more 11 tries),
  the download popup cannot vanish mid-download, and the
  download retries until it finishes or you cancel.

- **1.2 (code 265)** — Sport is first under All channels,
  before Tunisia.

- **1.2 (code 264)** — A stopped update download stays on
  screen with a Retry button (resumes from the partial file),
  even after the home screen restarts. El Hiwar Ettounsi now
  plays direct inside Cemba instead of via YouTube.

- **1.2 (code 263)** — Update download resumes from where it
  stopped instead of starting over, and the screen stays awake
  while downloading.

- **1.2 (code 262)** — Series cards show the real poster
  (Choufli Hal, El Khottab Al Bab, Bab Al Hara, Maraya).

- **1.2 (code 261)** — Updater fixed: Check for updates keeps
  retrying in the same popup until it finds the update, and the
  download shows progress and retries by itself instead of
  failing silently.

- **1.2 (code 260)** — Country lists like Tunisia, in both
  Live TV and Radio: Algeria, Morocco, Egypt, Syria, Lebanon.
  Lebanese radio starts with Fairuz (songs all day).

- **1.2 (code 259)** — beIN Sports 2-9 main feeds on the
  1080p30 variant, dead backup links replaced; player now
  tries the next link if a channel has not started in
  12 seconds (a stalled feed used to load forever).

- **1.2 (code 258)** — beIN Sports 5 main source swapped to
  the 1080p30 variant (the old 720p50 feed loaded forever on
  some Xiaomi boxes; its backup was dead). Old feed is now
  the fallback.

- **1.2 (code 257)** — KidsTube tile back, first in Kids
  Continue watching, opens YouTube 2 (repackaged Cobalt
  v1.0.8 armeabi-v7a, Jannah's account); allowed in Kids
  blocker/timer.

- **1.2 (code 256)** — Pinned apps always in Your apps
  (TizenTube, NETFLY, MovieBoxTV, YTV Plus+, Al Ostora TV,
  Egybest, Tubi; no ESPRO). Missing app tile shows its
  Downloader code / search name; click opens Downloader
  directly (Tubi opens Play Store). Pinned tiles move with
  long-press like other apps; Menu in move mode deletes one.
  Star Tunis added to Live TV Tunisian (Viloud web player).

- **1.2 (code 255)** — KidsTube tile removed (no second Cobalt
  copy exists; 254 design was wrong).

- **1.2 (code 254)** — KidsTube card first in Kids Continue
  watching: opens Jannah's own Cobalt copy; if not installed,
  opens Downloader directly on the Cobalt download code.
  Esperance theme completed to 4 pictures.

- **1.2 (code 253)** — Continue watching duplicates collapsed by
  title; static YouTube history card removed (recorded videos
  one by one instead); brighter Watching background. Sunshine
  and Peach themes completed to 4 pictures.

- **1.2 (code 252)** — Watching background picture back (lighter
  veil, wallpaper refreshed on open). Continue watching lists
  YouTube videos opened from Cemba one by one, newest first.
  Arabic tab removed; Top picks now from all apps, Netfly and
  MovieBox first. Every theme rolls 4 pictures (IT, colours,
  teams, mosques, cartoons got 3 new each). Performance: bg
  decode 1280, oversized pictures compressed (-3 MB).

- **1.2 (code 251)** — Continue watching: YouTube history videos
  one by one, in order, none collapsed, up to 50.

- **1.2 (code 250)** — Arabic tab cards open their own app
  (Netfly/MovieBox), never YouTube trailers.

- **1.2 (code 249)** — Mosaique FM Studio, IFM Live, Diwan FM
  Live last in Tunisian radio. Watching: Top picks uses more
  Netfly + MovieBox (MovieBox was excluded), Arabic tab shows
  Netfly Arabic-script cards first then TMDB Arabic, TMDB card
  click opens Netfly.

- **1.2 (code 248)** — Radio sidebar fixed: "Live radio
  streaming" removed there too (247 shifted every row by one).
  IFM Live / Diwan FM Live (YouTube icon) and Mosaique FM Studio
  are in Tunisian.

- **1.2 (code 247)** — Live radio streaming merged into Tunisian:
  IFM Live and Diwan FM Live (YouTube logo) and Mosaique FM Studio
  now sit at the top of the Tunisian radio list.

- **1.2 (code 246)** — Hold OK to favorite fixed: in the channel
  grid OK now waits — release plays, holding toggles the favorite
  (before, the first press played immediately so hold never fired).

- **1.2 (code 245)** — Live TV opens with focus on the category
  list, not on the first channel.

- **1.2 (code 244)** — Player keeps retrying different links:
  channels carry several backup streams (beIN 1–9, Bloomberg,
  Sky News Arabia, DW) and the player tries each before giving
  up. New Live TV categories like Morph, organized under All
  channels: Religious (Iqraa, Iqraa Quran, Quran TV), Business
  (Bloomberg, Sky News Arabia), Education (DW, Euronews EN/FR).

- **1.2 (code 243)** — Dead-code cleanup (Ponytail audit,
  ~165 lines). Live TV: groups start closed (sub-list opens on
  click), order All channels > Favorites > Podcasts > rest;
  Favorites added (hold OK on a channel); "News — free" is now
  "News"; beIN Sports 2–9 + Arryadia added. Radio: new Quran
  category (Mishary, Abdulbasit, Sudais, Kuwait, Nablus,
  Zitouna); IFM stream verified back. Watching News grouped
  by source (Mosaique / CBC / Radio-Canada). Watching Arabic:
  IMDb-style cards (picture, ★ rating, year, description),
  no click. Downloader code **2395322** installs latest 1.2.
- **1.2 (code 242)** — Kids apps choice wins over the Family
  hide: apps added in Settings > Kids apps (YouTube, Cartoony)
  now appear in the Kids profile even if hidden in Family.
- **1.2 (code 241)** — Now Playing dancing bars, frame and
  caption follow the theme colour (frame was always red);
  Weather city field text is dark on white (was white on white,
  invisible). Podcasts row removed from Watching (it opened the
  channel page, not the exact episode); podcasts stay in Live TV.
- **1.2 (code 240)** — YT Music in the Play-from list opens the
  ReVanced YouTube Music build when installed (official app
  otherwise); the widget detects its songs too. Themes are
  grouped by category (Teams, Mosques, Holidays, Kids, Colours),
  A-Z inside each. New joyful themes Rainbow, Bubble Gum, Peach,
  Mint, plus an IT theme, each with its own picture.
- **1.2 (code 239)** — Now Playing source icon actually shows
  (it was painted before the button joined the bar and got
  dropped); Weather city field takes typing with the remote.
- **1.2 (code 238)** — Automatic weather city from the box's own
  Wi-Fi position (asks location permission once), internet guess
  only as backup; Settings > Weather city to set it by hand.
- **1.2 (code 237)** — SmartTube back in the Now Playing
  "Play from" list, named SmartTube: Radio, SmartTube,
  YT Music and Spotify.
- **1.2 (code 236)** — YouTube removed from the Now Playing
  "Play from" list: Radio, YT Music and Spotify only.
- **1.2 (code 235)** — Now Playing detects YouTube Music (and the
  official YouTube app), and long-pressing the widget switches
  between Radio and YouTube by hand.
- **1.2 (code 234)** — Weather per city: the box finds its city from
  its internet connection, so weather, sunrise/sunset and the clock
  follow where the box is instead of always showing Kitchener. Also
  fixes the selected tab's text going invisible (yellow on yellow).
- **1.2 (code 233)** — Now Playing defaults to Radio: at rest the bar
  reads "Radio - tap to start", the button says Radio, and tapping
  the bar opens the Radio tab. SmartTube only takes the bar when it
  is really playing.
- **1.2 (code 232)** — Now Playing background: while something plays,
  the bar comes alive behind the title — Moving bars (default),
  Colour glow, or Blurred picture. Pick the style in Widgets settings
  (Now Playing background row); paused or stopped, the bar is plain
  again.
- **1.2 (code 231)** — Radio is Family only: the Radio tab no longer
  shows in the Kids profile, and switching to Kids stops the radio if
  it was playing.
- **1.2 (code 230)** — Three fixes: while the radio plays it owns the
  Now Playing bar (SmartTube can no longer overwrite it); Live TV
  opens on Podcasts at the top of the list again; the Podcasts row in
  Watching saves the moment you open a podcast and refreshes as soon
  as you come back Home.
- **1.2 (code 224)** — My List inside Live TV: hold OK to pin a channel,
  gold star on pinned channels, Family only. Wi-Fi and Bluetooth icons
  now read right: Wi-Fi is green when actually connected, Bluetooth is
  blue only when a speaker or headphones are connected.
- **1.2 (code 229)** — Live TV fix: OK on a group header folds/unfolds
  the list again. The Search pill was eating the OK press, so it
  opened Search instead.
- **1.2 (code 228)** — Background radio: the radio keeps playing when
  you leave the player screen and shows in the Now Playing bar
  ("Radio - station"). Pause works from the bar, Prev/Next switch
  stations, and tapping the bar goes back to the radio screen.
- **1.2 (code 227)** — Podcasts row in Watching: the YouTube podcasts
  you opened from Live TV, newest first, short show name on the card.
  Tap one to open it again in YouTube.
- **1.2 (code 226)** — My List removed: Live TV is back to how it was
  before the list (no pinning, OK plays straight away). Check for
  updates moved to the end of the Settings list.
- **1.2 (code 225)** — Sleep timer in Settings: 30, 60 or 90 minutes,
  then playback stops and a good-night screen comes up.
- **1.1 (codes 218–222)** — Grouped Live TV sidebar, Radio as its own
  tab, Kids app blocker, small Wi-Fi and Bluetooth logo pills, Apps pill
  back with the navigation tabs.
- **1.0** — First production release.

## Source

The full source is in this repository. Each release also carries a source
ZIP on Google Drive (see the release notes). Built with Android SDK 34,
minSdk 24.
