# grab.

Unofficial app wrappers for the original Grab web app.

**Website:** https://grabdot.app/?app=1

## Downloads

The latest builds for Android, iOS, and Windows are published together on the GitHub Releases page:

https://github.com/bloggervat/Grab-ports/releases/latest

Each release contains four files:

- **Android APK** — install on Android.
- **iOS IPA** — unsigned; install using AltStore or another signing method.
- **Windows Setup EXE** — normal installation with Start Menu and desktop shortcuts.
- **Windows Portable EXE** — run without installation.

## Platforms

- iOS: SwiftUI + WKWebView wrapper.
- Android: native Kotlin + Android WebView wrapper.
- Windows: Electron desktop wrapper.

All versions load the original website rather than reimplementing its service.

## Version and release workflow

The project uses a unified version number across all platforms. Updating app metadata and pushing to `main` starts the release workflow, which builds all four files and publishes them in one GitHub Release.

The regular platform workflows can also be started manually from the **Actions** tab.

## Important notes

- The iOS IPA is unsigned and is not App Store-ready. It must be signed before installation.
- The Android APK is a debug build intended for direct installation/testing, not Google Play publication.
- Windows executables are not code-signed. Windows SmartScreen may show a warning.
- This is an unofficial third-party wrapper and is not affiliated with or endorsed by the operator of grabdot.app. Obtain permission before public distribution and use of Grab branding.
- The wrappers load the public website; they do not bypass network restrictions or fix server-side performance problems.
- Background audio and lock-screen controls depend on website player and platform behavior and must be tested on real devices.
- No signing certificates, Apple ID credentials, or private keys belong in this repository.
