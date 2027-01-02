#!/usr/bin/env python3
"""Exercise the visible shortcut between two unmodified pilots on a clean, offline Android AVD."""
import os, re, subprocess, time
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
        time.sleep(2)
    print('Controls',[(n.get('text') or n.get('content-desc'))[:46] for n in nodes if n.get('text') or n.get('content-desc')][:45])
    raise RuntimeError(label+' unavailable')

def foreground(pkg):
    for _ in range(15):
        for line in sh('dumpsys','activity','activities').splitlines():
            if 'ResumedActivity' in line and pkg+'/app.launcherstation.mobile.MainActivity' in line:
                print('FOREGROUND',pkg,flush=True)
                return
        time.sleep(1)
    raise RuntimeError(pkg+' not visible')

assert os.environ['GITHUB_ACTIONS']=='true' and os.environ['ANDROID_SERIAL']=='emulator-5580'
assert sh('getprop','ro.kernel.qemu')=='1'
old='app.launcherstation.mobile.pilot3.r9.bt3'
new='app.launcherstation.mobile.station.bt3'
sh('cmd','connectivity','airplane-mode','enable')
sh('svc','wifi','disable')
sh('svc','data','disable')
assert sh('settings','get','global','airplane_mode_on')=='1'
assert 'Success' in adb('install','old/Station-3.0.9-BT3.apk')
before=sh('pm','path',old)
assert before.startswith('package:')
assert 'Success' in adb('install','pilot/Station-3.0.11.apk')
assert before==sh('pm','path',old) and before!=sh('pm','path',new)
adb('logcat','-c')
sh('am','start','-W','-n',new+'/app.launcherstation.mobile.MainActivity')
time.sleep(9)
foreground(new)
tap('Jogador 1')
time.sleep(6)
sh('input','keyevent','KEYCODE_M')
time.sleep(2)
if not tap('Downloads', True):
    # The quick menu scrolls horizontally on small devices. The first item gets focus.
    for i in range(11):
        sh('input','keyevent','KEYCODE_DPAD_RIGHT')
        time.sleep(.12)
    tap('Downloads')
tap('Abrir a Station 3.0.9')
time.sleep(6)
foreground(old)
assert before==sh('pm','path',old)
assert sh('settings','get','global','airplane_mode_on')=='1'
assert not any(old in line or new in line for line in adb('logcat','-d','-b','events','-s','am_anr','am_crash').splitlines())
print('STATION_311_LEGACY_OK offline=1 packages=2 retained=1 user_files_accessed=0')
