#!/usr/bin/env bash
# On an isolated disposable AVD with the debug APK and test APK already installed.
set -euo pipefail
: "${ANDROID_SERIAL:?set a disposable Android emulator serial}"
test "$(adb shell getprop ro.kernel.qemu |tr -d '\r')" = 1
test -f "${1:?path to Station 0.19 pad.iso}"
echo "a57097399283a6a338ce0824b349a05fa2021211b4288a512d4edd75ad35a559  $1" | sha256sum -c -
pkg=app.launcherstation.mobile
adb shell run-as "$pkg" mkdir -p files
adb shell -T run-as "$pkg" sh -c "'cat > files/pad.iso'" < "$1"
trap 'adb shell run-as "$pkg" rm -f files/pad.iso' EXIT
adb shell am instrument -w -r -e pad yes -e presses 8 "$pkg.test/$pkg.StationLab"
