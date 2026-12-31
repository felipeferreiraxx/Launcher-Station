# Both the archived 3.0.1 reruns and the new signed pilot use the same emulator lab.
if [[ -f packages/Station-3.0.4.apk ]]; then
  pkg=app.launcherstation.mobile.pilot3.r4
  apk=packages/Station-3.0.4.apk
elif [[ -f packages/Station-3.0.3.apk ]]; then
  pkg=app.launcherstation.mobile.pilot3.r3
  apk=packages/Station-3.0.3.apk
elif [[ -f packages/Station-3.0.2.apk ]]; then
  pkg=app.launcherstation.mobile.pilot3.r2
  apk=packages/Station-3.0.2.apk
else
  pkg=app.launcherstation.mobile.pilot3.r1
  apk=packages/Station-3.0.1.apk
fi
test -s "$apk"
