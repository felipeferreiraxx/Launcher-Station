"""Static checks for Launcher Station, including upgrades that keep the same test signer."""
from pathlib import Path
import argparse, hashlib, io, re, subprocess, wave, zipfile
import os

def run(tool,*args):
    folder=Path(os.environ['ANDROID_HOME'])/'build-tools'/'35.0.0'
    return subprocess.check_output([str(folder/tool),*map(str,args)],text=True,stderr=subprocess.STDOUT)

def expect(cond,why):
    if not cond: raise RuntimeError(why)

def inspect(apk,pilot=False,bt3=False):
    report=run('apksigner','verify','--verbose','--print-certs',apk)
    expect('Verified using v2 scheme (APK Signature Scheme v2): true' in report,"assinatura v2 inválida")
    signer=re.search(r'Signer #1 certificate SHA-256 digest: ([0-9a-f]{64})',report).group(1)
    run('zipalign','-c','4',apk)
    badging=run('aapt2','dump','badging',apk)
    app_id="app.launcherstation.mobile.station.bt3" if bt3 else "app.launcherstation.mobile.station.single" if pilot else "app.launcherstation.mobile"
    expect(f"package: name='{app_id}'" in badging,"identificador mudou")
    if pilot:
        expect("application-debuggable" not in badging,"piloto depurável")
        label={41:"3.0.11",42:"3.0.12",43:"3.0.13"}.get(int(re.search("versionCode='([0-9]+)'",badging).group(1)))
        expect(label is not None and f"versionName='{label}'" in badging,"versão sem identificação aprovada")
        expect((f"application-label:'Station {label} • BT3'" if bt3 else f"application-label:'Station {label}'") in badging,"nome do piloto incorreto")
    expect("launchable-activity: name='app.launcherstation.mobile.MainActivity'" in badging,"sem atividade principal")
    expect("minSdkVersion:'26'" in badging or "sdkVersion:'26'" in badging,"Android mínimo incorreto")
    expect("targetSdkVersion:'36'" in badging,"SDK alvo incorreto")
    permissions=[line for line in run('aapt2','dump','permissions',apk).splitlines() if 'uses-permission' in line]
    expected=[] if "versionCode='9'" in badging or "versionCode='8'" in badging or "versionCode='7'" in badging else ["uses-permission: name='android.permission.INTERNET'"]
    if "versionCode='40'" in badging or "versionCode='41'" in badging or "versionCode='42'" in badging or "versionCode='43'" in badging:
        expected += ["uses-permission: name='android.permission."+p+"'" for p in ["FOREGROUND_SERVICE","FOREGROUND_SERVICE_DATA_SYNC","WAKE_LOCK","POST_NOTIFICATIONS"]]
    expect(sorted(permissions)==sorted(expected),"permissão inesperada "+str(permissions))
    return signer,int(re.search("versionCode='([0-9]+)'",badging).group(1))

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('apk',type=Path)
    parser.add_argument('--previous',type=Path)
    parser.add_argument('--pilot',action='store_true')
    parser.add_argument('--bt3',action='store_true')
    args=parser.parse_args()
    signer,code=inspect(args.apk,args.pilot,args.bt3)
    if args.previous:
        old,previous=inspect(args.previous,args.pilot,args.bt3)
        expect(signer==old and code>previous,"certificado diferente ou versão não crescente")
        print('Mesmo certificado, código de versão',previous,'→',code)
    if args.pilot:
        expect(code==43,'versão do piloto incorreta')
        if args.bt3:
            expect(args.previous is not None,'APK anterior obrigatório para testar a atualização')
            expect(previous==42 and hashlib.sha256(args.previous.read_bytes()).hexdigest()=='7da900e22924ab7ee5fef02f547cda2185cfcc66eab1a91b675f5e60e77a7230',
                   'a versão anterior precisa ser a 3.0.12 distribuída')
        expect(signer=='e64fee08b7f7acbad827e18c596efeb2aadb2bf1ea41893e53fca1ab1bf057a7','o certificado permanente da Station mudou')
    print('Certificado SHA-256',signer)
    with zipfile.ZipFile(args.apk) as pkg:
        expect(pkg.testzip() is None,"CRC inválido")
        files=set(pkg.namelist())
        expect('classes.dex' in files,"DEX ausente")
        expect(not any(f.endswith(('.p12','.keystore','.pem','.jks','.apk','.aab')) for f in files),'arquivo privado ou instalador aninhado')
        # AAPT2 may shorten physical filenames in release variants. Resolve by compiled ID.
        resource_table=run('aapt2','dump','resources',args.apk)
        if args.pilot: expect("https://16.59.246.64" in resource_table,"origem do piloto ausente")
        table={}
        key=None
        for line in resource_table.splitlines():
            header=re.search(r'^\s*resource 0x[0-9a-fA-F]+\s+(?:[\w.]+:)?([\w]+/[\w.]+)',line)
            if header:
                key=header.group(1)
                continue
            entry=re.search(r'\(file\)\s+(res/[^\s]+)',line)
            if entry and key: table[key]=entry.group(1)
        def asset_path(kind,name):
            key=kind+'/'+name
            expect(key in table and table[key] in files,'recurso ausente '+key)
            return table[key]
        unique=set()
        effects=['move','confirm','panel','back','favorite','startup','tab','game_start']
        if code>=30:
            effects+=['signin','sleep','error','notice','complete']
            expect(pkg.read(asset_path('raw','orbital'))[:4]==b'OggS','trilha ausente')
            for asset in ['orbit','tiles']:
                expect(pkg.read(asset_path('drawable',asset))[8:12]==b'WEBP','arte 3.0')
        for name in effects:
            key=asset_path('raw',name)
            expect(pkg.getinfo(key).compress_type==zipfile.ZIP_STORED,key+' não acessível diretamente pelo SoundPool')
            data=pkg.read(key)
            with wave.open(io.BytesIO(data)) as wav:
                expect(wav.getnframes()>0 and wav.getnchannels() in (1,2) and wav.getsampwidth()==2,'PCM inválido')
                expect(wav.getnframes()*wav.getsampwidth()*wav.getnchannels()<1000000,'efeito longo')
                expect(any(wav.readframes(wav.getnframes())), 'efeito silencioso')
            unique.add(hashlib.sha256(data).digest())
        expect(len(unique)==len(effects),'efeitos repetidos')
        banned=['card'+str(n) for n in range(8)]+['cosmos']+['bg'+str(n) for n in range(1,8)]
        for name in banned:
            expect('drawable/'+name not in table and not any(f.endswith('/'+name+'.webp') for f in files),'arte descontinuada '+name)
        dex=b''.join(pkg.read(f) for f in files if re.fullmatch(r'classes[0-9]*\.dex',f))
        if code>=43:
            expect(b'DownloadIndex;' in dex and b'DownloadRecord;' in dex and b'.station-v1' in dex,'recuperação de jogos ausente')
        if code>=42:
            expect(b'DiscProvider;' in dex and b'PieceReader;' in dex and b'NetworkDisc;' in dex,'Leitor por partes ausente')
            expect(b'127.0.0.1:9831' not in dex,'Servidor do laboratório na distribuição')
        if code>=40:
            for clazz in (b'CatalogDownloads',b'StationDownloadService',b'BoxArt',b'GameCover'):
                expect(b'Lapp/launcherstation/mobile/'+clazz+b';' in dex,'componente ausente '+str(clazz))
            expect(b'station.ready' in dex and b'station.transfer' in dex,'canais de notificação ausentes')
            expect(b'StationLab;' not in dex and b'MediaFixture;' not in dex,'instrumentação no piloto')
        if code>=34:
            expect(b'Lapp/launcherstation/mobile/StationPad;' in dex,'controle Station ausente')
            expect(b'ShowTouchControls = False' in dex,'configuração do controle PSP ausente')
        if code>=14:
            expect(b'Lorg/ppsspp/ppsspp/PpssppActivity;' in dex,'atividade de PSP ausente')
            for abi in ('arm64-v8a','x86_64'):
                lib='lib/'+abi+'/libppsspp_jni.so'
                expect(pkg.read(lib)[:4]==b'\x7fELF','motor de PSP inválido')
            expect({'assets/licenses/PPSSPP.txt','assets/licenses/Station.txt','assets/compat.ini'}<=files,'recursos do motor ausentes')
            print('Motor integrado, licenças e duas arquiteturas verificadas.')
        if args.bt3:
            for abi,digest in [('arm64-v8a','7e82b7f980771e3982e5816a356a5249301880c9ba675fafec14c7f73668b3da'),
                               ('x86_64','5b5229785bc8c4ea650f7d1131ad4c8d21ff91371e1b7763aa5601b563a099c4')]:
                expect(pkg.read('lib/'+abi+'/libstationgpu.so')[:4]==bytes.fromhex('7f454c46'),'verificação Vulkan ausente')
                expect(hashlib.sha256(pkg.read('lib/'+abi+'/libPlay.so')).hexdigest()==digest,'motor incorreto '+abi)
            expect(b'SLUS_216.78' in dex and b'SLES_549.45' in dex and b'video.gshandler' in dex and b'station.ee' in dex,'BT3 ausente')
        if code>=18:
            expect(b'Lapp/launcherstation/mobile/Ps2Player;' in dex,'atividade de PS2 ausente')
            expect({'assets/GameConfig.xml','assets/licenses/Play.txt'}<=files,'recursos de PS2 ausentes')
            for abi in ('arm64-v8a','x86_64'):
                expect(pkg.read('lib/'+abi+'/libPlay.so')[:4]==b'\x7fELF','motor PS2 inválido')
            expect(not any(k.lower().endswith(('.iso','.elf','.pbp')) for k in files),'arquivo de jogo incorporado')
            print('Motor PS2 e recursos verificados.')
        if code>=20:
            expect({'assets/licenses/Archive.txt','assets/licenses/LGPL.txt','assets/licenses/JS-NOTICE.txt','assets/licenses/JS-Apache.txt'}<=files,'faltam licenças')
            for abi in ('arm64-v8a','x86_64'):
                for lib in ('libquickjs.so','lib7-Zip-JBinding.so'):
                    expect(pkg.read('lib/'+abi+'/'+lib)[:4]==bytes.fromhex('7f454c46'),'biblioteca inválida')
            expect(not any(k.lower().endswith('.rar') for k in files),'arquivo compactado incorporado')
            print('Recursos de execução e extração verificados.')
        for cls in ('PairPanel','PairRound','ArcadePanel','ArcadeRules'):
            expect(('Lapp/launcherstation/mobile/'+cls).encode() not in dex,'classe descontinuada '+cls)
        expect(not any(f.lower().endswith(('.cso','.gba','.rom','.iso','.chd','.nes','.bin.game')) for f in files),'jogo incorporado')
        for name in ['card8','wave','horizon','ambient','portraits','mouse','pad','keyboard']:
            key=asset_path('drawable',name)
            expect(pkg.read(key)[8:12]==b'WEBP','arte inválida')
        print('Assinatura, integridade, alinhamento, permissões,',len(effects),'efeitos, imagens e ausência dos minijogos verificados.')
        print('SHA-256',hashlib.sha256(args.apk.read_bytes()).hexdigest())

if __name__=='__main__': main()
