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
test -w /dev/kvm
image="system-images;android-$api;google_apis;x86_64"
sdkmanager "$image" "platforms;android-36" "build-tools;35.0.0" "platform-tools" "emulator"
gradle --no-daemon :app:assembleDebug :app:assembleDebugAndroidTest
export ANDROID_AVD_HOME="$(mktemp -d)" ANDROID_SERIAL=emulator-5580
out="app/build/reports/station/$ANDROID_SERIAL"
mkdir -p "$out"
echo no | avdmanager create avd --name station --package "$image"
emulator @station -port 5580 -accel on -no-window -no-boot-anim -no-audio -no-snapshot -gpu swiftshader_indirect -cores 2 -memory "$ram" > "$out/avd.log" 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true' EXIT
timeout 180 adb wait-for-device
for _ in {1..120}; do
  if [[ $(adb shell getprop sys.boot_completed | tr -d '\r') = 1 ]]; then break; fi
  sleep 2
done
adb shell input keyevent 82
adb shell wm size "$res"
adb shell wm density "$density"
adb shell settings put system screen_off_timeout 10800000
sleep 4
adb logcat -c
export SCREENS=yes
bash checks/device.sh
for screen in home settings library; do
  adb exec-out run-as app.launcherstation.mobile cat "files/$screen.png" > "$out/$screen.png"
  test -s "$out/$screen.png"
done
adb logcat -b events -d -s am_anr am_crash > "$out/events.log"
if grep -F 'app.launcherstation.mobile' "$out/events.log"; then exit 1; fi
