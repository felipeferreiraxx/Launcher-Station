#!/usr/bin/env bash
set -euo pipefail
base=app.launcherstation.mobile
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
function collect_images {
  for pic in "$@"; do
    if timeout 12 adb exec-out run-as "$base" cat "files/check-$pic.jpg" > "$RUNNER_TEMP/$pic.jpg" && file "$RUNNER_TEMP/$pic.jpg" | grep -q "JPEG image";then
      echo "FRAME $pic"
      base64 -w 3200 "$RUNNER_TEMP/$pic.jpg"
      echo END_FRAME
    fi
  done
}
failed=0
timeout 240 adb shell am instrument -w -r -e online yes "$base.test/$base.StationLab" | tee "$RUNNER_TEMP/online.log" || failed=1
grep -F STATION_ONLINE_PASS "$RUNNER_TEMP/online.log" || failed=1
collect_images library search editor
# Original, silent Station test game. Verify before use. Never save the game as a test artifact.
python3 - "$RUNNER_TEMP" <<'PY'
from pathlib import Path
import sys,urllib.request,hashlib
with urllib.request.urlopen("https://16.59.246.64/download/4c9d9438dc94a165dee5c632c9e836c9",timeout=20) as f:
    data=f.read(1048576)
if hashlib.sha256(data).hexdigest()!="52c8aad4755800034f9da5555560e1dcdbfa84482a458d120bb9f4fb964d5ba7":raise ValueError("test game unavailable")
for name in [b"PARAM.SFO;1",b"EBOOT.BIN;1",b"UMD_DATA.BIN;1"]:
    data=data.replace(bytes([len(name)])+name,bytes([len(name)-2])+name[:-2]+bytes(2))
if hashlib.sha256(data).hexdigest()!="c5447d69d62cd82d8ececa2e1148f9bd44be40e146686519fd1e5e9ef7e2a273":raise ValueError("fixture mismatch")
(Path(sys.argv[1])/"sprint.iso").write_bytes(data)
PY
adb shell am force-stop "$base"
adb shell "run-as $base sh -c 'mkdir -p files; cat > files/sprint.iso'" < "$RUNNER_TEMP/sprint.iso"
timeout 210 python3 -u checks/controller307.py "$base.test/$base.StationLab" | tee "$RUNNER_TEMP/reopen.log" || failed=1
grep -F STATION_REOPEN_PASS "$RUNNER_TEMP/reopen.log" || failed=1
collect_images pad1 pad2 pad3 physical touchback
if [[ $failed != 0 ]]; then
    timeout 10 adb logcat -d -s PPSSPPNativeActivity PpssppActivity ActivityTaskManager ActivityManager | grep -E 'app.launcherstation|shuttingDown|Calling|onDestroy|onResume|onPause|onCreate' | tail -55 || true
    timeout 10 adb logcat -b crash -d | tail -40 || true
    exit 1
fi
