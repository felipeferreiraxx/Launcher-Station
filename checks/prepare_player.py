"""Prepare the Android player from pinned upstream PPSSPP 1.19.3 inputs.
All downloads are build-time dependencies. No game, BIOS or private signing key.
"""
from pathlib import Path
import hashlib, re, shutil, sys, urllib.request, zipfile, subprocess, os

base=Path(__file__).resolve().parents[1]/'app'/'build'/'player'
base.mkdir(parents=True,exist_ok=True)
def artifact(file,url,digest):
    p=base/file
    if not p.exists():
        request=urllib.request.Request(url,headers={'User-Agent':'Launcher-Station/0.12.0 (Android build; +https://github.com/felipeferreiraxx/Launcher-Station)'})
        import time
        for attempt in range(3):
            try:
                with urllib.request.urlopen(request,timeout=75) as conn,p.with_suffix('.tmp').open('wb') as stream:
                    shutil.copyfileobj(conn,stream)
                p.with_suffix('.tmp').replace(p)
                break
            except (TimeoutError, urllib.error.URLError):
                if attempt==2:raise
                time.sleep(3*(attempt+1))
    if hashlib.sha256(p.read_bytes()).hexdigest()!=digest:
        raise ValueError("Wrong input hash: "+file)
    return zipfile.ZipFile(p)
src=artifact('source.zip','https://codeload.github.com/hrydgard/ppsspp/zip/refs/tags/v1.19.3','834882a579da41e741f6d8a94613cd8e303ab68bce2eb55a6bd01e98e13fa1eb')
apk=artifact('player.apk','https://www.ppsspp.org/files/1_19_3/ppsspp.apk','d5b67a078587b96404f346b4b233c69f1f44016fd78943c6b59eb6ac4cf31f95')
out=base/'generated'
if out.exists():shutil.rmtree(out)
def write(path,data):
    p=(out/path).resolve()
    if out.resolve() not in p.parents:raise ValueError(path)
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_bytes(data)
prefix='ppsspp-1.19.3/'
write('assets/licenses/PPSSPP.txt',src.read(prefix+'LICENSE.TXT'))
write('assets/licenses/Station.txt',b'PPSSPP 1.19.3 by Henrik Rydgard and contributors, GPL-2.0-or-later. Modified Java frontend, private storage and launcher integration, 2026-12-25. Upstream: https://github.com/hrydgard/ppsspp/tree/v1.19.3 . Integration: https://github.com/felipeferreiraxx/Launcher-Station .')
for item in src.namelist():
    rel=item.removeprefix(prefix+'android/')
    if not rel.endswith('.java') or not rel.startswith(('src/','libs/MogaStubs/')):continue
    if rel.endswith(('ShortcutActivity.java','MogaHack.java')):continue
    text=src.read(item).decode('utf8').replace('\r\n','\n')
    text=re.sub('import androidx\\.annotation\\..*?;\n','',text)
    text=re.sub('@RequiresApi\\(.*?\\)','',text).replace('@NonNull ','')
    text=text.replace('MogaHack.init(mController, activity);','mController.init();')
    text=text.replace('BuildConfig.FLAVOR.startsWith("vr")','false')
    text=text.replace('DocumentFile documentFile = DocumentFile.fromTreeUri(this, selectedDirectoryUri);','').replace('documentFile.getUri()','selectedDirectoryUri')
    # Station deliberately has no access to location, camera, recording or IR.
    # Replace optional hardware drivers with inactive interfaces for this build.
    if rel.endswith('/LocationHelper.java'):
        text="""package org.ppsspp.ppsspp;
final class LocationHelper {
    LocationHelper(android.content.Context context) {}
    void startLocationUpdates() {}
    void stopLocationUpdates() {}
}
"""
    if rel.endswith('/CameraHelper.java'):
        text="""package org.ppsspp.ppsspp;
final class CameraHelper {
    CameraHelper(android.content.Context context) {}
    void setCameraSize(int width,int height) {}
    void startCamera() {}
    void stopCamera() {}
    void pause() {}
    void resume() {}
}
"""
    if rel.endswith('/InfraredHelper.java'):
        text="""package org.ppsspp.ppsspp;
final class InfraredHelper {
    InfraredHelper(android.content.Context context) {}
    void sendSircCommand(int version,int command,int address,int count) {}
}
"""
    if rel.endswith('/PpssppActivity.java'):
        text=text.replace('super.setShortcutParam(param);','super.setShortcutParam("--pause-menu-exit " + param);')
        text=re.sub(r'builder.setMessage\("The native part of PPSSPP.*?show\(\);',
            'builder.setMessage("Este dispositivo não suporta o modo PSP.").setTitle("Station").create().show();',text)
    if rel.endswith('/NativeActivity.java'):
        extra=(Path(__file__).resolve().parent/'runtime'/'ReturnToStation.inc').read_text()
        text=text.replace('private boolean shuttingDown;', 'private boolean shuttingDown;\n'+extra)
        text=text.replace('public boolean dispatchKeyEvent(KeyEvent event) {',
            'public boolean dispatchKeyEvent(KeyEvent event) {\n        if(stationBack(event))return true;')
        text=text.replace("if (shortcutParam != null && shortcutParam.length() > 0) {","stationExitButton();\n        if (shortcutParam != null && shortcutParam.length() > 0) {")
        text=text.replace('sizeManager.onResume();','sizeManager.onResume();\n        stationWatch();')
        text=text.replace('sizeManager.onPause();','if(stationPad!=null){stationPad.clear();}\n\t\tstationTimer.removeCallbacks(stationPoll);\n\t\tsizeManager.onPause();')
        # The PSP activity owns a dedicated process. After a full native shutdown,
        # retire it just like upstream's VR mode. Never exit on a recreation or pause.
        shutdown='if (isVRDevice()) {\n\t\t\tSystem.exit(0);'
        if text.count(shutdown)!=1: raise RuntimeError('Unexpected PSP shutdown')
        text=text.replace(shutdown, 'if (isVRDevice() || (shuttingDown && isFinishing() && !isChangingConfigurations())) {\n            System.exit(0);')
        text=text.replace('super.onDestroy();','if (isFinishing() && !isChangingConfigurations()) { shuttingDown = true; }\n        stationTimer.removeCallbacks(stationPoll);\n        stationDetachPad();\n        super.onDestroy();')
        text=re.sub(r'boolean askForPermissions\(String\[\] permissions, int requestCode\) \{.*?\n\t\}',
                    'boolean askForPermissions(String[] permissions, int requestCode) { return true; }',text,flags=re.S)
        text=text.replace('mCameraHelper = new CameraHelper(this);','mCameraHelper = null;')
        text=text.replace('mInfraredHelper = new InfraredHelper(this);','mInfraredHelper = null;')
        # The PSP memory stick is app-private. Check its actual availability on older
        # Android versions too, without requesting access to shared storage.
        text=text.replace('this.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED',
                          'new File(getFilesDir(), "player/memory").canWrite()')
        text=text.replace('askForPermissions(permissionsForStorage, REQUEST_CODE_STORAGE_PERMISSION)',
                          '!new File(getFilesDir(), "player/memory").canWrite()')
        text=text.replace('NativeApp.sendMessageFromJava("permission_pending", "storage");',
                          'NativeApp.sendMessageFromJava("permission_denied", "storage");')
        text=text.replace('File filesDir = this.getFilesDir();','''File filesDir = new File(getFilesDir(), "player");
        File save = new File(filesDir,"memory");
        if (save.isDirectory() || save.mkdirs()) {
            stationOptions(save);
            File pointer=new File(filesDir,"memstick_dir.txt");
            if (!pointer.exists()) try (java.io.FileOutputStream f=new java.io.FileOutputStream(pointer)) {
                f.write(save.getAbsolutePath().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (java.io.IOException ex) { Log.w(TAG,"Storage unavailable"); }
            extStorageDir=save.getAbsolutePath();
            externalFilesDir=extStorageDir;
        }''')
        for hook in ('stationOptions(save);','stationDetachPad();\n        super.onDestroy();','stationExitButton();','if(stationPad!=null){stationPad.clear();}'):
            if text.count(hook)!=1: raise RuntimeError('Missing Station input hook: '+hook)
    text=re.sub(r'(?m)^\s*Log\.[ivd]\(TAG, .*?\);\s*$',lambda m:m.group() if not any(t in m.group() for t in ('shortcutParam',' + param',' + path',' + value',' + url',' + uri')) else ';',text)
    text='// Adapted by Launcher Station, 2026-12-26. See checks/prepare_player.py.\n'+text
    write('java/'+rel.removeprefix('src/').removeprefix('libs/MogaStubs/'),text.encode())
for f in apk.namelist():
    if f.endswith('/'):continue
    if f.startswith('assets/') and not f.startswith(('assets/debugger/','assets/vr/')):
        write(f,apk.read(f))
for abi in ('arm64-v8a','x86_64'):
    path='lib/'+abi+'/libppsspp_jni.so'
    write(path,apk.read(path))

# Play! for PS2. Upstream APK is a build input, never installed on the user's device.
ps2=artifact('play-0.72.apk','https://purei.org/downloads/play/stable/0.72/Play-release.apk',
    '571aa713aef3f981d23dee85033a21afa6a6167d7822f8fbedf409f8c7110be8')
for abi in ('arm64-v8a','x86_64'):
    name='lib/'+abi+'/libPlay.so'
    write(name,ps2.read(name))
write('assets/GameConfig.xml',ps2.read('assets/GameConfig.xml'))
bridge=Path(__file__).resolve().parent/'play'
write('assets/licenses/Play.txt',(bridge/'LICENSE.txt').read_bytes())
for f in bridge.glob('*.java'):
    write('java/com/virtualapplications/play/'+f.name,f.read_bytes())

# A standalone JS VM. Only the exact allowlisted disc may supply code.
js=artifact('quickjs.aar','https://repo.maven.apache.org/maven2/app/cash/quickjs/quickjs-android/0.9.2/quickjs-android-0.9.2.aar',
    'b20a0addc8dd091b22f16c730000204030734231678d2b88538be0ac579510e2')
(base/'quickjs.jar').write_bytes(js.read('classes.jar'))
for abi in ('arm64-v8a','x86_64'):
    write('lib/'+abi+'/libquickjs.so',js.read('jni/'+abi+'/libquickjs.so'))
runtime=Path(__file__).resolve().parent/'runtime'
for name in ('Apache.txt','NOTICE.txt'):
    write('assets/licenses/JS-'+name,(runtime/name).read_bytes())
archive=artifact('archive.aar','https://jitpack.io/com/github/omicronapps/7-Zip-JBinding-4Android/Release-16.02-2.03/7-Zip-JBinding-4Android-Release-16.02-2.03.aar',
    '88b2860ddb0fe8eac45a8fc59222cee1bee1c48b58f050f155b0b78074a147d9')
(base/'archive.jar').write_bytes(archive.read('classes.jar'))
for abi in ('arm64-v8a','x86_64'):
    write('lib/'+abi+'/lib7-Zip-JBinding.so',archive.read('jni/'+abi+'/lib7-Zip-JBinding.so'))
for name in ('LGPL.txt','Archive.txt'):
    write('assets/licenses/'+name,(runtime/name).read_bytes())

# Tiny JNI probe. Use the SDK's installed NDK on Linux runners.
source=Path(__file__).resolve().parent/'vulkan310.c'
ndks=Path(os.environ.get('ANDROID_HOME',os.environ.get('ANDROID_SDK_ROOT','')))/'ndk'
compilers=sorted(ndks.glob('*/toolchains/llvm/prebuilt/linux-x86_64/bin/clang'))
if compilers:
    clang=compilers[-1]
    for abi,target in [('arm64-v8a','aarch64'),('x86_64','x86_64')]:
        dest=out/'lib'/abi/'libstationgpu.so'
        subprocess.run([str(clang),'--target='+target+'-linux-android26','-std=c11','-O2','-Wall','-Werror',
            '-shared','-fPIC','-fvisibility=hidden','-Wl,-z,max-page-size=16384','-Wl,-z,now','-Wl,-z,relro',
            '-Wl,-soname,libstationgpu.so',str(source),'-lvulkan','-o',str(dest)],check=True)
        print('STATION_GPU_PROBE',abi,dest.stat().st_size)
else:
    print('NDK unavailable, Vulkan disabled for this local build. Pilot verification requires the JNI probe.')

# Patched sources are compiled for both ABIs. Baseline builds may run UI tests only.
pair=Path(__file__).resolve().parents[1]
both=[]
for engine,so in [('local308','libppsspp_jni.so'),('pair308','libPlay.so')]:
    ok=all((pair/engine/abi/so).is_file() for abi in ('arm64-v8a','x86_64'))
    both.append(ok)
    if ok:
        for abi in ('arm64-v8a','x86_64'):
            write('lib/'+abi+'/'+so,(pair/engine/abi/so).read_bytes())
write('java/app/launcherstation/mobile/PairBuild.java',('package app.launcherstation.mobile; final class PairBuild {static final boolean PSP=%s,PS2=%s;}'%tuple(str(b).lower() for b in both)).encode())
write('assets/licenses/Station308.txt',b'Station 3.0.14. PPSSPP 1.19.3 and Play! (fcca0c4 in the signed BT3 build, 0.72 baseline assets). Local network, graphics and two-port changes: checks/build308.sh, checks/play308.sh, checks/play309.py, checks/play314.py and checks/StationRender.h in Launcher-Station on codex/station-314-g34. See bundled licenses.')
