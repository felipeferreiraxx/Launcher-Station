"""Drive the unmodified signed pilot on a clean, isolated AVD via adb."""
import hashlib, re, statistics, subprocess, sys, time
from pathlib import Path
import xml.etree.ElementTree as ET

out=Path(sys.argv[1])
app='app.launcherstation.mobile.pilot3.r1'
component=app+'/app.launcherstation.mobile.MainActivity'
apk=Path('packages/Station-3.0.1.apk')
def adb(*args,timeout=40):
    return subprocess.check_output(['adb',*map(str,args)],timeout=timeout)
def shell(*args):
    return adb('shell',*args).decode().strip()
def record(name,s):
    (out/name).write_text(s+'\n')
def sleep(n=1):
    time.sleep(n)
def tap(x,y):
    shell('input','tap',x,y)
    sleep(.8)
def tree(label):
    for i in range(4):
        try:
            shell('rm','-f','/sdcard/bench.xml')
            shell('uiautomator','dump','--compressed','/sdcard/bench.xml')
            raw=adb('exec-out','cat','/sdcard/bench.xml')
            result=ET.fromstring(raw)
            (out/(label+'.xml')).write_bytes(raw)
            return list(result.iter('node'))
        except (ET.ParseError,subprocess.SubprocessError):
            sleep(1.5)
    raise ValueError(label)
def locate(nodes,label):
    for node in nodes:
        txt=node.get('content-desc','')
        if txt.startswith(label) or node.get('text')==label:
            x,y,w,h=map(int,re.findall('[0-9]+',node.get('bounds')))
            if w>x and h>y+10:return ((x+w)//2,(y+h)//2,txt)
    return None
def enter(label):
    for n in range(3):
        nodes=tree(label+'-profiles')
        if locate(nodes,'Quem está jogando?'):
            shell('input','dpad','keyevent',23)
            sleep(2)
        if locate(tree(label+'-home'),'Jogos'):return
        sleep(1)
    raise ValueError('enter '+label)
def start(kind,i):
    before=time.monotonic()
    trace=shell('am','start','-W','-n',component)
    elapsed=round((time.monotonic()-before)*1000)
    record(f'{kind}-{i:02}.txt',trace+'\nADB-ms '+str(elapsed))
    assert 'Status: ok' in trace,trace
    m=re.search('TotalTime: (\\d+)',trace)
    return int(m[1]) if m else None
def choose(label,option,want):
    tap(round(w*.946-131*u),round(27*u))
    node=locate(tree(label+'-menu'),'Tela e biblioteca')
    assert node
    tap(*node[:2])
    for step in range(7):
        pos=locate(tree(label+'-option-'+str(step)),option)
        if not pos:
            shell('input','swipe',w*2//3,h*4//5,w*2//3,h*2//5,500)
        elif want in pos[2]:
            print(label,pos[2],flush=True)
            shell('input','keyevent',4)
            sleep(2)
            assert locate(tree(label+'-back'),'Jogos')
            return
        else:
            tap(*pos[:2])
        sleep(.5)
    raise ValueError((option,want))
def measure(label):
    shell('dumpsys','gfxinfo',app,'reset')
    for i in range(10):
        sign=1 if i%2==0 else -1
        shell('input','swipe',w//2,round(99*u),round(w/2-sign*115*u),round(99*u),450)
        sleep(.36)
    sleep(.7)
    trace=shell('dumpsys','gfxinfo',app,'framestats')
    record(label+'-gfx.txt',trace)
    record(label+'-mem.txt',shell('dumpsys','meminfo',app))
    assert app in trace
    print(label, [s for s in trace.splitlines() if re.search('^Total frames|^Janky frames:|^50th percentile|^95th percentile',s)][:4],flush=True)
    assert locate(tree(label+'-after'),'Jogos')
if __name__=='__main__':
    assert shell('getprop','ro.kernel.qemu')=='1'
    record('binary.txt',hashlib.sha256(apk.read_bytes()).hexdigest()+'  '+str(apk))
    adb('install','-r',apk,timeout=120)
    shell('settings','put','system','accelerometer_rotation','0')
    shell('settings','put','system','user_rotation','1')
    shell('svc','wifi','disable')
    shell('svc','data','disable')
    cold=[]
    back=[]
    for i in range(1,11):
        shell('am','force-stop',app)
        cold.append(start('cold',i))
        sleep(6)
        enter(f'cold-{i}')
        shell('input','keyevent',3)
        sleep(2)
        back.append(start('return',i))
        sleep(1.5)
        assert locate(tree('resume-'+str(i)),'Jogos')
        print(i,cold[-1],back[-1],flush=True)
    for label,series in [('cold',cold),('return',back)]:
        if None not in series:print(label, 'TotalTime in ms, P50',statistics.median(series),'P95 nearest rank',max(series))
    w,h=sorted(map(int,re.findall('[0-9]+',shell('wm','size').splitlines()[-1])),reverse=True)
    u=min(w/756,h/450)
    measure('normal')
    choose('high','Qualidade dos efeitos','Máxima')
    measure('high')
    choose('low','Qualidade dos efeitos','Econômica')
    measure('low')
    choose('reduced','Reduzir animações','Sim')
    measure('reduced')
    errors=shell('logcat','-b','events','-d','-s','am_anr','am_crash')
    record('events.log',errors)
    assert app not in errors
    print('STATION_FRAME_TEST_PASS')
