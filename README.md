# Eternity Macro

An Android starter app for a configurable Bee Swarm Simulator tap route, plus
manual honey and quest-goal tracking.

## What it does

- Saves a route made of screen-percentage tap locations and wait times.
- Runs a finite number of route repetitions, or can optionally repeat until
  you press **Stop**.
- Sends gestures only while the Roblox Android package (`com.roblox.client`) is
  the active app.
- Provides a stop control and manual honey/quest notes.
- Can scan the current screen on Android 11+ and read visible text on-device.
- Optional auto quest button helper scans every 12 seconds and taps a visible
  exact `Accept`, `Accept Quest`, `Claim`, or `Claim Reward` text label, with a
  cooldown between taps.

Screen reading is OCR for visible text, not general image understanding. It
does not identify or collect 3D tokens, choose quests, or complete quest
objectives autonomously. The optional helper only recognizes a few exact UI
labels; it can miss buttons or tap incorrectly when the game's UI changes.
Token collection and anti-drift movement need game-specific visual detection
and movement logic, which this Android-only project does not include. The tap
route must be configured by the user and may not match game updates, device
layouts, or Roblox policies. Accessibility access is powerful; enable it only
if you understand and accept what the service does.

## Build

Open this project in Android Studio with Android SDK 35 installed, or run
`./gradlew assembleDebug`.
The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

To use the macro or screen reader, install the app and enable **Eternity Macro
controls** under Android Accessibility settings. Configure a route and open
Roblox before starting it; the service does not start tapping until Roblox is
foregrounded. Screen reading and auto quest buttons require Android 11 or
newer; the auto quest helper scans the active display while Roblox is open.
