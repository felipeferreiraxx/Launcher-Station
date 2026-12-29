#!/usr/bin/env bash
# Verify side-by-side packages and the exact signed binary supplied for manual testing.
set -euo pipefail
out=$1
test "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1
base=app.launcherstation.mobile
pkg=$base.pilot3.r1
{
  adb install -r app/build/outputs/apk/debug/app-debug.apk
  adb install -r packages/Station-3.0.1.apk
  adb shell pm path "$base" | grep 'package:'
  adb shell pm path "$pkg" | grep 'package:'
  adb shell am start -W -n "$pkg/$base.MainActivity"
  sha256sum packages/Station-3.0.1.apk
} | tee "$out/parallel.txt"
sleep 7
adb shell dumpsys activity activities > "$out/tasks.txt"
grep -Fm1 "$pkg/" "$out/tasks.txt"
adb exec-out screencap -p > "$out/parallel-login.png"
adb shell input keyevent KEYCODE_DPAD_CENTER
sleep 2
adb shell input keyevent KEYCODE_DPAD_RIGHT
sleep 1
adb shell input keyevent KEYCODE_DPAD_LEFT
sleep 1
adb exec-out screencap -p > "$out/parallel-home.png"
adb shell dumpsys gfxinfo "$pkg" framestats > "$out/parallel-graphics.log"
adb shell dumpsys meminfo "$pkg" > "$out/parallel-memory.log"
adb shell pidof "$pkg"
adb shell am force-stop "$pkg"
