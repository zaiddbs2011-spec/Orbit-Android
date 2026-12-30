#!/usr/bin/env bash
# This runs on the ephemeral emulator only, never against a phone.
set -euo pipefail
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]] || exit 2
mkdir -p device-reports
trap 'adb logcat -d -t 750 > device-reports/logcat.txt || true' EXIT
adb install -g app/build/outputs/apk/debug/app-debug.apk
adb install -g app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell cmd appops set dev.orbit.study SCHEDULE_EXACT_ALARM allow
adb shell cmd connectivity airplane-mode enable
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
run_test() {
  adb shell am instrument -w -r -e class "dev.orbit.study.DeviceTest#$1" dev.orbit.study.test/androidx.test.runner.AndroidJUnitRunner | tee "device-reports/$1.txt"
  grep -q 'OK (1 test)' "device-reports/$1.txt"
}
adb shell am start -W dev.orbit.study/.MainActivity
sleep 4
adb exec-out screencap -p > device-reports/focus.png
run_test background
adb reboot
adb wait-for-device
for attempt in {1..100}; do
  if [[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]; then break; fi
  sleep 2
done
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
sleep 5
run_test recovered
adb shell am start -W dev.orbit.study/.MainActivity
sleep 4
adb exec-out screencap -p > device-reports/recovery.png
