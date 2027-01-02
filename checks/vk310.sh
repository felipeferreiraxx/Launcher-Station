#!/usr/bin/env bash
set -euo pipefail
base=app.launcherstation.mobile
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
timeout 135 adb shell am instrument -w -r -e bt3 yes "$base.test/$base.StationLab" | tee "$RUNNER_TEMP/bt3.log"
grep -F STATION_BT3_PASS "$RUNNER_TEMP/bt3.log"

adb shell pm list features | grep -i vulkan
for pair in '3 100' '1 75'; do
  read -r mode pct <<< "$pair"
  adb logcat -c
  out="$RUNNER_TEMP/boot-$mode"
  timeout 115 adb shell am instrument -w -r -e speed "$mode" -e vk310 yes "$base.test/$base.StationLab" > "$out" &
  job=$!
  for i in {1..75};do
    adb logcat -d -s StationPS2:I > "$out-clock"
    if grep -q "Clock active EE=$pct" "$out-clock";then break;fi
    if ! kill -0 "$job" 2>/dev/null;then break;fi
    sleep 1
  done
  cat "$out-clock"
  if ! grep -q "Clock active EE=$pct" "$out-clock"; then
    cat "$out"; adb logcat -d -t 130; exit 1
  fi
  grep -F "Started EE=$pct output=640x480 vk=true" "$out-clock"
  adb shell input keyevent KEYCODE_BACK
  wait "$job"
  cat "$out"
  grep -F STATION_RETURN_OK "$out"
  sleep 2
  adb logcat -d -s StationPS2:I > "$out-clock"
  cat "$out-clock"
  if ! grep -F "Session closed" "$out-clock";then
    adb logcat -d -b crash -t 60
    adb logcat -d -t 280 | grep -E 'StationPS2|launcherstation|AndroidRuntime|[Ee]rror|Fatal' | tail -90 || true
    exit 1
  fi
  if adb logcat -d -b events -s am_anr am_crash | grep -F "$base";then exit 1;fi
done
echo STATION_310_VULKAN_PASS
