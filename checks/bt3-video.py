import subprocess as sp,sys,os,json,time,base64
assert sp.check_output(['adb','shell','getprop','ro.kernel.qemu']).strip()==b'1'
backend='uinput' if sp.run(['adb','shell','command -v uinput'],capture_output=True).returncode==0 else 'hid'
print('INPUT_BACKEND',backend)
devices={}
def create(n):
    pad=sp.Popen(['adb','shell',backend,'-'],stdin=sp.PIPE,text=True)
    devices[n]=pad
    obj={"id":n,"command":"register","name":"Station Pad "+str(n),"vid":4660,"pid":5234+n,"bus":"usb",
         "configuration":[{"type":100,"data":[1]},{"type":101,"data":[304,305,307,308,310,311,314,315,316,317,318]}]}
    if backend=="hid":
        obj.pop("configuration");obj.pop("bus")
        obj["descriptor"]=[5,1,9,5,161,1,5,9,25,1,41,16,21,0,37,1,117,1,149,16,129,2,5,1,9,48,9,49,21,129,37,127,117,8,149,2,129,2,192]
    pad.stdin.write(json.dumps(obj)+"\n");pad.stdin.flush()
def close(n):
    p=devices.pop(n)
    try:p.stdin.close()
    except BrokenPipeError:pass
    p.wait(timeout=6)
record=None
local=os.getenv('LOCAL_DISC','no')
p=sp.Popen(["adb","shell","am","instrument","-w","-r","-e","bt3","yes","-e","video","yes",sys.argv[1]],stdout=sp.PIPE,text=True)
try:
    for line in p.stdout:
        print(line,end='')
        if 'PAIR_ADD' in line and not devices:create(1);time.sleep(2.5);create(2)
        if 'PAIR_VIDEO' in line and record is None:
            record=sp.Popen(['adb','shell','screenrecord','--bit-rate','3000000','--time-limit','160','/sdcard/Station308.mp4'])
        if 'SNAP ' in line:
            tag=line.strip().split('SNAP ')[-1]
            if tag.isalnum() and len(tag)<12:
                sp.run(['adb','exec-out','screencap','-p'],stdout=open('qa-'+tag+'.png','wb'),timeout=8)
        if 'PAIR_REMOVE_J2 ' in line:
            target=int(line.split()[-1])-5234
            if target not in devices:raise AssertionError(line)
            close(target)
            time.sleep(.4)
            print("After removing J2:", [s for s in sp.check_output(['adb','shell','dumpsys','input'],text=True).splitlines() if 'Station Pad' in s][:8])
        if 'PAIR_RECONNECT_J2' in line:create(target)
finally:
    if record:
        sp.run(['adb','shell','pkill','-INT','screenrecord'])
        try:record.wait(12)
        except sp.TimeoutExpired:record.terminate()
        sp.run(['adb','pull','/sdcard/Station308.mp4','Station-3.0.8.mp4'])
    for d in list(devices):close(d)
    sp.run(['adb','shell','ps','-A'],stdout=open('processes.log','w'))
sys.exit(p.wait())
