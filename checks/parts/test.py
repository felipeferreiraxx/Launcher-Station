#!/usr/bin/env python3
"""Use the real Downloads, PS2 and retry controls on an emulator, with a sparse fixture."""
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
        if label in ('Station Lab 312','Jogo local 313'):
            sh('input','swipe','965','590','965','232','450')
        time.sleep(2)
    print('Controls',[(n.get('text') or n.get('content-desc'))[:46] for n in nodes if n.get('text') or n.get('content-desc')][:45])
    raise RuntimeError(label+' unavailable')


from pathlib import Path
base='app.launcherstation.mobile'
def logs():
    return adb('logcat','-d','-s','StationPS2:I','AndroidRuntime:E','libc:F','System.err:W')
def waitfor(message,delay=45):
    for i in range(delay):
        if message in logs():return
        time.sleep(1)
    raise RuntimeError('missing '+message)
assert os.environ['GITHUB_ACTIONS']=='true' and os.environ['ANDROID_SERIAL']=='emulator-5580'
assert sh('getprop','ro.kernel.qemu')=='1'
adb('reverse','tcp:9831','tcp:9831')
assert 'Success' in adb('install','app/build/outputs/apk/debug/app-debug.apk')
requests=Path(os.environ['RUNNER_TEMP'])/'requests'
def network():
    return [l for l in requests.read_text().splitlines() if l.startswith('READ ')]
try:
    for attempt in range(2):
        adb('logcat','-c')
        sh('am','start','-W','-n',base+'/.MainActivity')
        time.sleep(8)
        tap('Jogador 1')
        time.sleep(5)
        sh('input','keyevent','KEYCODE_M')
        time.sleep(1)
        if not tap('Downloads',True):
            for i in range(11):
                sh('input','keyevent','KEYCODE_DPAD_RIGHT')
                time.sleep(.1)
            tap('Downloads')
        tap('Station Lab 312')
        tap('Jogar por partes · usa internet')
        tap('Continuar')
        if not attempt:Path('unavailable').touch()
        fast=os.environ['STREAM_API']=='35'
        if fast and not tap('Rápido',True):
            tap('✓  Rápido')
        tap('Jogar solo')
        if not attempt:
            for _ in range(120):
                if requests.read_text().count('SIMULATED_OUTAGE')>=2:break
                time.sleep(.25)
            assert requests.read_text().count('SIMULATED_OUTAGE')>=2
            Path('unavailable').unlink()
            tap('Tentar de novo')
        rate='75' if fast else '100'
        waitfor('Clock active EE='+rate,40)
        time.sleep(4)
        state=logs()
        output="480x360" if os.environ["STREAM_API"]=="35" else "640x480"
        scale='50' if fast else '100'
        assert 'Started EE='+rate+' output='+output+' vk=false direct=true safeGL=true scale='+scale in state and 'Fatal signal' not in state
        assert re.search(r'Sample ms=\d+ ticks=[1-9]\d* swaps=\d+ omitted=\d+ ee='+rate,state)
        print('STATION_314_NATIVE_PARAMS',rate,output,scale,flush=True)
        print('STATION_312_STARTED',attempt,state[-1500:],flush=True)
        sh('input','keyevent','KEYCODE_BACK')
        waitfor('Session closed',16)
        if not attempt:
            count=len(network())
            assert 1<=count<=24
            if os.environ['STREAM_API']=='35':
                assert any(int(l.split()[1])>2147483648 for l in network())
            print('STATION_312_RECOVERY_OK reads',count,flush=True)
        else:
            assert len(network())==count,(network(),count)
        sh('am','force-stop',base)
        time.sleep(2)
    assert requests.read_text().count('PROBE')>=2
    assert 'DENIED_FULL_REQUEST' not in requests.read_text()
    print('STATION_312_CACHE_OK traffic=0 cache_hit=1')
    print('STATION_312_LAB_OK simulated_size=3020816384 payload_first=',sum(int(l.split()[2]) for l in network()))
    # Install a small synthetic disc via the production download service. Then simulate
    # process death after the file and receipt exist but before the preferences were durable.
    import hashlib
    sh('pm','grant',base,'android.permission.POST_NOTIFICATIONS')
    sh('am','start','-W','-n',base+'/.MainActivity')
    time.sleep(8)
    tap('Jogador 1')
    time.sleep(5)
    sh('input','keyevent','KEYCODE_M')
    time.sleep(1)
    if not tap('Downloads',True):
        for i in range(11):
            sh('input','keyevent','KEYCODE_DPAD_RIGHT')
            time.sleep(.1)
        tap('Downloads')
    tap('Jogo local 313')
    def private(*args):return sh('run-as',base,*args)
    def linked():
        root=ET.fromstring(private('cat','shared_prefs/library.xml'))
        return {n.get('name'):n.text or n.get('value') for n in root}
    key='@file.ps2.iso.store.'+'6'*32
    item='doc.'+key
    for _ in range(50):
        if item in linked():break
        time.sleep(.6)
    doc=linked()[item]
    assert doc.startswith('station:psp/') and doc.endswith('.ps2.iso')
    local='no_backup/psp-0/'+doc.split('/')[-1]
    identity=private('stat','-c','%i',local)
    expected=hashlib.sha256(Path("app/src/androidTest/assets/lab309.iso").read_bytes()).hexdigest()
    assert private('sha256sum',local).split()[0]==expected
    assert 0<int(private('stat','-c','%s',local+'.station-v1'))<2048
    print('STATION_313_DOWNLOAD_OK sha256=matched receipt=1')
    sh('am','force-stop',base)
    private('mv','shared_prefs/library.xml','no_backup/lab-before.xml')
    sh('am','start','-W','-n',base+'/.MainActivity')
    time.sleep(8)
    assert linked().get(item)==doc
    assert linked().get('label.'+key)=='Jogo local 313'
    assert linked().get('download.digest.'+key)==expected
    assert linked().get('add.'+key)=='true'
    assert private('stat','-c','%i',local)==identity
    tap('Jogador 1')
    time.sleep(6)
    labels=[n.get(k,'') for n in screen() for k in ('text','content-desc')]
    assert any('Jogo local 313' in x for x in labels),labels[:35]
    assert requests.read_text().count('MEDIA_313')==1
    print('STATION_313_AUTORESTORE_OK downloads=1 file_reused=1 home=visible')
except Exception:
    print('FAILURE DETAIL',logs()[-2300:])
    try:
        print('Controls at failure',[(n.get('text') or n.get('content-desc'))[:60] for n in screen() if n.get('text') or n.get('content-desc')][:40])
    except Exception:pass
    print('UI process', sh('dumpsys','window','windows').split('mCurrentFocus=')[-1][:190])
    raise
