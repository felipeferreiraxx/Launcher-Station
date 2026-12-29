#!/usr/bin/env bash
# Only provisioned, disposable emulator instances.
set -euo pipefail
test "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1
out="$2"
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
package=app.launcherstation.mobile
runner="$package.test/$package.StationLab"
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
sleep 2
if [[ "$1" == tour ]]; then
  adb shell settings put system show_touches 1
  adb shell screenrecord --size 1280x720 --bit-rate 4200000 --time-limit 110 /sdcard/tour.mp4 >"$out/recorder.log" 2>&1 &
  cap=$!
  sleep 1
  adb shell am instrument -w -r -e tour yes "$runner" | tee "$out/tour.txt"
  adb shell pkill -INT screenrecord || true
  wait "$cap" || true
  adb pull /sdcard/tour.mp4 "$out/tour.mp4" || true
  for item in $(adb shell run-as "$package" ls files | tr -d '\r' | grep -E '^[0-9]+-[a-z-]+\.png$'); do
    adb exec-out run-as "$package" cat "files/$item" > "$out/$item"
  done
  grep -F STATION_TOUR_PASS "$out/tour.txt"
  test -s "$out/tour.mp4"
else
  date -u +%FT%TZ > "$out/start.txt"
  adb shell am instrument -w -r -e longrun yes -e soak 7200 "$runner" | tee "$out/soak.txt"
  date -u +%FT%TZ > "$out/end.txt"
  grep -F STATION_PASS "$out/soak.txt"
fi
adb shell am start -W -n "$package/.MainActivity"
sleep 5
adb shell dumpsys gfxinfo "$package" framestats > "$out/gfx.txt"
adb shell dumpsys meminfo "$package" > "$out/memory.txt"
adb logcat -b events -d -s am_anr am_crash > "$out/events.log"
if grep -F 'app.launcherstation.mobile' "$out/events.log"; then exit 1; fi
