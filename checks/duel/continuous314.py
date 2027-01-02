#!/usr/bin/env python3
"""Short, silent test of a release APK in a fresh Android emulator.
The controller accepts only a fixed list of game buttons, in-app taps and capture markers.
No commands, file names, host names, credentials or media come from the controls file.
"""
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


import io,json,base64,threading,struct,math,hashlib,signal
from pathlib import Path
from PIL import Image,ImageStat
from datetime import datetime,timezone

assert os.environ['GITHUB_ACTIONS']=='true' and os.environ['ANDROID_SERIAL']=='emulator-5580'
assert sh('getprop','ro.kernel.qemu')=='1' or sh('getprop','ro.boot.qemu')=='1'
repo=os.environ['GITHUB_REPOSITORY']
run=int(os.environ['GITHUB_RUN_ID'])
stage=int(os.environ['STAGE'])
end=int(os.environ['DEADLINE'])
branch=os.environ['BUTTONS']
release_path=f'repos/{repo}/releases/{stage}'
controls=f'repos/{repo}/contents/checks/duel/keys/{run}.json'
pkg='app.launcherstation.mobile.station.bt3'
clock=time.monotonic
begin=clock()
def elapsed():return round(clock()-begin,2)
place=Path(os.environ['RUNNER_TEMP'])/'clips'
place.mkdir()
def ask(*args,data=None):
    p=subprocess.run(['gh','api',*args],input=data,capture_output=True,timeout=18)
    if p.returncode:raise RuntimeError('GitHub request unavailable')
    return json.loads(p.stdout)
check=ask(release_path)
assert check['draft']
assert check['tag_name']==os.environ['TAG'] and check['target_commitish']==os.environ['SOURCE'] and check['prerelease']
def message(title,picture=None):
    text='Station 3.0.14 · Android 14 · sessão temporária sem áudio\n\n'+title
    if picture:
        text+='\n\n<details><summary>Quadro de diagnóstico</summary>\n\n![Tela do emulador](data:image/jpeg;base64,'+picture+')\n\n</details>'
    assert len(text)<110000
    ask('-X','PATCH',release_path,'--input','-',data=json.dumps({'body':text}).encode())

def tap(x,y):
    if not (0<=x<1600 and 0<=y<720):raise ValueError('Outside app screen')
    sh('input','tap',int(x),int(y))
def button(label,optional=False,game=False):
    for attempt in range(4):
        nodes=screen()
        buttons=[]
        for n in nodes:
            labels=[n.get(k,'') for k in ('content-desc','text')]
            if game:
                if not any('tenkaichi' in x.casefold() or 'dbz3' in x.casefold() or '21678' in x or 'bt3' in x.casefold() or 'jogar ou baixar' in x.casefold() for x in labels):continue
            elif not any(v.casefold()==label.casefold() for v in labels):continue
            x,y,u,v=map(int,re.findall(r'\d+',n.get('bounds')))
            if u-x>12 and v-y>8:buttons.append((n.get('clickable')=='true',(x+u)//2,(y+v)//2))
        if buttons:
            _,x,y=max(buttons)
            tap(x,y)
            print('STATION_UI',label,flush=True)
            time.sleep(2);return True
        if optional:return False
        if game:sh('input','swipe','965','598','965','258','410')
        time.sleep(1.5)
    raise RuntimeError('Missing expected button '+label)

def display():
    raw=subprocess.check_output(['adb','exec-out','screencap'],timeout=14)
    w,h,fmt=struct.unpack('<III',raw[:12])
    if w!=1600 or h!=720 or fmt not in (1,2) or len(raw)<w*h*4+12:
        return Image.open(io.BytesIO(subprocess.check_output(['adb','exec-out','screencap','-p'],timeout=14))).convert('RGB')
    return Image.frombytes('RGB',(w,h),raw[-w*h*4:],'raw','RGBX')
def serial(im):
    for w,q in [(720,69),(620,57),(520,49),(440,39)]:
        pic=im.resize((w,round(w*im.height/im.width)),Image.Resampling.BILINEAR)
        sink=io.BytesIO();pic.save(sink,format='JPEG',quality=q)
        if sink.tell()<35700:return base64.b64encode(sink.getvalue()).decode()
    return None

def focus():
    w=sh('dumpsys','window')
    for line in w.splitlines():
        if 'mCurrentFocus=' in line:
            if pkg not in line:return 'other'
            if 'Ps2Player' in line:return 'ps2'
            return 'station'
    return 'unknown'
def status():
    events=adb('logcat','-b','events','-d','-s','am_anr','am_crash')
    trace=adb('logcat','-d','-s','StationPS2:I','libc:F','AndroidRuntime:E')
    alive=bool(re.search(r'Clock active EE=\d+',trace))
    native='Fatal signal' in trace and (pkg+':ps2' in trace or pkg+':ps2' in events)
    fail=any(pkg in l for l in events.splitlines())
    line=re.findall(r'Started EE=(\d+) output=(\d+x\d+) vk=(\w+)',trace)
    stats=re.findall(r'Sample ms=(\d+) ticks=(\d+) swaps=(\d+) omitted=(\d+) ee=75',trace)
    measure=''
    if stats:
        m,t,s,d=map(int,stats[-1])
        measure=f' hz={1000*t/m:.1f} gl={1000*s/m:.1f} skipped={d}'
    return f'game={focus()}{measure} clock={int(alive)} crash={int(fail or native)} engine={line[-1] if line else "starting"}'

# Regular screenrecord while a clip is marked. Independently take small frames for the
# live diagnostic and to recover footage if a system encoder is missing on the AVD.
shots=[];last=None;lock=threading.Lock();finished=threading.Event()
recording=False
def watch():
    global last
    while not finished.is_set():
        try:
            pic=display()
            if pic.width==1600 and pic.height==720:
                stamp=elapsed()
                fn=place/('frame%06d.jpg'%len(shots))
                pic.resize((1120,504),Image.Resampling.BILINEAR).save(fn,quality=86)
                with lock:
                    shots.append((stamp,fn));last=(stamp,pic)
        except Exception:pass
        finished.wait(2.8 if recording else 1.8)
clips=[];active=None
def record():
    global active,recording
    if active is not None:return
    num=len(clips)
    short=f'/sdcard/rehearsal{num}.mp4'
    proc=subprocess.Popen(['adb','shell','screenrecord','--size','1280x576','--bit-rate','3600000','--time-limit','170',short],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
    active=(elapsed(),short,proc)
    recording=True
def stop(keep=True):
    global active,recording
    if active is None:return
    start,short,proc=active;active=None;recording=False
    endclip=elapsed()
    try:
        pid=sh('pidof','screenrecord') if proc.poll() is None else ''
        if re.fullmatch(r'\d+',pid):sh('kill','-2',pid)
    except Exception:pass
    try:proc.wait(timeout=7)
    except subprocess.TimeoutExpired:proc.terminate()
    if not keep:return
    dest=place/('capture%d.mp4'%len(clips))
    try:
        adb('pull',short,dest)
        length=float(subprocess.check_output(['ffprobe','-v','error','-show_entries','format=duration','-of','csv=p=0',dest],timeout=10))
        if length<.86*(endclip-start) or length>1.08*(endclip-start) or length<2:raise ValueError()
        sample=subprocess.check_output(['ffmpeg','-loglevel','error','-ss',str(length*.53),'-i',dest,'-frames:v','1','-f','image2pipe','-vcodec','mjpeg','-'],timeout=18)
        if max(ImageStat.Stat(Image.open(io.BytesIO(sample))).stddev)<7:raise ValueError()
    except Exception:dest=None
    clips.append((start,endclip,dest))
def recent(n):
    clips.append((max(.1,elapsed()-n),elapsed(),None))
def encode():
    # One Android recording, native presentation timestamps, no joins or interpolation.
    assert clips
    start,endclip,dest=clips[-1]
    assert dest and endclip-start>=15, "No valid continuous Android recording"
    target='Station-3.0.14-Duelo.mp4'
    subprocess.run(['ffmpeg','-nostdin','-v','error','-i',dest,'-map','0:v:0','-c:v','copy','-an','-movflags','+faststart',target],check=True,timeout=75)
    length=float(subprocess.check_output(['ffprobe','-v','error','-show_entries','format=duration','-of','csv=p=0',target],timeout=10))
    assert abs(length-(endclip-start))<max(3,.1*(endclip-start))
    print('STATION_314_REALTIME_OK',round(length,2),round(endclip-start,2),flush=True)

# Only fixed actions are accepted. No remote shell command input.
buttons={'start':'SPACE','select':'TAB','x':'K','o':'L','sq':'J','tri':'I','up':'W','dn':'S','lt':'A','rt':'D',
    'l1':'BUTTON_L1','l2':'BUTTON_L2','r1':'BUTTON_R1','r2':'BUTTON_R2'}
def click_game(action):
    if action=='retry':button('Tentar de novo')
    elif action=='continue':button('Continuar')
    elif action=='parts':button('Jogar por partes · usa internet')
    elif action=='solo':button('Jogar solo')
    elif action=='play':button('Jogar')
    elif action=='card':button('PS2',game=True)
    elif action=='downloads':button('Downloads')
    elif action=='login':button('Jogador 1')
    elif action=='menu':sh('input','keyevent','KEYCODE_M')
    elif action=='stable':button('Estável')
    elif action=='vk':button('Usar Vulkan')
    elif action=='yes':sh('input','keyevent','KEYCODE_ENTER')
    elif action=='back':sh('input','keyevent','KEYCODE_BACK')
    elif action=='open':sh('am','start','-W','-n',pkg+'/app.launcherstation.mobile.MainActivity')
    elif action in buttons or action.startswith('hold') and action[4:] in buttons:
        long=action.startswith('hold')
        key=buttons[action[4:] if long else action]
        if long:sh('input','keyevent','--longpress','KEYCODE_'+key)
        else:sh('input','keyevent','KEYCODE_'+key)
    elif re.fullmatch(r't\d{1,4},\d{1,3}(,\d{1,4})?',action):
        parts=list(map(int,action[1:].split(',')))
        x,y=parts[:2]
        if 0<=x<1600 and 0<=y<720 and focus() in ('ps2','station'):
            if len(parts)>2:sh('input','swipe',x,y,x,y,min(2500,parts[2]))
            else:tap(x,y)
    elif re.fullmatch(r'w[0-9]{1,4}',action):time.sleep(min(7,int(action[1:])/1000))
    elif action=='rec':record()
    elif action=='stop':stop()
    elif action=='discard':stop(False)
    elif action=='drop' and len(clips)>0:clips.pop()
    elif re.fullmatch(r'last\d{1,3}',action):recent(min(160,int(action[4:])))
    elif action=='skip':pass
    time.sleep(.15)
def controls_now():
    try:
        obj=ask('-X','GET',controls,'-f','ref='+branch)
        if obj.get('size',5000)>1300:return None
        result=json.loads(base64.b64decode(obj['content']))
        if result.get('run')!=run or not isinstance(result['seq'],int) or not isinstance(result['keys'],str):return None
        if not re.fullmatch('[a-z0-9, ]{1,480}',result['keys']):return None
        return result
    except Exception:return None
def preview():
    with lock:cur=last
    details=status()
    if not cur or 'game=other' in details:return None,details
    return serial(cur[1]),details
def start_ui():
    time.sleep(3)
    button('Jogar')
    button('Rápido')
    button('Jogar solo')
    return 'Jogo local · modo avião'
message('Biblioteca e instalação offline verificadas. Testando a entrada na luta.')
assert sh('settings','get','global','airplane_mode_on')=='1'
assert 'versionCode=44 ' in sh('dumpsys','package',pkg)
adb('logcat','-c')
thread=threading.Thread(target=watch,daemon=True);thread.start()
try:
    phase=start_ui()
except Exception as e:
    phase='Conferir tela de abertura'
    print('STATION_UI_CHECK',type(e).__name__)
passed=False
number=0;updated=-100;lastinput=elapsed()
while elapsed()<2200 and time.time()<end-240:
    obj=controls_now()
    if obj and obj['seq']>number:
        number=obj['seq'];lastinput=elapsed()
        keys=obj['keys'].split()[:42]
        if keys in (['finish'],['finishvideo']):
            if keys==['finishvideo']:
                (place.parent/'approved-video').touch()
            passed=True
            break
        if keys==['cancel']:
            stop(False);finished.set();message('Teste encerrado sem divulgação de vídeo.');raise SystemExit(1)
        phase='Comandos aplicados'
        for step in keys:
            try:click_game(step)
            except Exception as ex:
                print('INPUT_STATUS',type(ex).__name__)
                phase='Conferir tela';break
        time.sleep(1.55)
        updated=-100
    if active and elapsed()-active[0]>155:stop()
    if elapsed()-updated>=13:
        try:
            picture,detail=preview()
            label=f'{phase} · passo {number} · {int(elapsed())} s · {detail} · rec={int(recording)} · cortes={[(round(b-a),int(p is not None)) for a,b,p in clips]}'
            message(label,picture);updated=elapsed()
        except Exception as exc:
            print('STATION_PREVIEW_CHECK',type(exc).__name__,flush=True)
    if elapsed()-lastinput>510:break
    time.sleep(3.6)
stop()
finished.set();thread.join(timeout=8)
assert focus()=='ps2'
encode()
detail=status()
print("STATION_314_END",detail,flush=True)
picture,_=preview()
assert passed and "clock=1" in detail and "crash=0" in detail
trace=adb('logcat','-d','-s','StationPS2:I')
assert 'Started EE=75 output=480x360 vk=false direct=true safeGL=true scale=50' in trace
samples=re.findall(r'Sample ms=(\d+) ticks=(\d+) swaps=(\d+) omitted=(\d+) ee=75',trace)
assert len(samples)>=3
count=max(2,int((clips[-1][1]-clips[-1][0])/3)-1)
batch=[tuple(map(int,row)) for row in samples[-count:]]
ms,frames,swaps,skipped=map(sum,zip(*batch))
assert ms>=5500 and frames>0 and swaps>0
print('STATION_314_LAST_SAMPLES ms=',ms,'hz=',round(1000*frames/ms,2),'gl_swaps_s=',round(1000*swaps/ms,2),'skipped=',skipped,flush=True)
assert sh('settings','get','global','airplane_mode_on')=='1'
message('Teste no emulador Android 14 com processamento gráfico por software. Gravação contínua, sem áudio e sem aceleração. O desempenho do Moto G34 ainda precisa de validação.')
