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
