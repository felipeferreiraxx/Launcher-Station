import subprocess as sp, time, sys, re, xml.etree.ElementTree as ET, os
from pathlib import Path
api=sys.argv[1]
pkg="app.launcherstation.mobile.pilot3.r5"
act=pkg+"/app.launcherstation.mobile.MainActivity"
out=Path("out")
def adb(*args,timeout=20):
    return sp.check_output(["adb",*map(str,args)],timeout=timeout)
def shell(*args):
    return adb("shell",*args).decode(errors="replace").strip()
def key(btn):
    shell("input","keyevent","KEYCODE_"+btn)
def shot(name):
    (out/(name+".png")).write_bytes(adb("exec-out","screencap","-p"))
def tree():
    for _ in range(3):
        try:
            shell("uiautomator","dump","/sdcard/qa.xml")
            raw=adb("exec-out","cat","/sdcard/qa.xml")
            (out/"last.xml").write_bytes(raw)
            return ET.fromstring(raw)
        except Exception as e:print(e);time.sleep(.5)
    raise RuntimeError("UI sem hierarquia")
def labels(root):
    return [s for n in root.iter("node") for s in [n.get("content-desc"),n.get("text")] if s]
def find(label,tries=3,press=True):
    for _ in range(tries):
        root=tree()
        for n in root.iter("node"):
            if label not in (n.get("content-desc"),n.get("text")):continue
            x,y,r,b=map(int,re.findall(r"-?\d+",n.get("bounds")))
            if r<=x or b<=y:continue
            print("UI",label,x,y,r,b)
            if press:shell("input","tap",(x+r)//2,(y+b)//2);time.sleep(.72)
            return root
        print("UI atual",labels(root)[:32])
        time.sleep(1)
    raise RuntimeError("Faltou "+label)
def enter():
    shell("am","start","-W","-n",act)
    time.sleep(8)
    for attempt in range(6):
        ui=labels(tree())
        if "Explorar" in ui:return
        if "Quem está jogando?" in ui:
            key("DPAD_CENTER")
        time.sleep(3)
    raise RuntimeError("Perfil não abriu")
def openlist():
    find("Explorar")
    find("PSP")
    find("Downloads")
    find("Atualizar catálogo")
    return find("Neon Sprint",press=False)
def startfilm(name):
    return sp.Popen(["adb","shell","screenrecord","--bit-rate","3500000","--time-limit","150","/sdcard/"+name+".mp4"])
def finish(rec,name):
    try:shell("pkill","-2","screenrecord")
    except Exception:pass
    try:rec.wait(12)
    except Exception:rec.terminate()
    adb("pull","/sdcard/"+name+".mp4",str(out/(name+".mp4")),timeout=45)
def launch(name,tag):
    adb("logcat","-c")
    find(name)
    for i in range(7):
        time.sleep(.74)
        print("ACTIVITY",shell("dumpsys window | grep -m 1 mCurrentFocus || true"))
        if i in (1,3):shot(tag+"-boot"+str(i))
    print(shell("logcat -d -v brief | grep -iE 'ppsspp|NativeApp|PSP:|EBOOT|AndroidRuntime|Fatal signal|dlopen|UnsatisfiedLink|PSP_GAME|[.]iso|FATAL EXCEPTION|org.ppsspp|PspPlayer|PSPActivity|EmuThread|NativeActivity|libretro' | tail -100"))
    print(shell("logcat -b crash -d -v brief | tail -35"))
    focus=shell("dumpsys window | grep -m 1 mCurrentFocus || true")
    print("FOCUS",focus)
    shot(tag+"-menu")
    def hold(x,y,ms):
        shell("input","touchscreen","swipe",x,y,x,y,ms)
    hold(1129,563,1000)
    time.sleep(1)
    hold(725,655,1000)
    time.sleep(1)
    for i,k in enumerate(["DPAD_LEFT","DPAD_RIGHT","DPAD_RIGHT","DPAD_LEFT"]):
        hold(51 if k=="DPAD_LEFT" else 157,304,700);time.sleep(.4)
        if i==2:shot(tag+"-play")
    time.sleep(1.5)
    return "PpssppActivity" in focus or "PspPlayer" in focus or "Ppsspp" in focus
enter()
shot("01-home")
rec=startfilm("Station-"+api)
try:
    time.sleep(1)
    a=openlist()
    print("CATALOGO",labels(a))
    shot("02-catalog")
    for i,n in enumerate(["Neon Sprint","Pulso Orbital"]):
        find(n)
        time.sleep(1.8)
        a=find(n,press=False)
        print("INSTALACAO",labels(a))
        shot("03-installed-"+str(i))
        assert any(n+" disponível offline" in lab for lab in labels(a)) or sum("Jogar" in lab for lab in labels(a))>=i+1
    print("DUAS INSTALACOES OK")
    print(shell("logcat -d -s StationQA:I"))
    neon=launch("Neon Sprint","04")
finally:
    finish(rec,"Station-"+api)
shell("am","force-stop",pkg)
enter()
rec=startfilm("Orbital-"+api)
try:
    a=openlist();print("REABERTO",labels(a))
    pulso=launch("Pulso Orbital","05")
finally:finish(rec,"Orbital-"+api)
assert neon and pulso, "Falha ao manter o player em primeiro plano"
print("E2E OK",api)