#!/usr/bin/env bash
set -euo pipefail
base=app.launcherstation.mobile
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

if [[ -f "$RUNNER_TEMP/private.iso" ]];then
  export LOCAL_DISC=yes
  disc="$RUNNER_TEMP/private.iso"
else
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
  disc="$RUNNER_TEMP/sprint.iso"
fi
adb shell am force-stop "$base"
adb shell "run-as $base sh -c 'mkdir -p files; cat > files/pair.iso'" < "$disc"
trap 'adb logcat -d -s StationPair AndroidRuntime | tail -55; adb shell am force-stop app.launcherstation.mobile' EXIT
timeout 240 python3 -u checks/duo308.py "$base.test/$base.StationLab" | tee "$RUNNER_TEMP/duo.log"
grep STATION_PAIR_PASS "$RUNNER_TEMP/duo.log"
