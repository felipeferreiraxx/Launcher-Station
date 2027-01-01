"""Exercise USB hotplug on a disposable AVD. Do not need root or a real controller."""
import json, subprocess, sys
assert subprocess.check_output(["adb","shell","getprop","ro.kernel.qemu"]).strip()==b"1"
p=subprocess.Popen(["adb","shell","am","instrument","-w","-r","-e","reopen","yes",sys.argv[1]],stdout=subprocess.PIPE,text=True)
pad=None
try:
    for line in p.stdout:
        print(line,end="",flush=True)
        if "PAD_CONNECT_REQUEST" in line:
            pad=subprocess.Popen(["adb","shell","uinput","-"],stdin=subprocess.PIPE,text=True)
            obj={"id":1,"command":"register","name":"Station QA Pad","vid":4660,"pid":5234,"bus":"usb",
                 "configuration":[{"type":100,"data":[1]},{"type":101,"data":[304,305,307,308,310,311,314,315,316,317,318]}]}
            pad.stdin.write(json.dumps(obj)+"\n")
            pad.stdin.flush()
        if "PAD_DISCONNECT_REQUEST" in line and pad is not None:
            pad.stdin.close()
            pad.wait(timeout=10)
            pad=None
finally:
    if pad is not None:pad.terminate()
sys.exit(p.wait())
