"""Assemble a blank R5900 timing probe, only for instrumentation assets."""
from pathlib import Path
import struct, subprocess, tempfile
out = Path("app/src/androidTest/assets")
out.mkdir(exist_ok=True, parents=True)
with tempfile.TemporaryDirectory() as tmp:
    p = Path(tmp)
    base = 0x100000
    # Integer loop. No artwork, sound, firmware or game data. Only VBlank is measured.
    body = struct.pack("<4I",0x25080001,0x01284821,0x08000000|(base>>2),0)
    eh = struct.pack("<16sHHIIIIIHHHHHH", b"\x7fELF\x01\x01\x01",2,8,1,base,52,0,0x20924001,52,32,1,40,0,0)
    ph = struct.pack("<8I",1,4096,base,base,len(body),len(body),5,4096)
    (p/"STTN_309.00").write_bytes((eh+ph).ljust(4096,b"\0")+body)
    (p/"SYSTEM.CNF").write_bytes(b"BOOT2 = cdrom0:\\STTN_309.00;1\r\nVER = 1.00\r\nVMODE = NTSC\r\n")
    subprocess.run(["xorriso","-as","mkisofs","-quiet","-iso-level","1","-V","STATION_LAB","-o",out/"lab309.iso",p],check=True)
