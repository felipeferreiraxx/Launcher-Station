#!/usr/bin/env bash
# Requires a dedicated emulator, never touches a physical phone.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ANDROID_SERIAL:?specify the disposable emulator serial}"
test "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1
test "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1
out="app/build/reports/station/$ANDROID_SERIAL"
mkdir -p "$out"
if [[ "${PREBUILT:-no}" != yes ]]; then
  adb install -r app/build/outputs/apk/debug/app-debug.apk
fi
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -r -e stress "${STRESS:-no}" -e matrix "${MATRIX:-no}" -e typing "${TYPING:-0}" -e screens "${SCREENS:-no}" -e soak "${SOAK:-0}" -e presses "${PRESSES:-40}" app.launcherstation.mobile.test/app.launcherstation.mobile.StationLab | tee "$out/device.txt"
grep -q STATION_PASS "$out/device.txt"
! grep -qE 'STATION_FAIL|Process crashed|INSTRUMENTATION_FAILED' "$out/device.txt"
