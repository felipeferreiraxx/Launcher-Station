#!/usr/bin/env bash
# Only for a fresh, disposable AVD. Record the signed build, then instrument its debug sibling.
set -euo pipefail
api=$1 out=$2
test "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1
source checks/pilot-version.sh
[[ "$pkg" == app.launcherstation.mobile.pilot3.r3 || "$pkg" == app.launcherstation.mobile.pilot3.r4 ]]
base=app.launcherstation.mobile
activity="$pkg/$base.MainActivity"
sha256sum "$apk" | tee "$out/binary.txt"
adb install -r "$apk"
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
adb shell settings put system sound_effects_enabled 0
adb shell settings put global animator_duration_scale 1
adb shell svc wifi disable
adb shell svc data disable
adb shell media volume --stream 3 --set 11 --get >"$out/volume.txt" || true
sleep 3
dump_ui(){
  local name=$1
  for attempt in 1 2 3;do
    adb shell rm -f /sdcard/station.xml
    if timeout 18 adb shell uiautomator dump --compressed /sdcard/station.xml >/dev/null &&
        adb exec-out cat /sdcard/station.xml > "$out/$name.xml" &&
        grep -Fq '<hierarchy' "$out/$name.xml";then return 0;fi
    sleep 2
  done
  return 1
}
mark(){
  local size=0
  if [[ -s "$out/qemu.wav" ]];then size="$(stat -c %s "$out/qemu.wav")";fi
  echo "$1 $(date +%s.%N) $size" | tee -a "$out/sync.txt"
}
for mode in touch controller keyboard;do
  adb shell am force-stop "$pkg"
  adb shell am start -W -n "$activity"
  sleep 6
  dump_ui "before-$mode"
  grep -Fq 'Quem está jogando' "$out/before-$mode.xml"
  if [[ "$mode" == touch ]];then
    read -r x y < <(python3 - "$out/before-touch.xml" <<'PY'
import re,sys,xml.etree.ElementTree as ET
root=ET.parse(sys.argv[1])
node=next(n for n in root.iter("node") if n.get("content-desc")=="Jogador 1" and n.get("clickable")=="true")
x,y,X,Y=map(int,re.findall(r"\d+",node.get("bounds")))
print((x+X)//2,(y+Y)//2)
PY
)
    adb exec-out screencap -p > "$out/chooser.png"
    if [[ "$api" == 29 ]];then
      mark start
      adb shell screenrecord --size 1280x720 --bit-rate 9500000 --time-limit 24 /sdcard/entry.mp4 >"$out/recorder.log" 2>&1 &
      cap=$!
      sleep 1.5
    fi
    mark touch
    adb shell input tap "$x" "$y"
    if [[ "$api" == 29 ]];then
      sleep 2.5
      adb shell input gamepad keyevent 22
      sleep .8
      adb shell input gamepad keyevent 21
      sleep 1
      adb shell pkill -INT screenrecord || true
      wait "$cap" || true
      mark stop
      adb pull /sdcard/entry.mp4 "$out/entry.mp4"
      test -s "$out/entry.mp4"
    else
      sleep 2.5
    fi
  elif [[ "$mode" == controller ]];then
    adb shell input gamepad keyevent 96 96 96
    sleep 2.5
  else
    adb shell input keyboard keyevent 66
    sleep .60
    adb exec-out screencap -p > "$out/arrival.png"
    sleep 2
  fi
  dump_ui "after-$mode"
  grep -Fq 'Jogos' "$out/after-$mode.xml"
  grep -Fq 'Perfil local · Jogador 1' "$out/after-$mode.xml"
  echo "Signed pilot passed: $mode on API $api" | tee -a "$out/pilot.txt"
done
adb exec-out screencap -p > "$out/home.png"
adb shell dumpsys gfxinfo "$pkg" framestats >"$out/frames.txt"
adb shell am force-stop "$pkg"
if [[ "$api" == 29 ]]; then
  # Keep only the section containing the pilot audio. The emulated device has no microphone input here.
  cp "$out/qemu.wav" "$out/pilot.wav"
fi
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -r -e login yes "$base.test/$base.StationLab" | tee "$out/device.txt"
grep -F STATION_LOGIN_PASS "$out/device.txt"
adb exec-out run-as "$base" cat files/entry.png > "$out/lab.png"
# Verify the choice is on disk, independently of the Activity's current state.
adb exec-out run-as "$base" cat shared_prefs/players.xml | grep -F 'name="automatic" value="true"' | tee "$out/preference.txt"
adb shell am force-stop "$base"
adb shell am start -W -n "$base/.MainActivity"
sleep 4
for attempt in 1 2 3;do
  dump_ui automatic
  if grep -Fq 'Perfil local · Luna' "$out/automatic.xml";then break;fi
  sleep 2
done
grep -Fq 'Perfil local · Luna' "$out/automatic.xml"
grep -Fq 'Jogos' "$out/automatic.xml"
if [[ "$api" == 29 && "${SAMPLE_PREVIEW:-no}" == yes ]];then
  adb shell am force-stop "$base"
  adb shell am instrument -w -r -e sample yes "$base.test/$base.StationLab" | tee "$out/preview.txt"
  grep -F STATION_SAMPLE_PASS "$out/preview.txt"
  for item in frames.zip before-entry.png after-entry.png;do
    adb exec-out run-as "$base" cat "files/$item" > "$out/$item"
  done
  unzip -tq "$out/frames.zip"
fi
adb logcat -b events -d -s am_anr am_crash > "$out/events.log"
if grep -F "$base" "$out/events.log";then exit 1;fi
echo "Automatic login passed on API $api"
