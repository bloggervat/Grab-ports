# Grab. for iOS

Unofficial iOS WebView wrapper for the original Grab web app.

**Website:** https://grabdot.app/?app=1

## Project status

- Phase 1: clean wrapper around the original website.
- Phase 2 (planned): optional floating Grab Mod panel for user-controlled UI preferences.
- No website redesign or service reimplementation is included in this first version.

## Build with GitHub Actions

Every push to `main` and every manual workflow dispatch runs the iOS build on a GitHub-hosted macOS runner.

1. Open the **Actions** tab.
2. Select **Build Grab IPA**.
3. Open the completed run.
4. Download the `Grab-unsigned-IPA` artifact.
5. Import the IPA into AltStore Classic on your iPhone. AltStore signs it with your Apple ID; follow AltStore's current setup and refresh requirements.

The workflow exports an **unsigned IPA** for sideloading. It is not an App Store-ready signed build.

## Requirements

- GitHub Actions enabled for this repository.
- AltStore Classic and its required companion setup for installation.
- A real iPhone for testing website playback, background audio, login persistence, and navigation.

## Notes

- This is an unofficial third-party wrapper and is not affiliated with or endorsed by the operator of grabdot.app. Obtain permission before public distribution and use of Grab branding.
- The wrapper loads the public website; it does not bypass network restrictions or fix server-side performance problems.
- Background audio and lock-screen controls depend on the website player and iOS WebKit behavior and must be tested on a real device.
- No signing certificates, Apple ID credentials, or private keys belong in this repository.
