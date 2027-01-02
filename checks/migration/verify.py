"""Compatibility of the actual Station 309 and 311 APKs with Android's regular debugging
and export paths. An isolated lab fixture tests a file copy on the owner-enabled AVD.
No real discs, credentials, customer devices or app files are used.
"""
from pathlib import Path
import hashlib, os, re, subprocess

def run(*args,check=True):
    return subprocess.run(args,capture_output=True,timeout=90,check=check)
def adb(*args):
    return run('adb',*args).stdout.decode('utf8','replace').strip()
def sh(*args):
    return adb('shell',*args)

assert os.environ['GITHUB_ACTIONS']=='true' and os.environ['ANDROID_SERIAL']=='emulator-5580'
assert sh('getprop','ro.kernel.qemu')=='1' and sh('getprop','ro.debuggable')=='1'
assert sh('id','-u')=='2000'
old='app.launcherstation.mobile.pilot3.r9.bt3'
new='app.launcherstation.mobile.station.bt3'
sh('cmd','connectivity','airplane-mode','enable')
sh('svc','wifi','disable')
sh('svc','data','disable')
assert sh('settings','get','global','airplane_mode_on')=='1'
oldfile='old/Station-3.0.9-BT3.apk'
newfile='pilot/Station-3.0.11.apk'
sdk=Path(os.environ['ANDROID_HOME'])/'build-tools'/'35.0.0'
def inspect(apk):
    info=run(sdk/'apksigner','verify','--print-certs',apk).stdout.decode()
    cert=re.search('Signer #1 certificate SHA-256 digest: ([a-f0-9]{64})',info)[1]
    manifest=run(sdk/'aapt2','dump','xmltree','--file','AndroidManifest.xml',apk).stdout.decode()
    assert 'application-debuggable' not in run(sdk/'aapt2','dump','badging',apk).stdout.decode()
    assert re.search(r'android:allowBackup.*?\)0x0\b',manifest) or re.search(r'android:allowBackup.*?=false',manifest), [v for v in manifest.splitlines() if 'allowBackup' in v]
    assert not re.search(r'E: provider\b',manifest)
    return cert
sig1,sig2=inspect(oldfile),inspect(newfile)
assert sig1!=sig2 and sig2=='e64fee08b7f7acbad827e18c596efeb2aadb2bf1ea41893e53fca1ab1bf057a7'
print('APK_CHECK signed_by_different_certificates=1 provider=0 backup=0 debuggable=0')
assert 'Success' in adb('install',oldfile)
before=sh('pm','path',old)
assert before.startswith('package:')
assert 'Success' in adb('install',newfile)
assert before==sh('pm','path',old) and before!=sh('pm','path',new)
p=run('adb','shell','run-as',old,'id',check=False)
reason=(p.stdout+p.stderr).decode().strip()
print('STOCK_ADB',reason)
assert p.returncode!=0 and 'not debuggable' in reason.lower()
assert run('adb','shell','test','-r','/data/user/0/'+old,check=False).returncode!=0
script=Path('checks/migration/copiar-309.sh').read_text()
shfile='/data/local/tmp/station-copy.sh'
adb('push','checks/migration/copiar-309.sh',shfile)
p=run('adb','shell','sh',shfile,check=False)
assert p.returncode!=0 and 'Sem acesso administrativo' in (p.stdout+p.stderr).decode()
print('STATION_309_STOCK_STOP no_files_changed=1')
# The following is restricted to a newly created, disposable test device.
adb('root')
adb('wait-for-device')
assert sh('id','-u')=='0'
fixture=b'STATION-LOCAL-TRANSFER-TEST\n'*4096
digest=hashlib.sha1(fixture).hexdigest()
testScript=script.replace('3020816384)',str(len(fixture))+')').replace('a1c4d21c154da8b1d4b15055907edb0abb055e63',digest)
testScript=testScript.replace('3199631360)','9999999999)')
Path('synthetic.sh').write_text(testScript)
Path('test.dat').write_bytes(fixture)
adb('push','synthetic.sh',shfile)
folder='/data/user/0/'+old+'/no_backup/psp-0'
src=folder+'/31103110-0000-0000-0000-000000000001.ps2.iso'
out='/storage/emulated/0/Download/Station-309-USA/Tenkaichi-3-USA.iso'
sh('mkdir','-p',folder,'/storage/emulated/0/Download')
adb('push','test.dat',src)
assert run('adb','shell','sh',shfile,'30',check=False).returncode!=0
assert run('adb','shell','sh',shfile,'../',check=False).returncode!=0
p=run('adb','shell','sh',shfile,check=False)
print((p.stdout+p.stderr).decode(),flush=True)
assert p.returncode==0
for name in (src,out):
    assert run('adb','exec-out','cat',name).stdout==fixture
assert 'já verificada' in sh('sh',shfile)
assert before==sh('pm','path',old)
print('STATION_LAB_COPY_OK bytes=%d original_intact=1 repeated=1 offline=1'%len(fixture))
