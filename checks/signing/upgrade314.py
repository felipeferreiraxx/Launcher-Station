"""Offline upgrade and recovery drill for two fake profiles in a disposable Google APIs AVD."""
import hashlib,os,subprocess,time
import xml.etree.ElementTree as ET
from pathlib import Path

assert os.environ['GITHUB_ACTIONS']=='true' and os.environ['ANDROID_SERIAL']=='emulator-5580'
def adb(*args):
    return subprocess.check_output(['adb',*map(str,args)],timeout=220).decode('utf-8','replace').strip()
def sh(*args):return adb('shell',*args)
assert sh('getprop','ro.kernel.qemu')=='1' and sh('getprop','ro.debuggable')=='1'
pkg='app.launcherstation.mobile.station.bt3'
target=pkg+'/app.launcherstation.mobile.MainActivity'
base='/data/user/0/'+pkg
tmp=Path(os.environ['RUNNER_TEMP'])
adb('root');adb('wait-for-device')
assert sh('id','-u')=='0' and 'package:'+pkg not in sh('pm','list','packages').splitlines()
sh('cmd','connectivity','airplane-mode','enable')
sh('svc','wifi','disable');sh('svc','data','disable')
assert sh('settings','get','global','airplane_mode_on')=='1'
def start():
    assert 'Status: ok' in sh('am','start','-W','-n',target)
    time.sleep(8)
    assert sh('pidof',pkg)
def stop():sh('am','force-stop',pkg)
def version(number):assert 'versionCode='+str(number)+' ' in sh('dumpsys','package',pkg)
assert 'Success' in adb('install','pilot/previous.apk')
old=int(os.environ.get('FROM_VERSION','43'))
assert old in (42,43)
version(old)
start();stop()
sh('pm','grant',pkg,'android.permission.POST_NOTIFICATIONS')
user=sh('stat','-c','%u',base)
assert user.isdigit() and int(user)>=10000

def prepare(file):
    sh('chown',user+':'+user,file)
    sh('restorecon',file)
def put(name,data):
    local=tmp/'fake-library.xml'
    doc=ET.Element('map')
    for key,val in data.items():
        if isinstance(val,bool):
            ET.SubElement(doc,'boolean',name=key,value='true' if val else 'false')
        elif isinstance(val,int):
            ET.SubElement(doc,'long' if key.startswith('downloaded.') else 'int',name=key,value=str(val))
        else:ET.SubElement(doc,'string',name=key).text=val
    ET.ElementTree(doc).write(local,encoding='utf-8',xml_declaration=True)
    file=base+'/shared_prefs/'+name+'.xml'
    adb('push',local,file);prepare(file)
def read(name):
    xml=sh('cat',base+'/shared_prefs/'+name+'.xml')
    return {x.get('name'):x.text or x.get('value') for x in ET.fromstring(xml)}
def active(slot):
    put('players',{'count':2,'name.0':'Local A','name.1':'Local B','active':slot,
                   'storage.1':7,'nextStorage':8,'automatic':True})
def dummy(place,head,tail,total):
    sh("printf '%s' '"+head+"' > "+place+" && truncate -s "+str(total-len(tail))+" "+place+" && printf '%s' '"+tail+"' >> "+place)
    prepare(place)
    verify=hashlib.sha256(head.encode())
    remaining=total-len(head)-len(tail)
    blank=bytes(1024*1024)
    while remaining:
        n=min(len(blank),remaining);verify.update(blank[:n]);remaining-=n
    verify.update(tail.encode())
    return verify.hexdigest()
def stat(file):return sh('stat','-c','%i:%s',file)

for part in ['no_backup','no_backup/psp-0','no_backup/psp-7','shared_prefs','files','files/ps2']:
    path=base+'/'+part;sh('mkdir','-p',path);prepare(path)
# Markers only. No game data, personal saves or ROMs are packaged.
big=3020816384
media='31303130-0000-0000-0000-000000000001.ps2.iso'
small='31303130-0000-0000-0000-000000000002.cso'
left=base+'/no_backup/psp-0/'+media
right=base+'/no_backup/psp-7/'+small
head='STATION_FAKE_313';tail='END_313'
sha=dummy(left,head,tail,big)
sha2=dummy(right,'PROFILE_7','END_7',98304)
save=base+'/files/ps2/station-test-save.dat'
dummy(save,'SAVE_313','END',6400)
queue='a'*32+'b'*64
partial=base+'/no_backup/psp-0/'+queue[:32]+'-'+queue[32:]+'.part'
dummy(partial,'PARTIAL_313','END',65536)
id1='@file.ps2.iso.store.'+'1'*32
id2='@file.psp.store.'+'2'*32
def metadata(key,title,name,digest):
    return {'doc.'+key:'station:psp/'+name,'download.digest.'+key:digest,'label.'+key:title,
            'add.'+key:True,'pin.'+key:True,'star.'+key:True,'downloaded.'+key:123456789,'last':key}
one=metadata(id1,'Offline A',media,sha)
one['catalog.queue.1']=queue
two=metadata(id2,'Offline B',small,sha2)
full=os.environ.get('TEST_LOCAL_DISC')=='314'
extra={}
demo=os.environ.get('OFFLINE_DRAW')=='yes'
assert not (full and demo)
if full or demo:
    if full:
        from local314 import provision
        real,filename,actual,identity=provision(adb,sh,prepare,base)
    else:
        synthetic=Path('app/src/androidTest/assets/lab309.iso')
        assert b'STTN_309.00' in synthetic.read_bytes()
        actual=hashlib.sha256(synthetic.read_bytes()).hexdigest()
        filename='31403140-0000-0000-0000-000000000005.ps2.iso'
        real=base+'/no_backup/psp-0/'+filename
        adb('push',synthetic,real);prepare(real)
        identity='@file.ps2.iso.store.'+'4'*32
    extra=metadata(identity,"Tenkaichi 3" if full else "Station Lab 314",filename,actual)
    extra['downloaded.'+identity]=901234567
    extra['bt3.'+identity]=True
    extra['vk.'+identity]=False
    extra['speed.'+identity]=3
    extra['meter.'+identity]=True
    one.update(extra)
active(0);put('library',one);put('library.user.7',two)
ids={file:stat(file) for file in (left,right,partial,save)}
assert ids[left].endswith(':'+str(big))
if full or demo:ids[real]=stat(real)
def check():
    assert sh('stat','-c','%u',base)==user
    assert sh('settings','get','global','airplane_mode_on')=='1'
    assert sh('head','-c',len(head),left)==head and sh('tail','-c',len(tail),left)==tail
    assert sh('head','-c',8,save)=='SAVE_313' and sh('head','-c',11,partial)=='PARTIAL_313'
    assert all(stat(file)==before for file,before in ids.items())
    assert 'android.permission.POST_NOTIFICATIONS: granted=true' in sh('dumpsys','package',pkg)
    for name,fields,foreign in (('library',one,id2),('library.user.7',two,id1)):
        values=read(name)
        for key,val in fields.items():
            if key=='last':continue
            expected=str(val).lower() if isinstance(val,bool) else str(val)
            assert values.get(key)==expected,(name,key)
        assert 'doc.'+foreign not in values
check()
start()
if old==43:
    assert sh('stat','-c','%s',left+'.station-v1').isdigit()
    if full:assert sh('stat','-c','%s',real+'.station-v1').isdigit()
else:
    assert sh('ls','-A',str(Path(left).parent)).find('.station-v1')==-1
stop();check()
print(f'STATION_314_PREVIOUS_OK version={old} simulated_bytes=',big,flush=True)
adb('logcat','-c')
assert 'Success' in adb('install','-r','pilot/Station-3.0.14.apk')
version(44);check()
def receipt(file):
    assert 0<int(sh('stat','-c','%s',file+'.station-v1'))<=2048
start();check();receipt(left);stop()
active(1);start();check();receipt(right);stop()
print(f'STATION_314_UPGRADE_OK versions={old},44 same_uid=1 media_inodes=2 profiles=2 partial=preserved save_marker=preserved notification=preserved offline=1',flush=True)
# Remove only synthetic metadata. Startup must validate the existing 2.81 GiB file by SHA-256.
active(0)
put('library',{'last':id1,'catalog.queue.1':queue,**extra})
start()
for _ in range(140):
    if read('library').get('doc.'+id1)==one['doc.'+id1]:break
    time.sleep(1)
check()
stop();start();check()
assert pkg not in adb('logcat','-b','events','-d','-s','am_crash','am_anr')
if full or demo:
    receipt(real)
    assert sh('sha256sum',real).split()[0]==actual
    if full:print('STATION_314_REAL_UPGRADE_OK same_inode=1 sha256=verified airplane=1')
    if demo:print('STATION_314_DRAW_UPGRADE_OK same_inode=1 sha256=verified airplane=1')
print('STATION_314_REPAIR_OK bytes=3020816384 sha256=verified offline=1 indexed=1 reopened=1 old_version_uninstalled=0',flush=True)
