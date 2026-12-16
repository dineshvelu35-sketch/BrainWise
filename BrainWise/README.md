# BrainWise

Offline Android app that counts and limits short-form video (Instagram Reels, YouTube Shorts,
Facebook Reels, Snapchat Spotlight). Kotlin, Jetpack Compose (Material 3), Room, DataStore, WorkManager.
No internet permission, no ads, no login, no analytics.

## Get the APK (no Android Studio needed)
1. Create a new GitHub repo and push this folder to it (`git init && git add . && git commit -m init && git push`).
2. Open the repo's **Actions** tab, wait for **Build APK** to finish (about 5 minutes).
3. Open the finished run, download the **BrainWise-apk** artifact, unzip it.
4. Copy `app-release.apk` to your phone and tap it. Allow "Install unknown apps" when asked.

## Build locally
Install Android Studio (or JDK 17 + Android SDK 34 + Gradle 8.7), then:

    gradle assembleRelease      # app/build/outputs/apk/release/app-release.apk
    gradle assembleDebug        # app/build/outputs/apk/debug/app-debug.apk

Without the `BW_KEYSTORE` environment variable the release build is signed with the debug key,
so it is still installable. For a stable key across updates, create your own keystore and set
`BW_KEYSTORE`, `BW_STORE_PASS`, `BW_KEY_ALIAS`, `BW_KEY_PASS` (the CI workflow generates a fresh key each run,
so uninstall the old build before installing a new CI build).

## First run
1. Open BrainWise, tap **Enable tracking**, and switch on the BrainWise accessibility service.
2. On Android 13+ for sideloaded apps: Settings > Apps > BrainWise > menu (three dots) > **Allow restricted settings**, then retry.
3. Open Reels/Shorts. The floating counter appears and counts are saved locally.

## How counting works
The service watches the four apps and looks for view ids that identify the reel player
(`PlatformDetector` and the `Platform` enum in `data/Models.kt`). One reel is counted when you enter the
player and then once per swipe (900 ms debounce). Apps change their internal ids between versions, so if a
platform stops counting, adjust its `keys` list there.

## Layout
- `data/` Room database, DataStore settings, stats/achievement logic
- `service/` accessibility service, overlay, blocking, haptics
- `work/` daily summary notification
- `ui/` Compose theme, screens, view model

## v1.1 update: themes, mascot, usage bubble, Focus Mode
- **Themes** (Settings > Choose theme): Ocean Blue and Focus Purple (bright), Midnight Navy and Forest Green (dark).
  Saved in DataStore, independent of the phone's dark mode. The lazy-brain mascot is drawn from the palette
  (`BrainLogoDrawable`) on Home, the theme page, the bubble and the block screen.
  Limits: the launcher icon and the system splash are static (Android reads them before the app can load a theme).
- **Usage bubble**: foreground service + overlay. Per-app and daily time come from `UsageStatsManager` events
  (`UsageCalc`), so they are real, survive restarts, ignore screen-off time and never double count overlapping windows.
  Tap = open BrainWise, drag = move, long-press = hide for 10 minutes.
- **Focus Mode**: the session end time and blocked-app list live in DataStore. The accessibility service scans *all*
  visible windows (floating/freeform, split-screen, PiP, recents) and covers blocked apps with a full-screen themed block screen.
  The cover steps aside while BrainWise itself is in front so you can end the session.
- **Not possible without Device Owner/Lock Task mode**: stopping a user from disabling the service, force-stopping or uninstalling
  BrainWise. A Device Owner mode is not included.
- Permissions: Accessibility, Usage access, Display over other apps, Notifications (Settings > Quick Setup).

## v1.2.0 — themes and bubble update

- **Four fixed themes:** Cream & Black (bright), White & Dark Pink (bright), Forest Green (dark) and Black & Beige (dark). The phone's dark mode never changes them. The choice is saved in DataStore and applies to every screen, the status and navigation bars, dialogs, charts, the bubble, the reel counter and the Focus block screen.
- **Themed mascot:** the lazy-brain logo is recoloured for each theme. On Android 13+ the splash screen also matches the chosen theme from the next launch on. The launcher icon is fixed: a cream brain on black.
- **Bubble hidden on the home screen:** detected instantly through the accessibility service, or within about 1 s through usage access when that service is off. Time on the home screen is not counted as app usage.
- **Double-tap to hide:** the second tap must start within 300 ms of the first tap ending. A single tap opens BrainWise only after that window has passed. Hiding never stops tracking or Focus Mode. Bring the bubble back with "Show bubble" in the notification or "Show bubble again" in Settings.

## v1.3.0

- **Navigation fixed:** the bottom bar now works from the Choose theme and Blocked apps pages. Back from any tab goes to Home first.
- **Never follows phone dark mode:** BrainWise blocks Android's "force dark" (and OEM "dark mode for all apps"), so all four themes stay exactly as chosen in both phone modes.
- **Forest Green replaced by Black & Red (dark).**
- **Home-screen icon matches the theme:** it switches when you leave the app. Some launchers take a few seconds, and on a few the icon may need re-adding from the app drawer.
- **Themed everywhere:** the Home progress ring, streak chip, chart, reel counter (⚠️ near the limit, ⛔ over it), bubble, block screen, splash and logo all use the chosen theme's colours.
- **Usage bubble switch:** turns on by itself after you allow "Display over other apps".
- **Focus durations** scroll sideways on narrow phones, so every option can be tapped.

## v1.4.3

- YouTube Shorts, Facebook Reels and Snapchat Spotlight now count by reading which video is fully on screen, so a swipe to the next video counts even when the app's scroll events carry no position or distance. Instagram keeps its existing logic.
- Opening a player, looping, 2x speed, pausing, comments, captions, partial swipes and the feed never count.
- Unit tests for each platform's counting rules run on every CI build. Debuggable builds log counting decisions (numbers only, never screen text) under the `BrainWiseReels` logcat tag.

## v1.4.2

- Release builds are now signed with one permanent key (see `signing/README.md`). This is the last version that needs an uninstall first; every later update installs over it and keeps your data.
- CI also builds a signed `.aab` for Google Play and fails if any release is signed with a different key.

## v1.4.1

- Mascot is now the final artwork image (one per theme) everywhere: launcher icon, splash screen, Home, Theme picker, About, floating bubble, Focus overlay and notifications. The hand-drawn version is gone.
- Launcher icon backgrounds match the artwork tiles.

## v1.4.0

- **New mascot:** brighter, wide-open eyes with a sparkle, raised brows, rosy cheeks and a fuller
  smile, in place of the old half-closed "sleepy" face. Same brain silhouette and the same small
  "z", so the icon stays recognizable. Drawn the same way as before — a themed `BrainLogoDrawable`
  for in-app use (header, dashboard hero, bubble, Focus block screen, About) plus four matching
  vector drawables for the launcher icon / splash screen / notification icon — so every surface
  updates together and there's nothing left over to clean up.
- **Shorter copy:** "Set up BrainWise" is now "Quick Setup", permission "Grant" buttons now say
  "Enable", and several explanatory blurbs were trimmed. Privacy and warning text (the
  accessibility-service disclosure, the "not a device lock" notice) is unchanged.
- **"Scrolls Count":** the Home hero and related copy on Stats/Settings now say "scrolls"
  instead of "short videos". Tracking and the brain-state calculation are unchanged.
- **Plainer brain-state text:** "Fresh mind" and the other states on Home are now plain,
  theme-coloured text instead of a pill-shaped button.
- **Blocked apps:** selected apps float to the top (alphabetical within each group) as you tap
  them, with a search box and a "selected" count. Selections still persist as before.

## v1.3.1

- **Themes no longer invert in phone dark mode.** Android 16's "expanded dark theme" (and similar OEM features) invert any app that declares a light theme. Every BrainWise window now declares `isLightTheme=false`, so the system leaves its colours alone.
- **Theme names only:** the "Bright" and "Dark" labels and headings are removed from the theme page and Settings.
