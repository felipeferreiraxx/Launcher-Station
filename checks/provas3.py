"""Recheck the full evidence package using the pilot APK as the reference."""
from pathlib import Path
import hashlib, re, subprocess, sys, xml.etree.ElementTree as ET
from evidence3 import require

def read(p):
    return p.read_text(encoding='utf-8')

def same(p,sha):
    require(read(p/'binary.txt').split()[0]==sha,'APK '+p.name)
    require('app.launcherstation.mobile' not in read(p/'events.log'),'crash '+p.name)

def input_test(p,sha):
    same(p,sha)
    require('Active default network: none' in read(p/'network.txt'),'rede')
    for mode in ['center','enter','button','dpad']:
        before=ET.parse(p/('before-'+mode+'.xml'))
        require(any(n.get('text')=='Quem está jogando?' for n in before.iter()),'seletor '+mode)
        require(any(n.get('content-desc')=='Jogador 1' and n.get('focused')=='true' for n in before.iter()),'foco '+mode)
        require('text="Jogos"' in read(p/(mode+'.xml')),'entrada '+mode)
        require(not (p/(mode+'-repeat.xml')).exists(),'comando repetido '+mode)
    for name,expected in [('skipped','Quem está jogando?'),('store','Projeto Grau 2'),('accessories','Controle'),('back','Jogos')]:
        require(expected in read(p/(name+'.xml')),name)
    stats=read(p/'touch.log')
    require('app.launcherstation.mobile.pilot3.r1' in stats,'registro de quadros')
    frames=re.search(r'Total frames rendered: (\d+)',stats)[1]
    missed=re.search(r'Janky frames: (\d+)',stats)[1]
    median=re.search(r'50th percentile: (\d+ms)',stats)[1]
    p95=re.search(r'95th percentile: (\d+ms)',stats)[1]
    print(f'{p.name} | Entrada sem rede, 4 comandos e pulo de abertura | {missed}/{frames} quadros com atraso | P50 {median} | P95 {p95}')

def benchmark(folder,sha):
    same(folder,sha)
    log=read(folder/'frames.log')
    require('STATION_FRAME_TEST_PASS' in log,'ensaio de fluidez')
    for event,state in [('cold','COLD'),('return','HOT')]:
        for n in range(1,11):
            trace=read(folder/f'{event}-{n:02}.txt')
            require('Status: ok' in trace and 'LaunchState: '+state in trace,event+str(n))
        print(folder.name,next(s for s in log.splitlines() if s.startswith(event+' TotalTime')))
    for option in ['normal','high','low','reduced']:
        data=read(folder/(option+'-gfx.txt'))
        require('app.launcherstation.mobile.pilot3.r1' in data,option)
        require(int(re.search(r'Total frames rendered: (\d+)',data)[1])>0,option)

def side_by_side(folder,sha):
    old=read(folder/'before2.txt')
    new=read(folder/'pilot.txt')
    require(old==read(folder/'after2.txt'),'mudança no pacote anterior')
    require('app.launcherstation.mobile.touchtest' in old and '2.0.0-touch.2' in old,'2.0')
    require(sha in new and 'app.launcherstation.mobile.pilot3.r1' in new,'3.0.1')
    require(re.search(r'uid:(\d+)',old)[1]!=re.search(r'uid:(\d+)',new)[1],'UID')
    for item in ['first2','first3','again2']:
        require('Status: ok' in read(folder/(item+'.txt')),'abertura '+item)
    require('app.launcherstation.mobile' not in read(folder/'events.log'),'instalação')
    require('STATION_SIDE_BY_SIDE_PASS' in read(folder/'teste.log'),'coexistência')
    require('text="Jogos"' in read(folder/'reopen1.xml'),'início do piloto')
    print('Instalação em paralelo | UID distinto e versão anterior preservada')

def accessories(folder,sha):
    same(folder,sha)
    output=read(folder/'devices.log')
    require('STATION_ACCESSORIES_PASS' in output and 'STATION_EXTRA_SCREEN_PASS' in output,'painéis e monitor')
    for file,label in [('gamepad96','BUTTON_A'),('gamepad105','BUTTON_R2'),('gamepad188','BUTTON_1'),
                       ('dpad22','DPAD_RIGHT'),('dpad21','DPAD_LEFT'),('keyboard45','text="Q"'),
                       ('keyboard54','text="Z"'),('keyboard62','text="SPACE"'),('after-memory','text="Jogos"'),
                       ('remove-screen','text="Jogos"')]:
        require(label in read(folder/(file+'.xml')),file)
    cursor=re.search(r'X\s+(\d+)\s+Y\s+(\d+)',read(folder/'mouse-tap.xml'))
    require(cursor is not None,'ponteiro')
    require('mInTouchMode=true' in read(folder/'before-direction.txt'),'modo de toque')
    require('mInTouchMode=false' in read(folder/'after-direction.txt'),'modo de teclas')
    print(folder.name,'| controles de diagnóstico, mouse',cursor.groups(),'e retomada com monitor removido')

def extra(root,sha,ci=False):
    for api in [29,30,34]:
        input_test(root/'entrada'/f'api-{api}',sha)
    result=ET.parse(root/'jvm'/'gestos.xml').getroot()
    require([int(result.get(k)) for k in ('tests','failures','errors','skipped')]==[15,0,0,0],'Robolectric')
    metrics=re.findall(r'PASS sdk=(\d+) .*?gestures=(\d+) events=(\d+)',result.findtext('system-out') or '')
    require(len(metrics)==10 and set(m[0] for m in metrics)=={'29','32','33','34','35'},'resultados de toque')
    print('JVM | 15 testes |',sum(int(m[1]) for m in metrics),'gestos |',sum(int(m[2]) for m in metrics),'eventos')
    if not ci:
        pad=read(root/'diagnostico'/'pad.log')
        require('PSP • return and cleanup verified' in pad and 'STATION_PASS' in pad and 'STATION_FAIL' not in pad,'diagnóstico PSP')
        require('cache-clean' in read(root/'diagnostico'/'cache.txt'),'limpeza')
        print('Station Pad | abertura, retorno e limpeza')
    require('100000 generated swipes, 7294594 checks' in read(root/'local'/'unit.log'),'modelo')
    audio=root/'som'
    same(audio,sha)
    subprocess.run([sys.executable,str(Path(__file__).with_name('verify_sound3.py')),str(audio)],check=True)

def main():
    ci=sys.argv[3:]==['--ci']
    if len(sys.argv)!=3 and not ci:raise SystemExit('python3 checks/provas3.py pasta-das-evidencias Station-3.0.1.apk [--ci]')
    root=Path(sys.argv[1])
    apk=Path(sys.argv[2])
    sha=hashlib.sha256(apk.read_bytes()).hexdigest()
    require(sha==read(root/'local'/'SHA256SUMS').split()[0],'pacote escolhido')
    subprocess.run([sys.executable,str(Path(__file__).with_name('evidence3.py')),str(root/'android'),str(apk)],check=True)
    extra(root,sha,ci)
    for api in [29,30]:
        benchmark(root/'fluidez'/f'api-{api}',sha)
    for api in [29,34]:
        accessories(root/'acessorios'/f'api-{api}',sha)
    if ci:
        print('Somente as evidências dos runners do GitHub. Station Pad e instalação com a 2.0 foram conferidos separadamente no emulador local.')
        print('STATION_CI_BUNDLE_PASS')
    else:
        side_by_side(root/'instalacao',sha)
        print('STATION_BUNDLE_PASS')

if __name__=='__main__':main()
