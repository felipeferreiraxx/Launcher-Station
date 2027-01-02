"""Measure a signed offline installation with a moving, synthetic GS workload in a disposable AVD."""
import os, re, subprocess, time, struct
from pathlib import Path
import xml.etree.ElementTree as ET

def adb(*args):
    return subprocess.check_output(['adb', *map(str,args)], timeout=45).decode('utf8','replace').strip()

def sh(*args):
    return adb('shell',*args)

def screen():
    for attempt in range(4):
        msg=sh('uiautomator','dump','/sdcard/station-ui.xml')
        if 'dumped to' in msg:
            root=ET.fromstring(adb('exec-out','cat','/sdcard/station-ui.xml'))
            return list(root.iter('node'))
        time.sleep(2)
    raise RuntimeError("UI unavailable")

def tap(label, optional=False):
    for _ in range(3):
        nodes=screen()
        buttons=[]
        for n in nodes:
            names=[n.get(k,'') for k in ('content-desc','text')]
            if not any(x.casefold()==label.casefold() for x in names): continue
            x,y,u,v=map(int,re.findall(r'\d+',n.get('bounds')))
            if u-x>12 and v-y>8: buttons.append((n.get('clickable')=='true', (x+u)//2, (y+v)//2))
        if buttons:
            _,x,y=max(buttons)
            print('UI_VISIBLE',label,x,y,flush=True)
            sh('input','tap',x,y)
            time.sleep(2)
            return True
        if optional: return False
        if label in ('Station Lab 312','Jogo local 313'):
            sh('input','swipe','965','590','965','232','450')
        time.sleep(2)
    print('Controls',[(n.get('text') or n.get('content-desc'))[:46] for n in nodes if n.get('text') or n.get('content-desc')][:45])
    raise RuntimeError(label+' unavailable')



base='app.launcherstation.mobile.station.bt3'
def logs():
    return adb('logcat','-d','-s','StationPS2:I','AndroidRuntime:E','libc:F','System.err:W')
def waitfor(message,delay=45):
    for i in range(delay):
        if message in logs():return
        time.sleep(1)
    raise RuntimeError('missing '+message)
assert os.environ['GITHUB_ACTIONS']=='true' and os.environ['ANDROID_SERIAL']=='emulator-5580'
assert sh('getprop','ro.kernel.qemu')=='1'

assert sh('id','-u')=='0'
assert sh('settings','get','global','airplane_mode_on')=='1'
assert 'versionCode=44 ' in sh('dumpsys','package',base)
adb('logcat','-c')
time.sleep(4)
tap('Jogar')
tag,rate,scale='Rápido','75','50'
if not tap(tag,True):tap('✓  '+tag)
tap('Jogar solo')
waitfor('Clock active EE='+rate,55)
time.sleep(30)
state=logs()
assert 'Started EE='+rate+' output=480x360 vk=false direct=true safeGL=true scale='+scale in state
assert 'Fatal signal' not in state
samples=re.findall(r'Sample ms=(\d+) ticks=(\d+) swaps=(\d+) omitted=(\d+) ee='+rate,state)
assert len(samples)>=6
ms,count,swaps,drop=map(sum,zip(*[tuple(map(int,s)) for s in samples[-6:]]))
print('STATION_314_OFFLINE_LOAD',tag,'ms',ms,'ticks',count,'swaps',swaps,'omitted',drop,
      'hz',round(count*1000/ms,2),'swaps/s',round(swaps*1000/ms,2),flush=True)
assert ms>15000 and swaps>=3 and count>=3
raw=adb('shell','dumpsys','activity','activities')
assert 'Ps2Player' in raw
# Center of the GL layer, outside the launcher controls and counter.
colors=[]
for pause in (0.05,0.25,0.43,0.19,0.52,0.30):
    time.sleep(pause)
    rgb=subprocess.check_output(['adb','exec-out','screencap'])
    w,h,fmt=struct.unpack('<III',rgb[:12])
    assert (w,h)==(1600,720) and fmt in (1,2)
    data=rgb[-w*h*4:]
    mid=(w*(h//2)+w//2)*4
    pixel=tuple(data[mid:mid+3])
    colors.append(pixel)
print("STATION_314_OFFLINE_LOAD_RGB",tag,colors,flush=True)
assert len(set(colors))>=2
assert all(abs(g-155)<=2 and abs(b-135)<=2 for r,g,b in colors)
assert 'Fatal signal' not in logs()

assert sh('settings','get','global','airplane_mode_on')=='1'
assert base not in adb('logcat','-b','events','-d','-s','am_crash','am_anr')
sh('input','keyevent','KEYCODE_BACK')
waitfor('Session closed',25)
print('STATION_314_SIGNED_RENDER_OK airplane=1 motion=1 exit=clean',flush=True)
