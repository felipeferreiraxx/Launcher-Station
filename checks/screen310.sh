#!/usr/bin/env bash
set -euo pipefail
base=app.launcherstation.mobile
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
if (( $(adb shell getprop ro.build.version.sdk | tr -d '\r') >= 33 )); then adb shell pm grant "$base" android.permission.POST_NOTIFICATIONS;fi
log="$RUNNER_TEMP/screen.log"
adb logcat -c
timeout 245 adb shell am instrument -w -r -e screen310 yes "$base.test/$base.StationLab" > "$log" &
job=$!
diagnose(){
  cat "$log"
  adb logcat -d -s StationLab:I AndroidRuntime:E ActivityManager:W NotificationService:W | tail -55
}
wait_for(){
  for i in {1..125};do
    if grep -Fq "$1" "$log";then return 0;fi
    if ! kill -0 "$job" 2>/dev/null;then break;fi
    sleep 1
  done
  diagnose;exit 1
}
wait_for STATION_SCREEN_READY
adb shell input keyevent 223
wait_for STATION_ASLEEP_VERIFIED
adb shell input keyevent 224
adb shell wm dismiss-keyguard
wait "$job" || { diagnose;exit 1; }
cat "$log"
grep -F STATION_SCREEN_PASS "$log" || { diagnose;exit 1; }
if adb logcat -d -b events -s am_anr am_crash | grep -F "$base";then exit 1;fi
adb shell pm clear "$base"
bash checks/bt3.sh
if [[ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" == 33 ]];then
  adb shell pm clear "$base"
  bash checks/recover310.sh
fi
