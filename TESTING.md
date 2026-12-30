# Orbit test protocol

Use a disposable test profile or export your data first. Note the phone model, Android version, exact alarm access, notification settings and battery mode. Record the observed delay from the due time with the screen off. A simulated test cannot establish a device manufacturer's background behavior.

## 1 · Foundation

- Build with JDK 17 and the wrapper. The CI run must produce a debug APK and green tests.
- Install on an empty profile. No sample subjects, tasks, or focus credit should appear. Visit all five tabs, rotate the device and use Back. Return to the same tab after rotation, and to Focus on Back from another tab.
- Test a compact screen, large font size and TalkBack. Check that content scrolls above the keyboard and tabs have spoken names.

## 2 · Timer

1. Set Focus and both breaks to 1 minute. Start a focus session, minimize the app and open another app. Confirm the persistent countdown. Pause from the notification, wait 10 seconds, resume and reopen. Time spent paused must be excluded.
2. Lock the phone through the deadline. Expect one completion alert with permitted sound and vibration. Wait another minute. Reopen and confirm that the next session is waiting. Start explicitly, then skip the break. Complete four focus sessions to check the long break.
3. Reset partway through focus and skip another focus. History should distinguish interrupted and skipped attempts. Neither earns credit. Revoke exact-alarm access and record any delivery delay. Deny notifications and check in-app completion.
4. Restart the phone during focus. After unlock and reopening, the session should be interrupted. A paused timer should retain the paused duration. Test activity recreation separately by rotating. Force-stop is outside the delivery guarantee.

## 3 · Planner

- Add two subjects. Set a custom colour, rename one, and verify the new name survives reopening.
- Make a high-priority chapter with a deadline, an assignment and an ordinary task. Edit one, mark it done and combine all three filters. Link the chapter to a focus session before marking it done. Confirm a completed focus retains the original label after editing or deleting the subject.
- Set a revision for a few minutes in the future. Edit its time. Lock the screen and check for one alert at the edited time. Toggle done, delete a second reminder and confirm that deleted and completed reminders stay silent.
- Schedule a future revision, reboot, unlock and check delivery. Cover denied notifications and the reminder toggle. Verify that a pending due reminder is reconciled when permissions return.

## 4 · Insights and achievements

- Set goal and subject milestone to one. Complete a linked one-minute focus. Look for one minute today, one session, the subject, a highlighted heatmap cell, First Step, Goal Achiever and Subject Master. Check that another day without studying does not add a session.
- Check the seven-day graph against history. Week starts Monday. Use Prev and Next to cross a month boundary. Skipped or interrupted rows and completed breaks never add to the graph.
- Test the seven-day and ten-hour thresholds with automated tests instead of changing the device clock during a running timer.

## 5 · Audio, preferences and backup

- In airplane mode, play Rain, Forest, White noise, Fireplace and Piano for at least a minute each. Check loop transitions, volume, pause, resume, background playback, notification controls, headphones disconnect and Stop. Audio is independent of the timer.
- Change the accent, animations, session lengths, goals, notifications, vibration and sound. Restart and verify persistence. Toggle revision alerts and check overdue reconciliation.
- Export to local Downloads. Add an extra task, import the earlier backup and verify the extra task is gone and older data survives. Try a malformed JSON file. It must not change the live records. Start a timer and verify that restore is unavailable until the session ends.
- For an upgrade test, install the prior build signed by the same key and add some records. Update in place, ensuring the app preserves them. The automated migration test exercises a database with the v1 table layout.

## 6 · Device acceptance

Repeat phases 1–5 with airplane mode on after installation. Test Android 8–12, 13, and 14 or newer where available, including at least one OEM with strict power management. Compare exact access on and off, notification permission on and off, normal and restricted battery modes, interruption while paused and process recreation. Keep a note of build SHA, phone, OS and result. A green CI build covers JVM and simulated Android checks only.

## Automated emulator checks

Use **Actions → Android device checks → Run workflow** from a phone. This workflow runs on a fresh, disposable Android 14 emulator. It grants notifications and exact access on that emulator, enables airplane mode, plays the packaged audio, sends the notification action intents, waits through a real one-minute timer with the display off, checks completion and reminder notifications, restarts the emulator and verifies the database. See the device-reports artifact for instrumentation output. It runs on pushes that change device tests or their workflow. Use manual dispatch to test other changes.

For an initial smoke test of any new APK, launch the app before adding personal data. Check the current build passed **Android APK** and open the latest **Android-reports** test report for the Compose UI test.
