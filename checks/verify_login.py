"""Check a directory of unpacked per-API login runs against the delivered APK."""
import argparse
import hashlib
from pathlib import Path
from evidence3 import MATRIX, dimensions, require

def verify(folder,apk):
    digest=hashlib.sha256(apk.read_bytes()).hexdigest()
    seen=set()
    print("SHA-256",digest)
    for pilot in sorted(folder.rglob("pilot.txt")):
        d=pilot.parent
        rows=pilot.read_text().strip().splitlines()
        api=int(rows[0].split()[-1])
        require(api in MATRIX and api not in seen,"API repetida ou desconhecida")
        seen.add(api)
        android,w,h=MATRIX[api]
        require((d/"binary.txt").read_text().split()[0]==digest,"APK divergente")
        for mode in ("touch","controller","keyboard"):
            require(f"Signed pilot passed: {mode} on API {api}" in rows,mode)
            before=(d/f"before-{mode}.xml").read_text()
            after=(d/f"after-{mode}.xml").read_text()
            require("Quem está jogando" in before and "Jogador 1" in before,"seletor")
            require(("app.launcherstation.mobile.pilot3.r3" if "3.0.3" in apk.name else "app.launcherstation.mobile.pilot3.r2") in after,"pacote")
            require("Jogos" in after and "Perfil local · Jogador 1" in after and "Quem está jogando" not in after,"jogos")
        for screen in ("chooser","arrival","home","lab"):
            require(dimensions(d/(screen+".png"))==(w,h),screen+" • "+str(api))
        lab=(d/"device.txt").read_text()
        for step in ("single arrival","reduced motion","profile change","wrong and correct entry",
                     "owner data isolated","STATION_LOGIN_PASS"):
            require(step in lab,step)
        require("STATION_FAIL" not in lab,"falha na instrumentação")
        auto=(d/"automatic.xml").read_text()
        require("Perfil local · Luna" in auto and "Jogos" in auto,"entrada automática")
        require("app.launcherstation.mobile" not in (d/"events.log").read_text(),"crash ou ANR da Station")
        if api==29:
            require((d/"entry.mp4").stat().st_size>10000,"vídeo ausente")
        print(f"Android {android} • API {api} • {w} × {h} • três entradas do piloto e testes de perfil aprovados")
    require(seen==set(MATRIX),"matriz incompleta")

if __name__=="__main__":
    p=argparse.ArgumentParser()
    p.add_argument("folder",type=Path)
    p.add_argument("apk",type=Path)
    args=p.parse_args()
    verify(args.folder,args.apk)
