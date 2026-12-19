## Stillpoint

Stillpoint is a fork of [Pause](https://github.com/dtsykunov/pause-app), a
minimal Android app that adds a short, customizable pause before opening
selected apps. You can cancel at any time or choose **Open anyway** when the
countdown ends. The pause screen shows your attempts in the last 24 hours and
when you last opened the app.

It uses an Accessibility Service to detect app launches and an accessibility overlay to draw the pause
screen, so it needs no "draw over other apps" permission, and the app has no network access.

> **Check your phone first.** Recent Android versions include this natively: Digital Wellbeing's app
> timers and Focus mode, and Android 17's Pause Point (a built-in delay before selected apps, on Pixel
> and Samsung). If your phone has those, prefer them. Stillpoint is for older devices, custom ROMs, and
> phones that ship without Google's Digital Wellbeing.

## Screenshots

Screenshots from a Stillpoint debug build using the System palette and sample
stats.

<p align="center">
  <img src="docs/screenshots/overlay.png" width="200" alt="Segmented countdown before a chosen app opens" />
  <img src="docs/screenshots/settings.png" width="200" alt="Main settings with pause length and appearance controls" />
  <img src="docs/screenshots/apps.png" width="200" alt="Choosing which apps to pause" />
  <img src="docs/screenshots/stats.png" width="200" alt="Per-app stats and total time paused" />
</p>

## Build

Requires JDK 17 or later and the Android SDK (platform 34). Point Gradle at the
SDK with `ANDROID_HOME` or `sdk.dir` in `local.properties`.

```sh
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Install

Download the signed APK from [GitHub Releases](https://github.com/bilec/stillpoint/releases).
Open the APK on your phone and allow installation from the app handling the
download if Android asks.

To install a local debug build with USB debugging enabled:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Publish a GitHub release

1. Enable GitHub Actions for the fork. Create an Android release keystore
   (for example, in Android Studio) and keep a secure backup. Use the same
   signing key for future updates.
2. Under **Settings → Secrets and variables → Actions**, add the repository
   secrets `KEYSTORE_BASE64` (the keystore file encoded as Base64),
   `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD`.
3. Set `versionName` and increment `versionCode` in `app/build.gradle.kts` for
   each release. Commit and push that change, then tag the release commit.
   For example, for version `0.5.1`:

   ```sh
   git tag v0.5.1
   git push origin v0.5.1
   ```

The workflow builds, signs, and verifies the APK, then attaches
`stillpoint-v0.5.1.apk` to the GitHub release. Tags such as `v0.5.1-beta.1`
publish prereleases.

## Set up on the phone

Stillpoint (`com.stillpoint.app`) installs alongside Pause. Settings and stats
are not carried over, and accessibility access must be enabled for Stillpoint.

1. Open **Stillpoint**.
2. Tap **Turn on** in the accessibility card and enable **Stillpoint monitor** in the system settings.
   (On some phones this lives under *Settings → Accessibility → Installed apps*.)
   Debug builds append **(debug)** to the service label only.
3. Back in the app, set the **pause length** and choose the apps you want to gate.

Under **Appearance**, choose a shared palette for the app and pause screen.
**System** follows Android's light or dark mode and uses the system accent on
Android 12 and later, or blue on older versions.
**Pure black** uses a black background even when Android is in light mode.
The app's status bar matches the palette. The waiting cover leaves Android's
status bar visible and unchanged; enable **Cover status bar** to paint it with
the palette too, which hides the clock and icons until the pause ends.
Enable **Segmented countdown** to replace the breathing circle with a ring of one
segment per second of the pause; a segment disappears each second. The numeric
timer remains optional.

## How it works

- `AppMonitorService`: accessibility service; reacts to foreground-app changes and triggers the
  overlay for paused apps. A configurable per-app allow-window (default 15 min) after "Open anyway"
  avoids re-prompting that app during its session. Optionally, the end of that window becomes a
  check-in instead of a passive gate: the pause reappears if you're still in the app, and you
  choose whether to continue or leave.
- `InterventionOverlay`: covers the screen with a breathing circle or segmented
  ring, reveals **Open anyway** when the countdown ends, and slides away on dismiss.
- `Prefs`: stores the paused-app set, pause length, the rolling 24h list of open attempts, and the
  per-app stats.
- `MainActivity` / `AppsActivity` / `StatsActivity`: settings (accessibility status, pause length,
  message, allow-window and the check-in switch), the searchable app picker, and per-app stats.

Note: an accessibility-based gate is best-effort, not a hard block. It's designed to make impulsive
opens deliberate, not to be tamper-proof.

## License

MIT. See [LICENSE](LICENSE).
</content>
</invoke>
