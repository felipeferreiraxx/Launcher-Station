"""Validate exported Station 3 AVD artifacts without trusting their filenames."""
from pathlib import Path
import argparse
import hashlib
import re
import struct
import datetime

MATRIX={29:(10,1280,720),30:(11,1920,1080),31:(12,2400,1080),
        33:(13,2560,1440),34:(14,1920,1200),35:(15,3840,2160),36:(16,2400,1080)}

def require(ok,detail):
    if not ok: raise ValueError(detail)

def dimensions(p):
    with p.open('rb') as stream:
        header=stream.read(24)
    require(header.startswith(b'\x89PNG\r\n\x1a\n'),str(p))
    return struct.unpack('>II',header[16:24])

def check_package(folder,sha):
    parallel=(folder/'parallel.txt').read_text()
    version='3.0.2' if 'packages/Station-3.0.2.apk' in parallel else '3.0.1'
    pilot='app.launcherstation.mobile.pilot3.'+('r2' if version=='3.0.2' else 'r1')
    require(sha+'  packages/Station-'+version+'.apk' in parallel,'hash do APK')
    require(parallel.count('package:')>=2 and 'Status: ok' in parallel,'início')
    require('app.launcherstation.mobile' not in (folder/'events.log').read_text(),'crash ou ANR')
    require(pilot in (folder/'parallel-graphics.log').read_text(),'sem amostra gráfica do piloto')

def check_suite(p,sha):
    folder=p.parent
    check_package(folder,sha)
    log=p.read_text()
    require('STATION_PASS cases=357 model=114100' in log and 'STATION_FAIL' not in log,'instrumentação')
    api=int(re.search(r'API (\d+)',log).group(1))
    android,w,h=MATRIX[api]
    for f in ['parallel-login','parallel-home','home','settings','library']:
        require(dimensions(folder/(f+'.png'))==(w,h),f+' dimensões na API '+str(api))
    for item in ['control=4440 keyboard=2960','150 profile scenarios','all seven store filters',
                 'wrong and correct entry','owner data isolated','12 touchscreen paths','keyboard',
                 'touch drag sequences=1500','additional wheel steps=1500','1510 wheel steps',
                 'rail presses=7400','143 launches with return','synthetic catalog','integrity failure']:
        require(item in log,'ausente '+item)
    require(log.count('installed game detected')==143,'retornos')
    require(log.count('finalScroll=')==12,'toque de sistema')
    keys=int(re.search('model=114100 keys=(\\d+)',log).group(1))
    require(keys>=7400,'comandos')
    print(f'Android {android} | API {api} | {w} × {h} | {keys} pares totais | 143 retornos')
    return api

def check_long(p,sha):
    folder=p.parent
    check_package(folder,sha)
    log=p.read_text()
    require('STATION_PASS' in log and 'STATION_FAIL' not in log,'estabilidade')
    def stamp(name):
        return datetime.datetime.fromisoformat((folder/(name+'.txt')).read_text().strip().replace('Z','+00:00'))
    elapsed=int((stamp("end")-stamp("start")).total_seconds())
    cycles=int(re.search(r'completed cycles=(\d+)',log).group(1))
    require(elapsed>=7200 and cycles>=1 and 'API 30 ' in log,'duração ou dispositivo')
    launches=log.count("installed game detected")
    require(launches==cycles//120,'retornos no ensaio longo')
    print(f'Estabilidade Android 11 | {elapsed} s entre registros externos | {cycles} ciclos | {launches} retornos adicionais')

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('folder',type=Path)
    parser.add_argument('apk',type=Path)
    args=parser.parse_args()
    sha=hashlib.sha256(args.apk.read_bytes()).hexdigest()
    print('SHA-256 do piloto',sha)
    reports=sorted(args.folder.rglob('device.txt'))
    completed=[check_suite(p,sha) for p in reports]
    require(sorted(completed)==sorted(MATRIX),'matriz incompleta ou repetida')
    stability=list(args.folder.rglob('soak.txt'))
    require(len(stability)==1,'ensaio de duas horas')
    check_long(stability[0],sha)
    videos=list(args.folder.rglob('tour.mp4'))
    require(len(videos)==1 and videos[0].stat().st_size>100000 and 'STATION_TOUR_PASS' in (videos[0].parent/'tour.txt').read_text(),'tour')
    print('7 APIs, 31.080 pares de controle e 20.720 de teclado no carrossel')
    print('10.500 arrastos diretos, 84 gestos via Android, 10.570 eventos de roda, 1.050 cenários de perfil e 1.001 retornos')
if __name__=='__main__':main()
