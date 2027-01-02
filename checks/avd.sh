#!/usr/bin/env bash
# Disposable Linux runner with Android SDK, Java 17, Gradle 8.13 and KVM.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ANDROID_HOME:?Android SDK required}"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$PATH"
api=${1:?Android API level}
case "$api" in
  29) res=720x1280; density=240; ram=2048 ;;
  30) res=1080x1920; density=360; ram=3072 ;;
  31) res=1080x2400; density=420; ram=4096 ;;
  33) res=1440x2560; density=480; ram=6144 ;;
  34) res=1200x1920; density=280; ram=4096 ;;
  35) res=2160x3840; density=720; ram=6144 ;;
  36) res=1080x2400; density=420; ram=4096 ;;
  *) exit 2 ;;
esac
case "${SESSION:-}" in
  bt3) res=720x1600; density=280; ram=3072 ;;
  online306|duo308) res=720x1280; density=240; ram=3072 ;;
  bench360) res=360x640; density=120; ram=3072; STATION_GPU=swiftshader ;;
  bench432) res=432x768; density=144; ram=3072; STATION_GPU=swangle ;;
  bench720) res=720x1280; density=240; ram=3072 ;;
  bench540) res=540x960; density=180; ram=3072; STATION_GPU=swangle ;;
  bench480) res=480x854; density=160; ram=3072; STATION_GPU=swiftshader ;;
  benchMesa|benchMesaHD|benchMesaSD)
    res=540x960; density=180; ram=3072; STATION_GPU=host
    if [[ "$SESSION" == benchMesaHD ]];then res=720x1280; density=240;fi
    if [[ "$SESSION" == benchMesaSD ]];then res=432x768; density=144;fi
    export LIBGL_ALWAYS_SOFTWARE=1 DISPLAY=:91
    Xvfb :91 -screen 0 1280x1024x24 -nolisten tcp >/tmp/xvfb-station.log 2>&1 & ;;
esac
test -w /dev/kvm
# Select the GLES backend independently of guest display dimensions.
case "$api" in
  33|34|35|36) default_gpu=swangle ;;
  *) default_gpu=swiftshader ;;
esac
gpu=${STATION_GPU:-$default_gpu}
case "$gpu" in swiftshader|swangle|lavapipe|host|software) ;; *) exit 2 ;; esac
echo "API $api, $res, $density dpi, $ram MiB, GPU $gpu"
image="system-images;android-$api;google_apis;x86_64"
packages=("$image" "platforms;android-36" "build-tools;35.0.0")
if ! command -v emulator >/dev/null; then packages+=("emulator"); fi
if ! command -v adb >/dev/null; then packages+=("platform-tools"); fi
for attempt in 1 2 3; do
  if sdkmanager "${packages[@]}"; then break; fi
  if [[ "$attempt" == 3 ]]; then exit 1; fi
  sleep 10
done
if [[ "${SIGNED_314:-}" == yes ]]; then
  python3 checks/verify_apk.py pilot/Station-3.0.14.apk --pilot --bt3 --previous pilot/previous.apk
elif [[ "${SIGNED_313:-}" == yes ]]; then
  python3 checks/verify_apk.py pilot/Station-3.0.13.apk --pilot --bt3 --previous pilot/previous.apk
elif [[ "${SIGNED_312:-}" == yes ]]; then
  python3 checks/verify_apk.py pilot/Station-3.0.12.apk --pilot --bt3 --previous pilot/previous.apk
elif [[ "${STREAM_312:-}" == yes ]];then
  test -s app/build/outputs/apk/debug/app-debug.apk
elif [[ "${LEGACY_311:-}" == yes ]];then
  python3 checks/verify_apk.py pilot/Station-3.0.11.apk --pilot --bt3
elif [[ "${SIGNED_311:-}" == yes ]]; then
  python3 checks/verify_apk.py pilot/Station-3.0.11.apk --pilot --bt3 --previous pilot/previous.apk
elif [[ "${SIGNED_310:-}" == yes ]]; then
  python3 checks/verify_apk.py pilot/Station-3.0.10-BT3.apk --pilot --bt3
elif [[ "${SIGNED_309:-}" == yes ]]; then
  python3 checks/verify_apk.py pilot/Station-3.0.9-BT3.apk --pilot --bt3
elif [[ "${PREBUILT:-no}" != yes ]]; then
  gradle --no-daemon --max-workers=2 -PstationOrigin=https://catalog.invalid :app:assembleDebug :app:assembleDebugAndroidTest
else
  tar -xf packages/lab.tar
  (cd packages && sha256sum -c SHA256SUMS)
fi
export ANDROID_AVD_HOME="$(mktemp -d)" ANDROID_SERIAL=emulator-5580
out="app/build/reports/station/$ANDROID_SERIAL"
mkdir -p "$out"
echo no | avdmanager create avd --name station --package "$image"
config="$ANDROID_AVD_HOME/station.avd/config.ini"
physical=$res
if [[ "${CALM_BOOT:-no}" == yes ]];then
  physical=720x1280
  if ((density>=600));then physical=1080x1920;fi
fi
sed -i -E '/^(hw.lcd.(height|width|density)|skin.(name|path)|hw.gpu.(mode|enabled)|hw.ramSize|hw.device.name|hw.device.hash2) *=/d' "$config"
cat >>"$config" <<EOF
hw.lcd.width=${physical%x*}
hw.lcd.height=${physical#*x}
hw.lcd.density=$density
hw.ramSize=$ram
skin.name=$physical
skin.path=$physical
hw.gpu.enabled=yes
hw.gpu.mode=$gpu
EOF
if [[ "${SESSION:-}" == bt3 ]];then
  sed -i '/^disk.dataPartition.size/d' "$config"
  if [[ "${SIGNED_313:-}" == yes || "${SIGNED_314:-}" == yes ]];then echo 'disk.dataPartition.size=8192M' >> "$config";elif [[ "${SIGNED_311:-}" == yes || "${SIGNED_312:-}" == yes ]];then echo 'disk.dataPartition.size=4608M' >> "$config";else echo 'disk.dataPartition.size=2048M' >> "$config";fi
fi
audio=(-no-audio)
if [[ "${SESSION:-}" == bench* || "${SESSION:-}" == sound || ( "${SESSION:-}" == login && "$api" == 29 ) ]]; then
  audio=()
  export QEMU_AUDIO_DRV=wav QEMU_WAV_PATH="$PWD/$out/qemu.wav"
elif [[ "${STATION_AUDIO:-}" == yes ]]; then
  audio=()
  export QEMU_AUDIO_DRV=pa PULSE_SINK=station
fi
feature=-Vulkan
if [[ "${VK_310:-}" == yes ]];then feature=Vulkan;fi
emulator @station -port 5580 -accel on -no-window -no-boot-anim "${audio[@]}" -no-snapshot -gpu "$gpu" -feature "$feature" -cores 2 -memory "$ram" > "$out/avd.log" 2>&1 &
pid=$!
cleanup() {
  if [ "$?" != 0 ]; then
    tail -25 "$out/avd.log"
    timeout 10 adb logcat -b crash -d | tail -60 || true
    timeout 10 adb logcat -b events -d -s am_anr am_crash | tail -25 || true
    timeout 10 adb exec-out screencap -p > "$out/failure.png" || true
  fi
  kill "$pid" 2>/dev/null || true
}
trap cleanup EXIT
timeout 180 adb wait-for-device
for _ in {1..120}; do
  if [[ $(adb shell getprop sys.boot_completed | tr -d '\r') = 1 ]]; then break; fi
  sleep 2
done
adb shell input keyevent 82
# A newly provisioned image may put Android's fullscreen coaching overlay above the app.
adb shell settings put secure immersive_mode_confirmations confirmed
if [[ "${CALM_BOOT:-no}" == yes ]];then
  sleep 18
  adb shell dumpsys window windows | grep -iE 'mCurrentFocus|not responding' > "$out/before-size.txt" || true
  adb shell wm size "$res"
  sleep 16
  adb shell dumpsys window windows | grep -iE 'mCurrentFocus|not responding' > "$out/after-size.txt" || true
  adb logcat -b events -d -s am_anr am_crash > "$out/boot-events.log"
  if grep -Fq 'com.google.android.apps.nexuslauncher' "$out/boot-events.log"; then
    adb shell am force-stop com.google.android.apps.nexuslauncher
    adb shell input keyevent KEYCODE_HOME
    sleep 10
  fi
fi
adb shell wm size | tee "$out/display.txt"
adb shell wm density | tee -a "$out/display.txt"
grep -F "$res" "$out/display.txt"
grep -F "density: $density" "$out/display.txt"
if [[ "${VK_310:-}" == yes ]];then
  adb shell setprop debug.hwui.renderer skiagl
  adb shell pm list features | grep -i vulkan || true
  grep -iE 'vulkan|lavapipe|graphics backend|gpu mode' "$out/avd.log" | head -32 || true
fi
adb shell settings put system screen_off_timeout 10800000
sleep 4
adb logcat -c
if [[ "${SESSION:-}" == bt3 ]];then
  if [[ "${SIGNED_314:-}" == yes ]];then
    python3 -u checks/signing/upgrade314.py
    if [[ "${OFFLINE_DRAW:-}" == yes ]];then python3 -u checks/signing/local-load314.py;fi
    if [[ "${TEST_LOCAL_DISC:-}" == 314 ]];then python3 -u checks/duel/continuous314.py;fi
    exit 0
  fi
  if [[ "${SIGNED_313:-}" == yes ]];then
    python3 -u checks/signing/upgrade313.py
    if [[ "${TEST_LOCAL_DISC:-}" == 313 ]];then python3 -u checks/duel/local.py;fi
    exit 0
  fi
  if [[ "${SIGNED_312:-}" == yes ]];then bash checks/signing/upgrade312.sh;exit 0;fi
  if [[ "${STREAM_312:-}" == yes ]];then python3 -u checks/parts/test.py;exit 0;fi
  if [[ "${COPY_311:-}" == yes ]];then python3 -u checks/migration/verify.py;exit 0;fi
  if [[ "${LEGACY_311:-}" == yes ]];then python3 -u checks/signing/legacy.py;exit 0;fi
  if [[ "${SIGNED_311:-}" == yes ]];then bash checks/signing/upgrade.sh;exit 0;fi
  if [[ "${SIGNED_310:-}" == yes ]];then bash checks/install310.sh;exit 0;fi
  if [[ "${VK_310:-}" == yes ]];then bash checks/vk310.sh;exit 0;fi
  if [[ "${RESUME_310:-}" == yes ]];then bash checks/recover310.sh;exit 0;fi
  if [[ "${SCREEN_310:-}" == yes ]];then bash checks/screen310.sh;exit 0;fi
  if [[ "${SIGNED_309:-}" == yes ]];then bash checks/install309.sh;exit 0;fi
  if [[ "${REPEAT_PS2:-}" == yes ]];then bash checks/roundtrip309.sh;else bash checks/bt3.sh;fi
  exit 0
fi
if [[ "${SESSION:-}" == duo308 ]];then
  bash checks/duo308.sh
  exit 0
fi
if [[ "${SESSION:-}" == online306 ]];then
  bash checks/online306.sh
  exit 0
fi
if [[ "${PREBUILT:-no}" == yes ]]; then
  if [[ "${SESSION:-}" == bench* ]]; then
    python3 -u checks/measure-login.py "$out" | tee "$out/measurement.log"
    exit 0
  fi
  if [[ "${SESSION:-}" == controls ]]; then
    bash checks/pilot.sh "$out"
    adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
    base=app.launcherstation.mobile
    adb shell am instrument -w -r -e controls yes "$base.test/$base.StationLab" | tee "$out/controls.txt"
    grep -F STATION_CONTROLS_PASS "$out/controls.txt"
    for screen in PSP PS2 RACE;do
      adb exec-out run-as "$base" cat "files/pad-$screen.png" > "$out/pad-$screen.png"
      test -s "$out/pad-$screen.png"
      if [[ "$api" == 29 && "$screen" != RACE ]];then
        adb exec-out run-as "$base" cat "files/pad-$screen.jpg" > "$out/pad-$screen.jpg"
        echo "::group::Miniatura do controle $screen em cenário sintético"
        base64 -w 512 "$out/pad-$screen.jpg" | sed "s/^/PAD-$screen /"
        echo "::endgroup::"
      fi
    done
    exit 0
  fi
  if [[ "${SESSION:-}" == login ]]; then
    bash checks/login3.sh "$api" "$out"
    exit 0
  fi
  if [[ "${SESSION:-}" == devices ]]; then
    python3 -u checks/acessorios3.py "$out" | tee "$out/devices.log"
    exit 0
  fi
  if [[ "${SESSION:-}" == frames ]]; then
    python3 -u checks/fluidez3.py "$out" | tee "$out/frames.log"
    exit 0
  fi
  if [[ "${SESSION:-}" == sound ]]; then
    bash checks/som3.sh "$out" | tee "$out/audio.log"
    exit 0
  fi
  if [[ "${SESSION:-}" == input ]]; then
    bash checks/pilot-input.sh "$api" "$out"
    exit 0
  fi
  bash checks/pilot.sh "$out"
fi
if [[ -n "${SESSION:-}" ]]; then
  bash checks/session.sh "$SESSION" "$out"
  exit 0
fi
export SCREENS=yes
bash checks/device.sh
for screen in home settings library; do
  adb exec-out run-as app.launcherstation.mobile cat "files/$screen.png" > "$out/$screen.png"
  python3 - "$out/$screen.png" "$res" <<'PYTHON'
import sys,struct
with open(sys.argv[1],'rb') as f:header=f.read(24)
assert header.startswith(b'\x89PNG')
w,h=struct.unpack('>II',header[16:24])
print(sys.argv[1],w,h)
assert [h,w]==list(map(int,sys.argv[2].split('x')))
PYTHON
done
adb logcat -b events -d -s am_anr am_crash > "$out/events.log"
grep -Fm1 "installed game detected" "$out/device.txt"
grep -F "synthetic catalog" "$out/device.txt"
adb shell am start -W -n app.launcherstation.mobile/.MainActivity
sleep 5
adb shell dumpsys gfxinfo app.launcherstation.mobile framestats > "$out/graphics.log"
adb shell dumpsys meminfo app.launcherstation.mobile > "$out/memory.log"
if [[ "${STRESS:-no}" == yes ]]; then
  grep -F "143 launches with return" "$out/device.txt"
  test "$(grep -c 'installed game detected' "$out/device.txt")" = 143
elif [[ "${SOAK:-0}" == 0 ]]; then
  adb logcat -d -s StationFixture | tee "$out/game-cycle.txt"
  test "$(grep -c 'fixture created' "$out/game-cycle.txt")" = 1
fi
if grep -F 'app.launcherstation.mobile' "$out/events.log"; then exit 1; fi
