#!/usr/bin/env bash
# The signed non-debuggable pilot, no APK instrumented and no personal content.
set -euo pipefail
test "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1
api=$1 out=$2
pkg=app.launcherstation.mobile.pilot3.r1
activity="$pkg/app.launcherstation.mobile.MainActivity"
adb install -r packages/Station-3.0.1.apk
sha256sum packages/Station-3.0.1.apk | tee "$out/binary.txt"
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
adb shell settings put system show_touches 1
adb shell cmd connectivity airplane-mode enable || true
adb shell svc wifi disable
adb shell svc data disable
sleep 3
adb shell dumpsys connectivity | grep -i 'active default network' > "$out/network.txt" || true
open_app(){
  adb shell am force-stop "$pkg"
  adb shell am start -W -n "$activity"
  sleep 7
}
save_view(){
  local name=$1
  adb exec-out screencap -p > "$out/$name.png"
  if timeout 18 adb shell uiautomator dump --compressed /sdcard/tree.xml >/dev/null; then
    adb exec-out cat /sdcard/tree.xml > "$out/$name.xml"
  fi
}
# Record what was actually visible before sending each key, including first run.
# A press during the intro intentionally dismisses it without entering a profile.
for mode in center enter button dpad; do
  open_app
  save_view "before-$mode"
  grep -q 'Quem está jogando' "$out/before-$mode.xml"
  adb shell dumpsys window | grep -E 'mCurrentFocus|mInTouchMode' > "$out/pre-$mode.log" || true
  case $mode in
    center) adb shell input keyevent 23 ;;
    dpad) adb shell input dpad keyevent 23 ;;
    enter) adb shell input keyboard keyevent 66 ;;
    button) adb shell input gamepad keyevent 96 ;;
  esac
  sleep 2
  save_view "$mode"
  if grep -q 'Quem está jogando' "$out/$mode.xml"; then
    adb shell input keyevent 23
    sleep 2
    save_view "$mode-repeat"
  fi
done
# Exercise a skip separately, without sending any confirmation to the new page.
adb shell am force-stop "$pkg"
adb shell am start -W -n "$activity"
adb shell input gamepad keyevent 96
sleep 5
save_view skipped
grep -Fq 'Quem está jogando' "$out/skipped.xml"
adb shell am force-stop "$pkg"
capture=0
if [[ "$api" == 29 ]]; then
  adb shell screenrecord --size 1280x720 --bit-rate 4500000 --time-limit 95 /sdcard/gestures.mp4 >"$out/recorder.log" 2>&1 &
  capture=$!
  if [[ "${STATION_AUDIO:-}" == yes ]]; then
    parec --device=station.monitor --rate=48000 --format=s16le --channels=2 > "$out/pcm.raw" &
    recorder=$!
  fi
  sleep 1
fi
open_app
adb exec-out screencap -p > "$out/login.png"
read -r w h < <(python3 - "$out/login.png" <<'PY'
from pathlib import Path
import struct,sys
w,h=struct.unpack('>II',Path(sys.argv[1]).read_bytes()[16:24])
assert w>h>0
print(w,h)
PY
)
u=$((h*1000/450))
if ((w*1000/756 < u)); then u=$((w*1000/756)); fi
adb shell input tap "$((w/2+77*u/1000))" "$((h/2))"
sleep 2
adb exec-out screencap -p > "$out/tap.png"
adb shell dumpsys gfxinfo "$pkg" reset >/dev/null
for i in {1..10}; do
  sign=$((i%2*2-1))
  adb shell input swipe "$((w/2))" "$((99*u/1000))" "$((w/2-sign*115*u/1000))" "$((99*u/1000))" 450
  sleep 0.36
  if [[ $i == 1 ]];then adb exec-out screencap -p > "$out/drag.png";fi
done
adb shell dumpsys gfxinfo "$pkg" framestats > "$out/touch.log"
adb shell input tap "$((54*w/1000+216*u/1000))" "$((27*u/1000))"
sleep 2
save_view store
adb shell input tap "$((54*w/1000+24*u/1000))" "$((27*u/1000))"
sleep 1
adb shell input tap "$((w-54*w/1000-131*u/1000))" "$((27*u/1000))"
sleep 2
save_view accessories
adb shell input keyevent 4
sleep 2
save_view back
if ((capture>0));then
  adb shell pkill -INT screenrecord || true
  wait "$capture" || true
  if [[ "${STATION_AUDIO:-}" == yes ]];then
    kill -INT "$recorder" || true
    wait "$recorder" || true
  fi
  adb pull /sdcard/gestures.mp4 "$out/gestures.mp4" || true
fi
adb shell pidof "$pkg"
adb logcat -b events -d -s am_anr am_crash > "$out/events.log"
if grep -F "$pkg" "$out/events.log"; then exit 1; fi
for file in "$out"/*.xml;do
  echo "$(basename "$file")"
  grep -Eo 'text="[^"]+"' "$file" | head -6 || true
done
for probe in center enter button dpad;do
  grep -Fq 'Jogos' "$out/$probe.xml"
done
grep -Fq 'Projeto Grau 2' "$out/store.xml"
grep -Fq 'Controle' "$out/accessories.xml"
grep -Fq 'Jogos' "$out/back.xml"
