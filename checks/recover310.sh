#!/usr/bin/env bash
set -euo pipefail
base=app.launcherstation.mobile
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb logcat -c
out="$RUNNER_TEMP/repeat.log"
timeout 225 adb shell am instrument -w -r -e repeatPS2 yes -e recover310 yes "$base.test/$base.StationLab" > "$out" &
job=$!
lap=0
for pct in 75 100;do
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
  if ((lap==1)); then
    # Simulate loss of only the test app's child process on a disposable emulator.
    child=$(adb shell pidof "$base:ps2" | tr -d '\r')
    [[ "$child" =~ ^[0-9]+$ ]]
    adb shell run-as "$base" kill -9 "$child"
  else
    adb shell input keyevent KEYCODE_BACK
  fi
done
wait "$job"
cat "$out"
grep -F STATION_REPEAT_OK "$out"
adb logcat -d -s StationPS2:I | tee "$out-clock"
grep -F STATION_310_RECOVERED "$out"
grep -F 'Started EE=100 output=640x480' "$out-clock"
grep -F 'Session closed' "$out-clock"
echo STATION_310_RELAUNCH_OK
