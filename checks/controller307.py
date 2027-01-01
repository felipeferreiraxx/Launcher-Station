"""Exercise USB hotplug on a disposable AVD. Do not need root or a real controller."""
import json, subprocess, sys
assert subprocess.check_output(["adb","shell","getprop","ro.kernel.qemu"]).strip()==b"1"
p=subprocess.Popen(["adb","shell","am","instrument","-w","-r","-e","reopen","yes",sys.argv[1]],stdout=subprocess.PIPE,text=True)
pad=None
binary=subprocess.run(["adb","shell","command -v uinput"],capture_output=True)
backend="uinput" if binary.returncode==0 and binary.stdout.strip() else "hid"
print("PAD_BACKEND",backend,flush=True)
try:
    for line in p.stdout:
        print(line,end="",flush=True)
        if "PAD_CONNECT_REQUEST" in line:
            pad=subprocess.Popen(["adb","shell",backend,"-"],stdin=subprocess.PIPE,text=True)
            obj={"id":1,"command":"register","name":"Station QA Pad","vid":4660,"pid":5234,"bus":"usb",
                 "configuration":[{"type":100,"data":[1]},{"type":101,"data":[304,305,307,308,310,311,314,315,316,317,318]}]}
            if backend=="hid":
                obj.pop("configuration")
                obj.pop("bus")
                # Standard 16 buttons plus two axes. Only attach/detach on the disposable emulator.
                obj["descriptor"]=[5,1,9,5,161,1,5,9,25,1,41,16,21,0,37,1,117,1,149,16,129,2,5,1,9,48,9,49,21,129,37,127,117,8,149,2,129,2,192]
            pad.stdin.write(json.dumps(obj)+"\n")
            pad.stdin.flush()
        if "PAD_DISCONNECT_REQUEST" in line and pad is not None:
            try:pad.stdin.close()
            except BrokenPipeError:pass
            pad.wait(timeout=10)
            pad=None
finally:
    if pad is not None:pad.terminate()
sys.exit(p.wait())
