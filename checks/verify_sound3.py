"""Verify the pilot's output and its player state while in foreground, away and resumed."""
import array
import re
import struct
import sys
from pathlib import Path

path=Path(sys.argv[1])
points={key:(float(ts),int(size)) for key,ts,size in [line.split() for line in (path/'sync.txt').read_text().splitlines()]}
data=(path/'qemu.wav').read_bytes()
assert data[:4]==b'RIFF' and data[8:12]==b'WAVE'
nch,hz,bps=struct.unpack_from('<HII',data,22)
assert struct.unpack_from('<H',data,34)[0]==16 and bps==nch*hz*2
def level(left,right):
    t0,start=points[left]
    t1,end=points[right]
    assert t1-t0>=2 and end>=start>=0 and end<=len(data)
    samples=array.array('h',data[start:end])
    if not samples:
        # The emulator can suspend its virtual DAC in the absence of output.
        assert left=='paused'
        print('No PCM frames written during',round(t1-t0,2),'s in background')
        return 0
    assert left=='paused' or len(samples)>hz*nch
    avg=(sum(s*s for s in samples)/len(samples))**.5
    print(left,right,'RMS',round(avg,2),'peak',max(map(abs,samples)))
    return avg
print('Audio',nch,hz,bps)
players=[]
for part,state in [('playing','started'),('paused','paused'),('resumed','started')]:
    log=(path/(part+'.txt')).read_text()
    found=re.findall(r'ID:\s*(\d+).*?type:android\.media\.MediaPlayer.*?state:'+state+r'\b.*?usage=USAGE_GAME.*?CONTENT_TYPE_MUSIC',log)
    assert found,part
    players.append(set(found))
assert set.intersection(*players),'different players'
print('Same USAGE_GAME music player active, suspended and active again')
menu=level('homepage','store')
paused=level('paused','resume')
resumed=level('resume','resumed')
assert menu>2 and resumed>2 and paused<min(resumed,menu)*.1
print('STATION_AUDIO_PASS')
