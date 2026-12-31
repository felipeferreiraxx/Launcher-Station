#!/usr/bin/env bash
set -euo pipefail
# Compile once. All test devices install the same signed APK, alongside the instrumented build.
mkdir -p packages
run_gradle() {
  local delay
  for delay in 0 30 90; do
    sleep "$delay"
    if gradle --max-workers=2 "$@"; then return 0; fi
  done
  return 1
}
run_gradle -PstationOrigin=https://catalog.invalid :app:assembleDebug :app:assembleDebugAndroidTest
tar -cf packages/lab.tar app/build/outputs/apk/debug/app-debug.apk app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
run_gradle -Ppilot3 :app:assembleRelease
cp app/build/outputs/apk/release/app-release.apk packages/Station-3.0.4.apk
python3 checks/verify_apk.py packages/Station-3.0.4.apk --pilot
(cd packages; sha256sum Station-3.0.4.apk lab.tar > SHA256SUMS)
