#!/usr/bin/env bash
# Isolated Google APIs AVD only. No physical phone and no data pulled from a user's device.
set -euxo pipefail
[[ "${GITHUB_ACTIONS:-}" == true && "$ANDROID_SERIAL" == emulator-5580 ]]
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
[[ "$(adb shell getprop ro.debuggable | tr -d '\r')" == 1 ]]
pkg=app.launcherstation.mobile.station.bt3
target="$pkg/app.launcherstation.mobile.MainActivity"
adb shell cmd connectivity airplane-mode enable
adb shell svc wifi disable
adb shell svc data disable
adb shell settings get global airplane_mode_on | grep -q '^1'
adb root
adb wait-for-device
test "$(adb shell id -u | tr -d '\r')" = 0
if adb shell pm list packages | tr -d '\r' | grep -Fx "package:$pkg";then exit 1;fi
adb install pilot/previous.apk
adb shell am start -W -n "$target" | grep -F 'Status: ok'
sleep 6
adb shell am force-stop "$pkg"
adb shell pm grant "$pkg" android.permission.POST_NOTIFICATIONS
base=/data/user/0/$pkg
uid="$(adb shell stat -c %u "$base" | tr -d '\r')"
[[ "$uid" =~ ^[0-9]+$ && "$uid" -ge 10000 ]]
folder="$base/no_backup/psp-0"
file=31103110-0000-0000-0000-000000000001.ps2.iso
item=@file.ps2.iso.store.31103110311031103110311031103110
pref="$base/shared_prefs/library.xml"
# A sparse placeholder matching the byte count of the reported download. It has no executable data.
adb shell "mkdir -p '$folder' '$base/shared_prefs' && cd '$folder' && printf 'STATION_TEST_BEGIN' > '$file' && truncate -s 3020816367 '$file' && printf 'STATION_TEST_END!' >> '$file'"
cat > "$RUNNER_TEMP/library.xml" <<XML
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
<string name="doc.$item">station:psp/$file</string>
<string name="label.$item">Arquivo de teste 311</string>
<boolean name="add.$item" value="true" />
<boolean name="pin.$item" value="true" />
<long name="downloaded.$item" value="102030" />
<string name="last">$item</string>
</map>
XML
adb push "$RUNNER_TEMP/library.xml" "$pref"
adb shell "chown $uid:$uid '$base/no_backup' '$folder' '$folder/$file' '$base/shared_prefs' '$pref' && restorecon -R '$base/no_backup' '$base/shared_prefs'"
verify(){
    test "$(adb shell stat -c %u "$base" | tr -d '\r')" = "$uid"
    test "$(adb shell stat -c %s "$folder/$file" | tr -d '\r')" = 3020816384
    test "$(adb exec-out head -c 18 "$folder/$file")" = STATION_TEST_BEGIN
    test "$(adb exec-out tail -c 17 "$folder/$file")" = 'STATION_TEST_END!'
    adb exec-out cat "$pref" | grep -F "station:psp/$file"
}
verify
before="$(adb shell stat -c %i "$folder/$file" | tr -d '\r')"
adb shell dumpsys package "$pkg" | grep -F 'versionCode=41 '
adb install -r pilot/Station-3.0.12.apk
adb shell dumpsys package "$pkg" | grep -F 'versionCode=42 '
adb shell dumpsys package "$pkg" | grep -F 'android.permission.POST_NOTIFICATIONS: granted=true'
verify
adb logcat -c
for step in 1 2;do
  adb shell am start -W -n "$target" | grep -F 'Status: ok'
  sleep 9
  adb shell pidof "$pkg"
  adb shell input keyevent KEYCODE_HOME
  sleep 1
done
verify
test "$(adb shell stat -c %i "$folder/$file" | tr -d '\r')" = "$before"
if adb logcat -d -b events -s am_anr am_crash | grep -F "$pkg";then exit 1;fi
echo "STATION_312_UPGRADE_OK versions=41,42 no_uninstall=1 uid=preserved file=3020816384 sparse=1 inode=preserved metadata=preserved notifications=granted offline=1"
