#!/usr/bin/env bash
set -euo pipefail
package=app.launcherstation.mobile.pilot3.r9.bt3
component="$package/app.launcherstation.mobile.MainActivity"
apk="$PWD/pilot/Station-3.0.9-BT3.apk"
adb shell cmd connectivity airplane-mode enable
adb shell svc wifi disable
adb shell svc data disable
adb shell settings get global airplane_mode_on | grep -q '^1'
adb install "$apk"
adb shell dumpsys package "$package" | grep -E 'version(Code|Name)=' | sed -n '1,2p'
adb logcat -c
for pass in 1 2;do
  adb shell am start -W -n "$component" | tee "$RUNNER_TEMP/start.log"
  grep -F "Status: ok" "$RUNNER_TEMP/start.log"
  sleep 10
  adb shell pidof "$package"
  adb shell dumpsys activity activities | grep -E '(mResumedActivity|topResumedActivity|ResumedActivity|mCurrentFocus).*app.launcherstation.mobile.pilot3.r9.bt3' | sed -n '1,3p'
  adb shell input keyevent KEYCODE_HOME
  sleep 2
done
if adb logcat -d -b events -s am_anr am_crash | grep -F "$package";then exit 1;fi
echo STATION_SIGNED_APK_SMOKE_PASS
