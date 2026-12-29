"""System input commands into the actual diagnostic panels. Disposable AVD only."""
import hashlib,re
from fluidez3 import adb,app,apk,out,shell,record,sleep,tap,tree,locate,start,enter
assert shell('getprop','ro.kernel.qemu')=='1'
record('binary.txt',hashlib.sha256(apk.read_bytes()).hexdigest()+'  '+str(apk))
adb('install','-r',apk,timeout=120)
shell('settings','put','system','accelerometer_rotation','0')
shell('settings','put','system','user_rotation','1')
shell('svc','wifi','disable')
shell('svc','data','disable')
start('cold',1)
sleep(7)
enter('entry')
w,h=sorted(map(int,re.findall('[0-9]+',shell('wm','size').splitlines()[-1])),reverse=True)
u=min(w/756,h/450)
tap(round(w*.946-131*u),round(27*u))
def snap(label):
    (out/(label+'.png')).write_bytes(adb('exec-out','screencap','-p'))
def select(label,expected):
    pos=locate(tree(label),expected)
    assert pos,expected
    tap(*pos[:2])
def report(kind,code,expect):
    shell('input',kind,'keyevent',code)
    sleep(.6)
    texts=[n.get('text','') for n in tree(kind+str(code))]
    matches=[s for s in texts if (s==expect if kind=='keyboard' else expect in s)]
    print(kind,code,expect,matches,flush=True)
    assert matches,kind+str(code)
def back():
    shell('input','keyevent',4)
    sleep(1)
select('panel','Testar controle')
report('gamepad',96,'BUTTON_A')
snap('gamepad')
def mode(label):
    info=shell('dumpsys','window')
    text='\n'.join(s for s in info.splitlines() if 'mInTouchMode' in s or 'mCurrentFocus=' in s)
    record(label+'.txt',text)
    print(label,text,flush=True)
mode('before-direction')
shell('input','dpad','keyevent',21)
sleep(.7)
first=[n.get('text','') for n in tree('first-direction')]
print('first direction after touch', [s for s in first if 'recebido' in s],flush=True)
mode('after-direction')
report('dpad',22,'DPAD_RIGHT')
report('dpad',21,'DPAD_LEFT')
report('gamepad',105,'BUTTON_R2')
report('gamepad',188,'BUTTON_1')
back()
select('keys-tab','Teclado')
select('keys','Testar teclado')
report('keyboard',45,'Q')
report('keyboard',54,'Z')
report('keyboard',62,'SPACE')
snap('keyboard')
back()
select('mouse-tab','Mouse')
select('mouse','Testar mouse')
feedback=locate(tree('mouse-ready'),'Aguardando entrada…')
assert feedback,'área de leitura do mouse'
shell('input','mouse','tap',*feedback[:2])
sleep(1)
snap('mouse')
labels=[n.get('text','') for n in tree('mouse-tap')]
print('mouse',labels[-6:],flush=True)
point=next((m for s in labels if (m:=re.search(r'X\s+(\d+)\s+Y\s+(\d+)',s))),None)
assert point and (int(point[1]),int(point[2]))==feedback[:2],feedback
back()
back()
assert locate(tree('returned'),'Jogos')
print('STATION_ACCESSORIES_PASS',flush=True)
initial=shell('settings','get','global','overlay_display_devices')
assert initial in ('null','')
try:
    shell('settings','put','global','overlay_display_devices','1280x720/240')
    sleep(6)
    devices=shell('dumpsys','display')
    record('extra.txt','\n'.join(s for s in devices.splitlines() if 'overlay' in s.lower() or 'presentation' in s.lower()))
    assert 'overlay:1' in devices or 'type OVERLAY' in devices
    snap('overlay')
    shell('input','gamepad','keyevent',22)
    sleep(1)
    shell('input','gamepad','keyevent',21)
finally:
    shell('settings','delete','global','overlay_display_devices')
    sleep(5)
state=shell('dumpsys','display')
assert 'type OVERLAY' not in state and 'uniqueId="overlay:1"' not in state
assert locate(tree('remove-screen'),'Jogos')
shell('am','send-trim-memory',app,'RUNNING_LOW')
sleep(1)
shell('input','keyevent',3)
sleep(3)
start('return',1)
sleep(3)
assert locate(tree('after-memory'),'Jogos')
snap('resumed')
errors=shell('logcat','-b','events','-d','-s','am_anr','am_crash')
record('events.log',errors)
assert app not in errors
print('STATION_EXTRA_SCREEN_PASS')
