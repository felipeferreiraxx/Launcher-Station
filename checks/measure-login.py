"""Real frames from unmodified signed builds on a dedicated Android emulator."""
from pathlib import Path
import hashlib, json, math, os, re, statistics, subprocess, sys, time
import xml.etree.ElementTree as ET

out=Path(sys.argv[1]).absolute()
out.mkdir(exist_ok=True,parents=True)
base='app.launcherstation.mobile'
result=[]
def adb(*args,timeout=35):
    return subprocess.check_output(['adb',*map(str,args)],timeout=timeout).decode('utf-8','replace').strip()
def shell(*args):
    return adb('shell',*args)
def record(name,text):
    (out/name).write_text(text+'\n')

def timeline(raw):
    """Window of 1480 ms starting at first post-input vsync, excluding the idle tail."""
    columns=None
    frames=[]
    for line in raw.splitlines():
        row=line.strip().strip(',').split(',')
        if 'IntendedVsync' in row and 'FrameCompleted' in row:
            columns=row
        elif columns and row[0].isdigit() and len(row)>=len(columns):
            item=dict(zip(columns,row))
            try:
                vsync=int(item['IntendedVsync'])
                end=int(item['FrameCompleted'])
                if vsync>0 and 0<=end-vsync<10_000_000_000:frames.append((vsync,end))
            except (KeyError,ValueError):continue
    if not frames:return {}
    first=min(x for x,y in frames)
    times=sorted({(f-first)/1e6 for vs,f in frames if 0<=f-first<=1480000000})
    points=[0]+times+[1480]
    gaps=[b-a for a,b in zip(points,points[1:])]
    return dict(frames=len(times),worst_ms=round(max(gaps),2),p95_ms=round(sorted(gaps)[math.ceil(.95*len(gaps))-1],2),
                gaps_100=sum(t>100 for t in gaps),completed_ms=[round(v,2) for v in times])

def screen(tag,expect):
    for attempt in range(4):
        try:
            shell('rm','-f','/sdcard/station.xml')
            shell('uiautomator','dump','--compressed','/sdcard/station.xml')
            data=adb('exec-out','cat','/sdcard/station.xml')
            root=ET.fromstring(data)
            record(tag+'.xml',data)
            if expect in data:return root
        except (ET.ParseError,subprocess.SubprocessError):pass
        time.sleep(1)
    raise RuntimeError('missing '+expect+' on '+tag)
def mark(tag):
    wav=out/'qemu.wav'
    with (out/'marks.tsv').open('a') as f:
        print(tag,time.monotonic_ns(),wav.stat().st_size if wav.exists() else 0,file=f)
def host_record(name):
    # Supported console forms differ by emulator version. A relative path is required on new builds.
    for words in [['--time-limit','12','--fps','60',name+'.webm'],['--time-limit','12',name+'.webm'],[name+'.webm'],['--time-limit','12',str(out/(name+'.webm'))]]:
        try:
            reply=adb('emu','screenrecord','start',*words,timeout=8)
            print('host capture',words,reply[:140])
            if 'KO:' not in reply and 'error' not in reply.lower():return True
        except subprocess.SubprocessError as e: print(str(e)[:140])
    return False

def run(rev,mode):
    pkg=base+'.pilot3.r'+str(rev)
    tag=f'r{rev}-{mode}'
    shell('am','force-stop',pkg)
    start=shell('am','start','-W','-n',pkg+'/'+base+'.MainActivity')
    assert 'Status: ok' in start,start
    time.sleep(9)
    tree=screen(tag+'-before','Quem está jogando')
    assert 'Perfil local ·' not in (out/(tag+'-before.xml')).read_text(), 'shelf under the chooser'
    node=next(n for n in tree.iter('node') if n.get('content-desc')=='Jogador 1' and n.get('clickable')=='true')
    x,y,X,Y=map(int,re.findall(r'\d+',node.get('bounds')))
    tap=((x+X)//2,(y+Y)//2)
    capture=None
    if mode=='host':
        mark(tag+'-begin')
        capture=host_record(tag)
        time.sleep(1.4)
    elif mode=='device':
        mark(tag+'-begin')
        capture=subprocess.Popen(['adb','shell','screenrecord','--bit-rate','5000000','--time-limit','14','/sdcard/'+tag+'.mp4'])
        time.sleep(1.3)
    # Reset only after the picker has stopped moving.
    shell('dumpsys','gfxinfo',pkg,'reset')
    mark(tag+'-input')
    # A single tap at the centre of the same avatar in every pass, including the recorded ones.
    shell('input','tap',*tap)
    time.sleep(2.85)
    mark(tag+'-done')
    if mode=='host' and capture:
        try:print(adb('emu','screenrecord','stop',timeout=15)[:180])
        except subprocess.SubprocessError:pass
        time.sleep(.8)
        for root in [Path(os.environ['ANDROID_AVD_HOME']),Path.home()/'.android',Path.cwd()]:
            for f in root.rglob(tag+'.webm'):
                if f.resolve()!=(out/f.name).resolve() and f.stat().st_size>1000:
                    (out/f.name).write_bytes(f.read_bytes())
    if mode=='device':
        if capture.poll() is None:shell('pkill','-INT','screenrecord')
        capture.wait(timeout=20)
        adb('pull','/sdcard/'+tag+'.mp4',out/(tag+'.mp4'))
    raw=shell('dumpsys','gfxinfo',pkg,'framestats')
    record(tag+'-frames.txt',raw)
    screen(tag+'-after','Perfil local · Jogador 1')
    record(tag+'-arrival.txt',shell('logcat','-d','-s','StationArrival:I','*:S'))
    shell('am','force-stop',pkg)
    stats=timeline(raw)
    result.append({'test':tag,**stats})
    record('motion.json',json.dumps(result,indent=1))
    print(tag,{k:v for k,v in stats.items() if k!='completed_ms'},flush=True)

def main():
    assert shell('getprop','ro.kernel.qemu')=='1'
    for key,value in [('animator_duration_scale',1),('transition_animation_scale',1),('window_animation_scale',1)]:
        shell('settings','put','global',key,value)
    shell('settings','put','system','accelerometer_rotation',0)
    shell('settings','put','system','user_rotation',1)
    shell('settings','put','system','sound_effects_enabled',0)
    subprocess.run(['adb','shell','media','volume','--stream','3','--set','11','--get'],timeout=15)
    shell('svc','wifi','disable')
    shell('svc','data','disable')
    record('display-gpu.txt',shell('wm','size')+'\n'+shell('getprop','ro.hardware.egl')+'\n'+
        'duration_scale='+shell('settings','get','global','animator_duration_scale'))
    try:record('host-options.txt',adb('emu','help','screenrecord','start'))
    except subprocess.SubprocessError:pass
    old=Path('previous/Station-3.0.2.apk')
    assert hashlib.sha256(old.read_bytes()).hexdigest()=='8e7bad219a76fbfb681a8743e97e395274dc1b8869b0f1190a2c57db99a059bf'
    for path in (old,Path('packages/Station-3.0.3.apk')):
        print(adb('install','-r',path,timeout=120))
        record(path.stem+'.sha256',hashlib.sha256(path.read_bytes()).hexdigest())
    # A/B then B/A to limit the effect of the first launch on a new virtual device.
    for i,order in enumerate([(2,3),(3,2),(2,3)],1):
        for rev in order:run(rev,'plain'+str(i))
    for rev in (2,3):run(rev,'device')
    run(3,'host')
    events=shell('logcat','-b','events','-d','-s','am_crash','am_anr')
    record('events.log',events)
    assert base not in events
    for rev in (2,3):
        group=[r for r in result if r['test'].startswith(f'r{rev}-plain') and 'frames' in r]
        print(rev,'plain samples',len(group),'median frames',statistics.median(r['frames'] for r in group) if group else 'unavailable')
        assert len(group)==3 and all(g['frames']>2 for g in group), 'insufficient frames'
    print('MOTION_RUN_COMPLETE')
if __name__=='__main__':main()
