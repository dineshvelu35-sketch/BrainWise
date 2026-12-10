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
