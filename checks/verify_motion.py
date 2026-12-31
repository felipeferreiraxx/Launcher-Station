"""Recompute the 3.0.3 comparison from raw Android framestats and check the APK and screens."""
import argparse
from hashlib import sha256
import json
from math import ceil
from pathlib import Path
from statistics import median
import xml.etree.ElementTree as ET

BASELINE="8e7bad219a76fbfb681a8743e97e395274dc1b8869b0f1190a2c57db99a059bf"
DEVICES={"29-bench720","30-bench540","29-benchMesaSD","29-benchMesa","29-benchMesaHD","30-benchMesa","30-bench432","34-bench540"}
ORDER=["r2-plain1","r3-plain1","r3-plain2","r2-plain2","r2-plain3","r3-plain3","r2-device","r3-device","r3-host"]

def require(ok,reason):
    if not ok:raise ValueError(reason)

def recalc(path):
    times=[]
    first_i=last_i=None
    for line in path.read_text().splitlines():
        row=line.strip().split(",")
        if "IntendedVsync" in row and "FrameCompleted" in row:
            first_i,last_i=row.index("IntendedVsync"),row.index("FrameCompleted")
        elif first_i is not None and len(row)>last_i and row[0].isdigit():
            start,end=int(row[first_i]),int(row[last_i])
            if start>0 and 0<=end-start<10**10:times.append((start,end))
    require(len(times)>2,str(path))
    t0=min(start for start,end in times)
    ms=sorted({(end-t0)/10**6 for _,end in times if end<=t0+1480*10**6})
    require(len(ms)>2,"Short trace "+str(path))
    gaps=[b-a for a,b in zip([0]+ms,ms+[1480])]
    return dict(frames=len(ms),worst_ms=round(max(gaps),2),
        p95_ms=round(sorted(gaps)[ceil(.95*len(gaps))-1],2),
        gaps_100=sum(x>100 for x in gaps),completed_ms=[round(x,2) for x in ms])

def verify(folder,apk):
    digest=sha256(apk.read_bytes()).hexdigest()
    print("SHA-256",digest)
    seen=set()
    for file in sorted(folder.rglob("motion.json")):
        d=file.parent
        test=d.parent.name.removeprefix("prova-")
        require(test in DEVICES and test not in seen,test)
        seen.add(test)
        for v,h in [(2,BASELINE),(3,digest)]:
            require((d/f"Station-3.0.{v}.sha256").read_text().strip()==h,"Hash "+test)
        require("duration_scale=1" in (d/"display-gpu.txt").read_text(),"Escala do Android")
        require("MOTION_RUN_COMPLETE" in (d/"measurement.log").read_text(),"Incompleto "+test)
        require("app.launcherstation.mobile" not in (d/"events.log").read_text(),"Falha do app "+test)
        entries=json.loads(file.read_text())
        require([e['test'] for e in entries]==ORDER,"Ordem "+test)
        for e in entries:
            key=e["test"]
            package="app.launcherstation.mobile.pilot3."+key[:2]
            before=(d/(key+"-before.xml")).read_text()
            after=(d/(key+"-after.xml")).read_text()
            require(package in before and "Quem está jogando" in before and "Perfil local ·" not in before,"Seletor "+key)
            require(any(n.get("content-desc")=="Jogador 1" and n.get("clickable")=="true"
                        for n in ET.fromstring(before).iter("node")),"Avatar "+key)
            require(package in after and "Perfil local · Jogador 1" in after and "Jogos" in after,"Menu "+key)
            require(e==dict(test=key,**recalc(d/(key+"-frames.txt"))),"Divergência "+test+" "+key)
        print(test)
        for rev in (2,3):
            sample=[e for e in entries if e["test"].startswith("r%d-plain"%rev)]
            values=[median(e[key] for e in sample) for key in ("frames","p95_ms","worst_ms","gaps_100")]
            print("3.0.%d"%rev,"medianas • quadros %d • p95 %.2f ms • maior intervalo %.2f ms • pausas acima de 100 ms %d"%tuple(values))
    require(seen==DEVICES,"Matriz incompleta "+str(sorted(DEVICES-seen)))

if __name__=="__main__":
    p=argparse.ArgumentParser()
    p.add_argument("folder",type=Path)
    p.add_argument("apk",type=Path)
    args=p.parse_args()
    verify(args.folder,args.apk)
