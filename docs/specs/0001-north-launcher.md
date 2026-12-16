# 0001 — North launcher v1

A monochrome, Niagara-style home screen launcher for a Redmi 10 (Android 11, MIUI 12.5).
Sideloaded over ADB; no Play Store needed.

## Look
- Background: the system wallpaper with an adjustable dark tint (default), or a built-in black starfield.
- Clock font: IBM Plex Mono Light (closest match to the reference image). App names: Inter.
- Both fonts are switchable in settings: IBM Plex Mono, JetBrains Mono, Space Mono, Geist, Geist Mono, Inter, system.
- Icons are drawn grayscale inside dark rounded tiles (can be turned off).

## Screens
1. **Home** — clock block with a thin left rule (date · time · weather and battery line),
   favourites list on the left (icon tile + name, latest notification under it),
   wave alphabet on the right edge. Swipe up opens the app list. Swipe down opens the
   notification shade. Long-press empty space opens settings.
2. **App list** — search field, apps grouped under letter headers, wave alphabet that jumps
   to a letter. Long-press an app: add/remove favourite, hide, app info, uninstall.
3. **Settings** — fonts, weather on/off and city, battery on/off, 24h, background mode and tint,
   icon style, notification previews access, hidden apps, set as default launcher.

## Data
- `SharedPreferences` only. Favourites = ordered list of `package/activity` keys. Hidden = set of keys.
- Apps come from `LauncherApps` and refresh on package changes.
- Weather from Open-Meteo (no key). Cached in prefs, refreshed at most every 30 min while home is visible.
  City is fixed (default Monastir 35.78, 10.83), changed via Open-Meteo geocoding search.
- Notification text is kept in memory only, never written to disk or sent anywhere.

## Acceptance criteria
- AC-1 The app installs over ADB and can be chosen as the default home app; pressing Home returns to it.
- AC-2 Home shows date, time, weather (temp + condition) and battery %, in the chosen clock font.
- AC-3 Home shows the favourites list; tapping one opens that app.
- AC-4 Dragging along the wave alphabet shows that letter's apps; tapping one opens it.
- AC-5 Swipe up opens the app list; search filters it; the alphabet jumps to a letter.
- AC-6 Long-press in the app list can add a favourite, hide an app, and open app info.
- AC-7 Settings change the clock and UI fonts, and the change shows on home immediately.
- AC-8 Removed apps (Batch 1) do not appear; newly installed/removed apps update the list.
