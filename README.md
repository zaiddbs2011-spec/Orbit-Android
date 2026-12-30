# Orbit-Android

A personal study timer and planner. The temporary name lives in `app/src/main/res/values/branding.xml` and the launcher mark in `app/src/main/res/drawable/orbit.xml`. Keep the application ID and signing key stable for in-place updates.

## Build from your phone

The installed app needs no network. GitHub setup, builds and downloading the APK need a connection. Open this repository in your Android browser while signed in. Use Desktop site if controls are hidden.

1. Open **Actions → Android APK**. Enable Actions if disabled. A push starts a build. You can also choose **Run workflow** on the default branch. Open the run, wait for a green check, and tap **Orbit-APK** under **Artifacts** while signed in. The **Android-reports** artifact contains test and lint results.
2. Extract the downloaded artifact with Files, then open the APK. If Android asks, grant **Install unknown apps** only to the app opening that file and only if you trust the build. Revoke that access afterward. Respect any device administrator restrictions. There is no need to disable Play Protect or install Android Studio.
3. Grant notifications for lock-screen controls. In Settings, check the exact alarm status and optionally enable Alarms & reminders. Start with the short tests in [TESTING.md](TESTING.md).

### Build identity

This is a debug build for testing. An ephemeral GitHub runner normally creates its own debug key. APKs signed by different keys cannot update each other. Export a backup before uninstalling or switching builds. Uninstalling deletes local data. Never commit a private signing key to this repository.

## How it works

- **Focus** runs a 25/5/15 minute Pomodoro cycle by default. Set any of the three lengths in Settings. Link a subject or unfinished task before starting. Pause freezes the remaining duration. Reset records an interruption. Skip moves on with no credit. Every transition waits for a tap.
- **Tasks** groups your own subjects, chapters, assignments and revisions. Use the horizontal controls to filter. Subject deletion unassigns tasks and removes dependent reminders after confirmation. Historical labels are snapshots.
- **Insights** uses the completion date in the device time zone at reconciliation. A delayed alarm uses the inferred time of the deadline. Time already recorded stays on its original date. Weeks start on Monday. A current streak can end today or yesterday. Revisions refer to a specific instant, so travelling changes the displayed local time.
- **Awards** retains unlocked milestones even when goals change. A skipped, interrupted or break session never unlocks a focus achievement.
- **Sounds** can run independently of the timer. Playback stops on Stop and pauses for audio focus loss or disconnecting headphones. Reopening the process does not automatically restart sound.
- **Backups** use the Android file picker. Use a local folder, not a network provider. The JSON file is readable by anyone with access. The import limit is 16 MiB. Restore replaces data and cannot run during an active or paused timer. Active playback and in-progress timers are excluded.

## Architecture

One Kotlin application module separates Compose screens, an Android ViewModel, pure timer and analytics logic, Room and DataStore. The application owns one database instance and coordinates writes. Room stores subjects, tasks, revisions, session snapshots, the current clock, permanent unlocks and a restore handoff. A SQL view calculates daily totals. Schema exports live under `app/schemas`. The explicit 1→2 migration adds the restore handoff. A restore transaction stages preferences in Room before DataStore is updated so a restart can finish the last write. No destructive fallback.

The active timer is a user-started special-use foreground service. Its end point is calculated with elapsed realtime including deep sleep. The UI refreshes visible digits. A single delayed job and a wakeup alarm reconcile the persisted deadline. The operating system renders the notification chronometer. A transaction commits the next state and history together. Android alarms may be delayed by Doze, battery restrictions or revocation of exact-alarm access. Opening the app reconciles due sessions. After reboot an active timer is interrupted, a paused duration is retained and revision alarms are recalculated after unlock. Force-stop, clearing storage or aggressive termination can prevent alerts. Reopen the app after a force-stop. Play Store distribution would require review of the foreground service declaration.

### Permissions

| Android permission | Purpose |
| --- | --- |
| POST_NOTIFICATIONS | Timer controls, completion and revision alerts on Android 13+ |
| FOREGROUND_SERVICE and FOREGROUND_SERVICE_SPECIAL_USE | Ongoing user-started timer |
| FOREGROUND_SERVICE_MEDIA_PLAYBACK | Ambient audio with screen off |
| WAKE_LOCK | MediaPlayer playback while the device is asleep |
| VIBRATE | Completion and reminder feedback |
| SCHEDULE_EXACT_ALARM | Optional exact wakeups with inexact fallback |
| RECEIVE_BOOT_COMPLETED | Reconcile state and alarms after reboot |

No Internet permission, external storage permission, account, analytics service or cloud sync is used. The APK contains original generated piano, rain, forest and fireplace audio, processed for looped playback, and algorithmically generated white noise. No external music files are fetched.

### Build tools

Android 8.0 and later (API 26+), compile and target API 36. Gradle 8.13 with distribution checksum, Android Gradle Plugin 8.11.1, JDK 17, Kotlin 2.1.21, Compose BOM 2025.05.01, Room 2.7.2 with KSP, DataStore 1.1.7. The CI build command is `bash gradlew --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`. Dependencies need to be downloaded on a fresh runner. Builds are repeatable, but generated debug signatures are not byte-identical.
