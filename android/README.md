# Grab for Android

Unofficial Android WebView wrapper for https://grabdot.app/?app=1.

## Build

The GitHub Actions workflow **Build Grab Android APK** builds a debug APK on pushes that change this folder.

1. Open the repository's **Actions** tab.
2. Select **Build Grab Android APK**.
3. Open the latest successful run.
4. Download the **Grab-Android-debug-APK** artifact.
5. Install the APK on an Android device. Android may ask you to allow installation from the app used to open the downloaded file.

The APK is a debug build for testing and direct installation. It is not a Play Store release.

## Included

- JavaScript, DOM storage, cookies, and media playback support.
- Back navigation and external-link handoff to Android apps/browser.
- Retry screen for a failed initial page load.
- Optional snowfall overlay and one-time creator message.

This is an unofficial third-party wrapper and is not affiliated with or endorsed by the operator of grabdot.app.
