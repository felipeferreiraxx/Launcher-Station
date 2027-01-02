"""Generate an original draw load in the temporary lab only. No game assets or BIOS."""
from pathlib import Path
import struct

def build():
    # 640 x 448, single framebuffer. A repeated fill load, scissor changes and
    # alternating colors. Each packet is gated by the PS2 vertical sync interrupt.
    regs = [(1,0x1a),(10<<16,0x4c),((1<<32)|160,0x4e),(0,0x18),
            ((1<<16)|(1<<17),0x47),(6,0)]
    for i in range(56):
        x0=(i%7)*7
        y0=(i%8)*3
        regs.extend([(x0|(639<<16)|(y0<<32)|(447<<48),0x40),
                     (0x80_000000|((80+i*29)%220)<<16|((40+i*17)%205)<<8|((106+i*7)%246),1),
                     (0,5),((640*16)|((448*16)<<16)|(1<<32),5)])
    gif=struct.pack('<QQ',len(regs)|0x8000|(1<<60),14)+b''.join(struct.pack('<QQ',v,r) for v,r in regs)
    code=[]
    def emit(word):code.append(word)
    def imm(reg,x):
        emit(0x3c000000|(reg<<16)|((x>>16)&65535))
        emit(0x34000000|(reg<<21)|(reg<<16)|(x&65535))
    def store(reg,base,offset):emit(0xac000000|(base<<21)|(reg<<16)|offset)
    def load(reg,base,offset):emit(0x8c000000|(base<<21)|(reg<<16)|offset)
    imm(8,0x12000000)
    imm(9,0x10006000)
    for addr,value in [(0x70,10<<9),(0x80,639<<32|447<<44),(0,1)]:
        imm(10,value);store(10,8,addr)
        imm(10,value>>32);store(10,8,addr+4)
    # Change the red channel of the final sprite on each emulated VBlank.
    imm(14,0);imm(15,0x80879b00)
    frame=len(code)
    load(10,8,0x1000)
    emit(0x314a0008) # andi t2,t2,8
    emit(0x1140fffd);emit(0) # wait for VSYNC
    store(10,8,0x1000)
    imm(11,0x100400);imm(12,len(gif)//16)
    assert regs[-3][1]==1 and len(gif)<32767
    emit(0x25ce0007);emit(0x31ce00ff)  # t6=(t6+7)&255
    emit((14<<21)|(15<<16)|(13<<11)|0x25)  # or t5,t6,t7
    store(13,11,len(gif)-48)
    fifo=len(code)
    for offset in range(0,16,4):
        load(13,11,offset);store(13,9,offset)
    emit(0x256b0010);emit(0x258cffff)
    emit(0x15800000|((fifo-len(code)-1)&0xffff));emit(0)
    emit(0x08000000|((0x100000>>2)+frame));emit(0)
    assert len(code)*4<1024
    return struct.pack('<%dI'%len(code),*code).ljust(1024,b'\0')+gif

if __name__=='__main__':
    p=Path('checks/probe309.py')
    original=p.read_text()
    old='body = struct.pack("<4I",0x25080001,0x01284821,0x08000000|(base>>2),0)'
    assert original.count(old)==1
    p.write_text(original.replace(old,'from graphics314 import build\n    body=build()'))
    t=Path('checks/parts/test.py')
    original=t.read_text()
    prefix=original[:original.index('try:\n    for attempt in range(2):')]
    body=original[original.index('        adb(\'logcat\',\'-c\')'):original.index("        if not attempt:Path('unavailable').touch()")]
    assert "tap('Continuar')" in body and 'unavailable' not in body
    t.write_text(prefix+"try:\n    for attempt in range(2):\n"+body+Path('checks/graphics314.inc').read_text())
