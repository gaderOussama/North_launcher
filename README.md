# North

A calm, monochrome home screen for Android. A big monospace clock, a short list of the apps that matter, and an alphabet on the edge for everything else.

<p align="center">
  <img src="docs/screenshots/home.png" width="23%" alt="Home screen: date, clock, weather, battery and favourites" />
  <img src="docs/screenshots/search.png" width="23%" alt="App list filtered by search" />
  <img src="docs/screenshots/settings-fonts.png" width="23%" alt="Settings: clock font previews" />
  <img src="docs/screenshots/home-space-mono.png" width="23%" alt="Home screen with the Space Mono clock font" />
</p>

## Why I made it

I turned my Redmi 10 into a quieter phone. I removed the feeds and the stores I kept opening on autopilot, set up a DNS blocklist, and looked for a home screen to match.

Niagara Launcher came closest: a vertical list instead of a grid of icons, and an alphabet you slide along. I still wanted things it doesn't give me:

- **Monochrome by default.** Every icon is grayscale, so colour stops pulling at my eyes.
- **A clock I chose.** The clock and the text each have their own font, picked from monospace and grotesk faces.
- **Nothing to sign up for.** No account, no ads, no analytics, no tracking.
- **My own code.** I can read all of it and change any of it.

So I built North. It is a full launcher, meant to be used every day as the phone's home screen.

## What it does

| | |
|---|---|
| **Home** | Date, time, weather and battery in your clock font, with a thin rule on the left. Tap the date to open the calendar and the time to open alarms. |
| **Favourites** | Up to 10 pinned apps, each with an optional notification preview line. Long-press one to move it, unpin it or open its app info. |
| **Wave alphabet** | Slide a finger down the right edge. The letters swell around your finger and a panel shows that letter's apps. Lift on one to open it. |
| **App list** | Swipe up or tap **All →**. Search as you type (the Enter key opens the first match), jump with the alphabet, pull down to close. |
| **Long-press menu** | Pin to home, Hide, App info and Uninstall. |
| **Settings** | Long-press empty space on home. Clock font, text font, 24 h, weather, battery, notification previews, city search, your wallpaper with a dark tint or a built-in starfield, icon style (mono, colour or none), and hidden apps. |
| **Gestures** | Swipe up for the app list, swipe down for notifications. Back and Home always bring you to the home screen. |

**Fonts:** IBM Plex Mono, JetBrains Mono, Space Mono, Geist Mono, Geist, Inter and the system font. Each one is previewed live in Settings.

## How it was built

**Stack:** Kotlin 2.0 and Jetpack Compose (Material 3 for the dark colour scheme only), Android Gradle Plugin 8.7, minSdk 26, targetSdk 35. There are no third-party runtime libraries beyond AndroidX.

| Piece | How |
|---|---|
| App list | `LauncherApps` reads launchable activities for every user profile and listens for installs and removals. A burst of package events collapses into one reload, and only the newest reload can publish its result. |
| Icons | Built once at 40 dp and drawn through a grayscale colour matrix inside a dark tile. |
| Sorting | Apps are grouped by first letter (accents stripped, `#` last), then sorted with a locale-aware `Collator`. Unit tests cover the tricky cases, such as `Æ`, ligatures and Arabic names. |
| Clock | Updated by the system's minute tick and on wake, so it is right the moment you unlock. |
| Weather | [Open-Meteo](https://open-meteo.com/) forecast and geocoding, with no API key. Fetched at most every 30 minutes, with 8-second timeouts. Results older than 3 hours are hidden. |
| Notification previews | An optional `NotificationListenerService`. The text is kept in memory only: it is never written to disk or sent anywhere. |
| Settings | One `Config` data class, saved as JSON in `SharedPreferences` and shared through a `StateFlow`, so a font change shows on home right away. |
| Fonts | Variable TTFs bundled in `res/font`, with weights set through `FontVariation`. |

### Process

1. **Spec first.** [`docs/specs/0001-north-launcher.md`](docs/specs/0001-north-launcher.md) holds the look, the screens and eight acceptance criteria. These cover installing it as the default home, the clock line, favourites, the alphabet, search and jump, the long-press menu, live font changes, and a list that stays current.
2. **Built with an AI pair programmer.** I wrote it with [Claude Code](https://claude.com/claude-code): I set the direction and the design, and Claude wrote and tested the code.
3. **Tested on the real phone.** The phone was driven over ADB, with [scrcpy](https://github.com/Genymobile/scrcpy) mirroring the screen. Every acceptance criterion was checked with screenshots on a Redmi 10 running Android 11 / MIUI 12.5.
4. **Independent review.** A separate reviewer read all of the code and found three real bugs: a stale clock after deep sleep, racing app-list reloads, and duplicate letter headers that could crash the list. All three are fixed, and the sorting bug has a regression test.

## Install

You need JDK 17 or newer, the Android SDK, and a phone with USB debugging on.

```sh
git clone https://github.com/gaderOussama/North_launcher.git
cd North_launcher
./gradlew :app:testDebugUnitTest :app:assembleDebug     # Windows: gradlew.bat
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Then press **Home** on the phone, choose **North** and tap **Always**. To switch back, go to Settings → Apps → Default apps → Home app.

> On MIUI, turn on **Developer options → Install via USB** first, or the install fails with `INSTALL_FAILED_USER_RESTRICTED`.

For notification previews, open North's Settings → **Notification access**.

## Project layout

```
app/src/main/java/dev/north/launcher/
  Logic.kt                Config model, letter grouping, sort order, weather codes (pure, unit-tested)
  NorthApp.kt             App list (LauncherApps), config store, weather repo
  NotificationWatcher.kt  In-memory notification previews
  MainActivity.kt         HOME activity: Home, App list, Settings
  ui/Home.kt              Clock block, favourites, letter panel
  ui/Drawer.kt            Searchable app list with section headers
  ui/Settings.kt          Fonts, toggles, city, background, hidden apps
  ui/Parts.kt             Wave alphabet, icon tiles, starfield, weather glyph
  ui/Theme.kt             Colours and font choices
app/src/test/             Unit tests for Logic.kt
docs/specs/               The spec this was built from
```

## Permissions

| Permission | Why |
|---|---|
| `INTERNET` | Weather and city search (Open-Meteo) |
| `EXPAND_STATUS_BAR` | Swipe down on home to open notifications |
| `REQUEST_DELETE_PACKAGES` | The Uninstall action, which always asks the system for confirmation |
| Notification listener (opt-in) | Preview lines under your favourites |

North collects nothing. Your settings stay in the app's private storage.

## Known limitations

- **Portrait only**, tuned for a 6.5" phone.
- **Slow first load.** The app list takes about 2 s on a cold start; the home screen fills in when it is ready.
- **Personal defaults.** The default city (Monastir) and the first-run favourites suit my own phone. Change them in Settings or in `Config` and `seedFavourites`.
- **Not on Google Play.** The release build is signed with the debug key. To publish, add your own signing config.

## Credits

- Fonts, all under the [SIL Open Font License 1.1](licenses/): IBM Plex Mono (IBM), JetBrains Mono (JetBrains), Space Mono (Colophon), Geist and Geist Mono (Vercel), Inter (Rasmus Andersson).
- Weather data from [Open-Meteo](https://open-meteo.com/) (CC BY 4.0).
- Inspired by [Niagara Launcher](https://niagaralauncher.app/).

## License

The code is under the [MIT License](LICENSE). The bundled fonts keep their own [SIL Open Font License](licenses/).
