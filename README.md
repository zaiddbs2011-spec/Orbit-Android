# Orbit-Android

A personal study timer and planner. The temporary name lives in `app/src/main/res/values/branding.xml` and the launcher mark in `app/src/main/res/drawable/orbit.xml`. Keep the application ID and signing key stable for in-place updates.

## Build from your phone

The installed app needs no network. GitHub setup, builds and downloading the APK need a connection. Open this repository in your Android browser while signed in. Use Desktop site if controls are hidden.

1. Open **Actions → Android APK**. Enable Actions if disabled. A push starts a build. You can also choose **Run workflow** on the default branch. Open the run, wait for a green check, and tap **Orbit-APK** under **Artifacts** while signed in. The **Android-reports** artifact contains test and lint results.
2. Extract the downloaded artifact with Files, then open the APK. If Android asks, grant **Install unknown apps** only to the app opening that file and only if you trust the build. Revoke that access afterward. Respect any device administrator restrictions. There is no need to disable Play Protect or install Android Studio.
3. Grant notifications for lock-screen controls. In Settings, check the exact alarm status and optionally enable Alarms & reminders. Start with the short tests in [TESTING.md](TESTING.md).

### Build identity

This is a debug build for testing. An ephemeral GitHub runner normally creates its own debug key. APKs signed by different keys cannot update each other. Export a backup before uninstalling or switching builds. Uninstalling deletes local data. Never commit a private signing key to this repository.
