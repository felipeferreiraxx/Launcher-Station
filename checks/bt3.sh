#!/usr/bin/env bash
set -euo pipefail
base=app.launcherstation.mobile
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
timeout 135 adb shell am instrument -w -r -e bt3 yes "$base.test/$base.StationLab" | tee "$RUNNER_TEMP/bt3.log"
grep -F STATION_BT3_PASS "$RUNNER_TEMP/bt3.log"
