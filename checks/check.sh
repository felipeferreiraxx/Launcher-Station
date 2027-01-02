#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -d "$out" app/src/main/java/app/launcherstation/mobile/{PieceReader,RangeTransfer,TransferRules,CopyStream}.java checks/PieceReaderTest.java
java -Xmx96m -cp "$out" app.launcherstation.mobile.PieceReaderTest "$out"
javac -d "$out" app/src/main/java/app/launcherstation/mobile/{Seats,Ps2Ports,Ps2Disc,Tenkaichi}.java checks/{SeatsTest,TenkaichiTest}.java
java -cp "$out" app.launcherstation.mobile.SeatsTest
java -cp "$out" app.launcherstation.mobile.TenkaichiTest
java com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options -d "$out" app/src/main/java/app/launcherstation/mobile/{DownloadRecord,DownloadIndex,Ps2Mode,RangeTransfer,CatalogIndex,StationTouchConfig,CopyStream,ArrivalMotion,TransferRules,AthenaDisc,DiscCatalog,ItchSource,LibraryRules,DemoPackage,WebFest,MarsGame,PuzzleGame,Ps2Disc,PspDisc,PspRules,PadRules,InputRules,ImportRules,ControlPrefs,Rail,RailDrag,Players,LaunchState,PlayRules}.java checks/{DownloadIndexTest,SpeedTest,OnlineTest,ArrivalTest,RailDragTest,TransferTest,AthenaTest,CatalogTest,RulesTest,DemoTest,WebFestTest,StoreGamesTest,DiscTest,PspTest,PadTest,InputTest,ImportTest,RegressionTest,ProfileTest,ScenarioTest,PlayerTest,LaunchTest,PlayTest}.java checks/stubs/android/content/SharedPreferences.java
java -Xmx96m -cp "$out" app.launcherstation.mobile.DownloadIndexTest "$out"
java -Xmx96m -cp "$out" app.launcherstation.mobile.SpeedTest
java -Xmx128m -cp "$out" app.launcherstation.mobile.OnlineTest
java -Xmx128m -cp "$out" app.launcherstation.mobile.ArrivalTest
java -Xmx128m -cp "$out" app.launcherstation.mobile.RailDragTest
java -Xmx128m -cp "$out" app.launcherstation.mobile.CatalogTest
java -Xmx128m -cp "$out" app.launcherstation.mobile.TransferTest
java -Xmx128m -cp "$out" app.launcherstation.mobile.AthenaTest
java -Xmx128m -cp "$out" app.launcherstation.mobile.PlayTest
java -Xmx128m -cp "$out" app.launcherstation.mobile.PspTest
java -Xmx128m -cp "$out" app.launcherstation.mobile.DiscTest
java -Xmx128m -cp "$out" app.launcherstation.mobile.WebFestTest
java -Xmx128m -cp "$out" app.launcherstation.mobile.StoreGamesTest
java -Xmx128m -cp "$out" app.launcherstation.mobile.DemoTest
java -Xmx128m -cp "$out" app.launcherstation.mobile.PadTest
java -cp "$out" RulesTest
java -cp "$out" InputTest
java -cp "$out" app.launcherstation.mobile.ImportTest
java -cp "$out" app.launcherstation.mobile.RegressionTest
java -cp "$out" app.launcherstation.mobile.ProfileTest
java -Xmx128m -cp "$out" app.launcherstation.mobile.PlayerTest
java -Xmx128m -cp "$out" app.launcherstation.mobile.LaunchTest
java -Xmx128m -cp "$out" app.launcherstation.mobile.ScenarioTest
python3 - <<'PY'
import xml.etree.ElementTree as xml
from pathlib import Path
for f in Path('app/src/main').rglob('*.xml'): xml.parse(f)
root=xml.parse('app/src/main/AndroidManifest.xml')
a='{http://schemas.android.com/apk/res/android}'
assert [el.get(a+"name") for el in root.getroot() if el.tag.startswith("uses-permission")]==["android.permission.INTERNET","android.permission.FOREGROUND_SERVICE","android.permission.FOREGROUND_SERVICE_DATA_SYNC","android.permission.WAKE_LOCK","android.permission.POST_NOTIFICATIONS"]
assert root.find('queries/intent/action').get(a+'name')=='android.intent.action.MAIN'
assert root.find('queries/intent/category').get(a+'name')=='android.intent.category.LAUNCHER'
assert root.find('application').get(a+'allowBackup')=='false'
assert root.find('application').get(a+'usesCleartextTraffic')=='false'
activities=root.findall('application/activity')
assert len(activities)==4 and activities[0].get(a+'exported')=='true'
assert activities[1].get(a+'name')=='org.ppsspp.ppsspp.PpssppActivity'
assert activities[1].get(a+'exported')=='false' and activities[1].get(a+'process')==':player'
assert root.find('application').get(a+'enableOnBackInvokedCallback')=='true'
assert root.find('application/activity').get(a+'screenOrientation')=='sensorLandscape'
assert activities[2].get(a+'exported')=='false' and activities[2].get(a+'process')==':ps2'
assert activities[2].get(a+'name')=='app.launcherstation.mobile.Ps2Player'
services=root.findall('application/service')
assert len(services)==4 and services[0].get(a+'name')=='app.launcherstation.mobile.ArchiveReader'
assert services[0].get(a+'isolatedProcess')=='true' and services[0].get(a+'exported')=='false'
assert activities[3].get(a+'exported')=='false'
assert all(s.get(a+'exported')=='false' for s in services)
assert [s.get(a+'process') for s in services[1:3]]==[':psp_one',':psp_two']
assert services[3].get(a+'name')=='.StationDownloadService' and services[3].get(a+'foregroundServiceType')=='dataSync'
assert services[3].get(a+'stopWithTask')=='false'
print('Manifesto e processos de dupla aprovados')
PY
