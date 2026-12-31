#!/bin/bash
set -euo pipefail
export LC_ALL=C.UTF-8
api=$1
mkdir -p out
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$PATH"
export ANDROID_AVD_HOME="$RUNNER_TEMP/avd"
mkdir -p "$ANDROID_AVD_HOME"
export ANDROID_SERIAL=emulator-5580
image="system-images;android-$api;google_apis;x86_64"
sdkmanager "$image" "platforms;android-36" "build-tools;35.0.0" "emulator" "platform-tools" > "$RUNNER_TEMP/sdk.log" || { tail "$RUNNER_TEMP/sdk.log"; exit 1; }
echo no | avdmanager create avd -n station -k "$image"
cfg="$ANDROID_AVD_HOME/station.avd/config.ini"
sed -i -E '/^(hw.lcd.(height|width|density)|skin.(name|path)|hw.gpu.(mode|enabled)|hw.ramSize|hw.device.name|hw.device.hash2) *=/d' "$cfg"
cat >>"$cfg" <<EOF
hw.lcd.width=720
hw.lcd.height=1280
hw.lcd.density=240
hw.ramSize=2600
skin.name=720x1280
skin.path=720x1280
hw.gpu.enabled=yes
hw.gpu.mode=swiftshader
EOF
(
 curl --retry 3 -fsSL https://downloads.gradle.org/distributions/gradle-8.13-bin.zip -o "$RUNNER_TEMP/gradle.zip"
 echo "20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78  $RUNNER_TEMP/gradle.zip" | sha256sum -c -
 unzip -q "$RUNNER_TEMP/gradle.zip" -d "$RUNNER_TEMP"
 git init -q client
 git -C client fetch --depth=1 https://github.com/felipeferreiraxx/Launcher-Station.git dbaa16ea4ecf14be92d30cc2d5e6d3b848d2167f
 cd client
 git checkout -q --detach FETCH_HEAD
 python3 ../pilot.py
 "$RUNNER_TEMP/gradle-8.13/bin/gradle" --max-workers=2 --no-daemon -Ppilot3 :app:assembleRelease
 python3 checks/verify_apk.py app/build/outputs/apk/release/app-release.apk --pilot
) &
build=$!
emulator @station -port 5580 -accel on -no-window -no-boot-anim -no-audio -no-snapshot -gpu swiftshader -feature -Vulkan -cores 2 -memory 2600 >out/emulator.log 2>&1 &
em=$!
trap 'kill "$em" || true' EXIT
timeout 180 adb wait-for-device
for i in {1..120}; do if [[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]];then break;fi;sleep 2;done
adb shell input keyevent 82
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell settings put system screen_off_timeout 1800000
adb shell settings put global heads_up_notifications_enabled 0
adb shell getprop ro.build.version.release
wait "$build"
unzip -Z1 client/app/build/outputs/apk/release/app-release.apk | grep '^lib/' | head -30
adb shell getprop ro.product.cpu.abilist
adb install client/app/build/outputs/apk/release/app-release.apk
adb logcat -c
function previews { for pic in out/*.png; do if [ -f "$pic" ] && command -v convert >/dev/null; then echo "PREVIEW $pic"; convert "$pic" -resize 600x -quality 77 jpg:- | base64 -w 5000; echo PREVIEW_END; fi; done; }
if ! python3 -u steps.py "$api" | tee out/test.txt; then
 adb exec-out screencap -p >out/failure.png || true
 adb logcat -d -b crash | tail -100 >out/errors.txt
 previews || true
 exit 1
fi
previews || true