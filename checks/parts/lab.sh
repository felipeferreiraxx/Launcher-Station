#!/usr/bin/env bash
set -euo pipefail
[[ "${GITHUB_ACTIONS:-}" == true ]]
mkdir -p app/src/debug/res/{raw,xml}
openssl req -x509 -newkey rsa:2048 -nodes -days 1 -keyout "$RUNNER_TEMP/lab312.key" \
  -out app/src/debug/res/raw/lab312.crt -subj '/CN=127.0.0.1' -addext 'subjectAltName=IP:127.0.0.1' 2>/dev/null
cat > app/src/debug/AndroidManifest.xml <<'XML'
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application android:networkSecurityConfig="@xml/lab312" />
</manifest>
XML
cat > app/src/debug/res/xml/lab312.xml <<'XML'
<network-security-config>
    <base-config><trust-anchors><certificates src="@raw/lab312"/></trust-anchors></base-config>
</network-security-config>
XML
# The test app is never distributed. Only the test hostname changes in this checkout.
python3 - <<'PY'
from pathlib import Path
p=Path('app/src/main/java/app/launcherstation/mobile/StationCatalog.java')
s=p.read_text()
assert s.count('new URL(url)')==1
p.write_text(s.replace('new URL(url)','new URL(url.replace("https://catalog.invalid/","https://127.0.0.1:9831/"))'))
PY
sudo apt-get update -qq
sudo apt-get install -y --no-install-recommends xorriso
python3 checks/probe309.py
# This is a synthetic ISO9660 filesystem and a timing loop with no game code or media.
export STREAM_API="${1:-34}"
if [[ "$STREAM_API" == 35 ]];then
  # Exercise only the model selection branch on the Android 15 emulator. Its GPU remains virtual.
  sed -i 's/Ps2Mode.g34(android.os.Build.MODEL)/Ps2Mode.g34("moto g34 5G")/g' app/src/main/java/app/launcherstation/mobile/{PairMenu,Ps2Player}.java
fi
python3 - <<'PY'
import os,struct
from pathlib import Path
b=Path("app/src/androidTest/assets/lab309.iso").read_bytes()
assert b.count(b"STTN_309.00")>=2
b=b.replace(b"STTN_309.00",b"SLUS_216.78")
data=None
if os.environ["STREAM_API"]=="35":
    # Make the real emulator's loader seek beyond 2 GiB for the test ELF.
    b=bytearray(b)
    sec=2048
    def u32(pos):return struct.unpack_from("<I",b,pos)[0]
    def dual(pos,x):b[pos:pos+8]=struct.pack("<I",x)+struct.pack(">I",x)
    root=16*sec+156
    at=u32(root+2)*sec
    end=at+u32(root+10)
    while at<end:
        n=b[at]
        if n==0:at=(at//sec+1)*sec;continue
        if b[at+33:at+33+b[at+32]].rstrip(b";1")==b"SLUS_216.78":
            old=u32(at+2)*sec
            size=u32(at+10)
            data=b[old:old+size]
            assert data.startswith(b"\x7fELF")
            b[old:old+size]=b'\0'*size
            dest=2148532224
            dual(at+2,dest//sec)
            dual(16*sec+80,3020816384//sec)
            break
        at+=n
    assert data
with Path("lab312.iso").open("wb") as f:
    f.write(b)
    f.truncate(3020816384)
    if data:
        f.seek(dest)
        f.write(data)
PY
gradle --max-workers=2 -PstationOrigin=https://catalog.invalid :app:assembleDebug
python3 -u checks/parts/server.py > "$RUNNER_TEMP/requests" 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true; tail -50 "$RUNNER_TEMP/requests"' EXIT
sudo chmod a+rw /dev/kvm
SESSION=bt3 STREAM_312=yes bash checks/avd.sh "${1:-34}"
