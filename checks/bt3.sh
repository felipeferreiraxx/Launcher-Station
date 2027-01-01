#!/usr/bin/env bash
set -euo pipefail
base=app.launcherstation.mobile
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
timeout 175 python3 -u checks/bt3-video.py "$base.test/$base.StationLab" | tee "$RUNNER_TEMP/bt3.log"
grep -F STATION_BT3_PASS "$RUNNER_TEMP/bt3.log"
