#!/usr/bin/env bash
# Only synthetic, disposable AVD output. No host input, microphone or credentials.
set -euo pipefail
out=$1
test "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1
pkg=app.launcherstation.mobile.pilot3.r1
activity="$pkg/app.launcherstation.mobile.MainActivity"
sha256sum packages/Station-3.0.1.apk | tee "$out/binary.txt"
adb install -r packages/Station-3.0.1.apk
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
adb shell settings put system sound_effects_enabled 0
adb shell svc wifi disable
adb shell svc data disable
adb shell media volume --stream 3 --set 11 --get | tee "$out/volume.txt" || true
sleep 4
mark(){
  local size=0
  if test -f "$QEMU_WAV_PATH";then size="$(stat -c %s "$QEMU_WAV_PATH")";fi
  echo "$1 $(date +%s.%N) $size" | tee -a "$out/sync.txt"
}
mark start
adb shell screenrecord --size 1280x720 --bit-rate 4800000 --time-limit 95 /sdcard/output.mp4 >"$out/recorder.log" 2>&1 &
capture=$!
sleep 1
mark launch
adb shell am start -W -n "$activity"
sleep 6
mark profile
adb shell input dpad keyevent 23
sleep 3
mark homepage
adb shell dumpsys audio >"$out/playing.txt"
for k in 22 22 22 21 21 21; do
  mark "$k"
  adb shell input gamepad keyevent "$k"
  sleep 0.8
done
adb shell input tap 415 43
sleep 3
mark store
adb exec-out screencap -p > "$out/store.png"
adb shell input tap 104 43
sleep 2
adb shell input tap 1001 43
sleep 3
mark settings
adb shell input keyevent 4
sleep 2
adb shell pkill -INT screenrecord || true
wait "$capture" || true
mark stop
adb shell input keyevent 3
sleep 4
mark paused
adb shell dumpsys audio >"$out/paused.txt"
sleep 3
mark resume
adb shell am start -W -n "$activity"
sleep 5
mark resumed
adb shell dumpsys audio >"$out/resumed.txt"
adb shell am force-stop "$pkg"
sleep 3
mark end
adb pull /sdcard/output.mp4 "$out/output.mp4"
adb logcat -b events -d -s am_anr am_crash > "$out/events.log"
if grep -F "$pkg" "$out/events.log";then exit 1;fi
test -s "$QEMU_WAV_PATH"
python3 - "$out" <<'PY'
from pathlib import Path
import sys,struct,array,math
path=Path(sys.argv[1])
points={key:int(size) for key,ts,size in [line.split() for line in (path/'sync.txt').read_text().splitlines()]}
data=(path/'qemu.wav').read_bytes()
assert data[:4]==b'RIFF' and data[8:12]==b'WAVE'
nch,hz,bps=struct.unpack_from('<HII',data,22)
assert struct.unpack_from('<H',data,34)[0]==16 and bps==nch*hz*2
def level(left,right):
    samples=array.array('h',data[points[left]:points[right]])
    assert samples
    avg=(sum(s*s for s in samples)/len(samples))**.5
    print(left,right,'RMS',round(avg,2),'peak',max(map(abs,samples)))
    return avg
print('Audio',nch,hz,bps)
menu=level('homepage','store')
paused=level('paused','resume')
resumed=level('resume','resumed')
assert menu>2 and resumed>2 and paused<min(resumed,menu)*.1
print('STATION_AUDIO_PASS')
PY
