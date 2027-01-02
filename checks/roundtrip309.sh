#!/usr/bin/env bash
set -euo pipefail
base=app.launcherstation.mobile
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb logcat -c
out="$RUNNER_TEMP/repeat.log"
timeout 225 adb shell am instrument -w -r -e repeatPS2 yes "$base.test/$base.StationLab" > "$out" &
job=$!
lap=0
for pct in 75 60 100 75;do
  lap=$((lap+1))
  for i in {1..60};do
    adb logcat -d -s StationPS2:I > "$out-clock"
    if [[ "$(grep -c 'Clock active' "$out-clock")" -eq "$lap" ]];then break;fi
    if ! kill -0 "$job" 2>/dev/null;then break;fi
    sleep 1
  done
  if [[ "$(grep -c 'Clock active' "$out-clock")" -ne "$lap" ]] || ! grep 'Clock active' "$out-clock" | tail -1 | grep -q "EE=$pct";then
    cat "$out-clock" "$out"
    adb logcat -d -t 150 | tail -120
    exit 1
  fi
  adb shell input keyevent KEYCODE_BACK
done
wait "$job"
cat "$out"
grep -F STATION_REPEAT_OK "$out"
adb logcat -d -s StationPS2:I | tee "$out-clock"
test "$(grep -c 'Session closed' "$out-clock")" -eq 4
test "$(grep -c 'Started EE=75 output=640x480 vk=false' "$out-clock")" -eq 2
grep -F 'Started EE=60 output=480x360 vk=false' "$out-clock"
grep -F 'Started EE=100 output=960x720 vk=false' "$out-clock"
if adb logcat -d -b events -s am_anr am_crash | grep -F "$base";then exit 1;fi
echo STATION_MENU_ROUNDTRIP_OK
