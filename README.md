# Grab — app wrappers

Unofficial wrappers for the original Grab web app.

**Website:** https://grabdot.app/?app=1

## Project status

- iOS: SwiftUI + WKWebView wrapper.
- Android: native Kotlin + Android WebView wrapper.
- Windows: Electron desktop wrapper.
- All versions load the original website rather than reimplementing its service.

## Build iOS

The iOS workflow builds an unsigned IPA when iOS source files change or when started manually.

1. Open the **Actions** tab.
2. Select **Build Grab IPA**.
3. Open the completed run.
4. Download the `Grab-unsigned-IPA` artifact.
5. Import the IPA into AltStore Classic on your iPhone. AltStore signs it with your Apple ID; follow AltStore's current setup and refresh requirements.

The workflow exports an **unsigned IPA** for sideloading. It is not an App Store-ready signed build.

## Build Android

The Android workflow builds a debug APK when Android source files change or when started manually.

1. Open the **Actions** tab.
2. Select **Build Grab Android APK**.
3. Open the completed run.
4. Download the `Grab-Android-debug-APK` artifact.

## Build Windows

The Windows workflow uses Electron and electron-builder to create two x64 executables:

- **Grab-1.1.0-x64.exe** — installer with Start Menu and optional desktop shortcuts.
- **Grab-1.1.0-portable-x64.exe** — portable version that runs without installation.

To get them, open the **Actions** tab, select **Build Grab Windows EXE**, open the completed run, and download the `Grab-Windows-EXE` artifact.

The Windows executables are not code-signed. Windows may show a SmartScreen warning when launching them.

## Requirements

- GitHub Actions enabled for this repository.
- A real iPhone for testing website playback, background audio, login persistence, and navigation.
- A real Android device for testing the website's WebView behavior and media playback.

## Notes

- This is an unofficial third-party wrapper and is not affiliated with or endorsed by the operator of grabdot.app. Obtain permission before public distribution and use of Grab branding.
- The wrappers load the public website; they do not bypass network restrictions or fix server-side performance problems.
- Background audio and lock-screen controls depend on the website player and platform behavior and must be tested on real devices.
- No signing certificates, Apple ID credentials, or private keys belong in this repository.
