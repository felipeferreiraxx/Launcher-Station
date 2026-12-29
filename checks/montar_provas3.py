"""Recheck and package only the synthetic evidence from the selected CI runs."""
from pathlib import Path
from hashlib import sha256
from shutil import copyfile
import re, subprocess, sys, zipfile
from tempfile import TemporaryDirectory

root=Path('evidencias')
raw=Path('rodadas')
apk=raw/'piloto'/'Station-3.0.1.apk'
digest='0e85e9fc839d2dcbf6d599c3e805d97458bbe0fc7b491d56872ba007549d189a'
assert sha256(apk.read_bytes()).hexdigest()==digest
root.mkdir(exist_ok=False)
def copy(src,dst):
    assert not src.is_symlink() and src.is_file()
    dest=root/dst
    dest.parent.mkdir(parents=True,exist_ok=True)
    assert not dest.exists()
    copyfile(src,dest)
def group(src,dst,allow):
    folder=raw/src/'emulator-5580'
    if not folder.is_dir() and src=='som/som-29':folder=raw/'som/emulator-5580'
    assert folder.is_dir(),src
    for f in sorted(folder.iterdir()):
        if re.fullmatch(allow,f.name):copy(f,dst+'/'+f.name)
for api in [29,30,31,33,34,35,36]:
    group(f'matriz/prova-{api}-suite',f'android/api-{api}',r'device\.txt|display\.txt|events\.log|graphics\.log|memory\.log|parallel[\w-]*\.(txt|png|log)|before-size\.txt|after-size\.txt|boot-events\.log|(settings|home|library)\.png')
group('matriz/prova-30-longrun','android/estabilidade',r'parallel[\w-]*\.(txt|log)|start\.txt|end\.txt|soak\.txt|display\.txt|events\.log|gfx\.txt|memory\.txt')
group('matriz/prova-29-tour','android/tour',r'parallel[\w-]*\.(txt|log)|tour\.txt|tour\.mp4|events\.log|display\.txt')
for api in [29,30,34]:
    group(f'entrada/piloto-{api}',f'entrada/api-{api}',r'binary\.txt|display\.txt|events\.log|network\.txt|touch\.log|[\w-]+\.xml|pre-[\w-]+\.log')
    group(f'matriz/prova-{api}-input',f'primeira-rodada/api-{api}',r'binary\.txt|display\.txt|events\.log|network\.txt|touch\.log|[\w-]+\.xml')
for api in [29,30]:
    group(f'fluidez/quadros-{api}',f'fluidez/api-{api}',r'(?!avd\.log)[\w-]+\.(log|txt|xml)')
for api in [29,34]:
    group(f'acessorios/dispositivos-{api}',f'acessorios/api-{api}',r'binary\.txt|display\.txt|events\.log|devices\.log|[\w-]+\.xml|extra\.txt|[\w-]+direction\.txt|(gamepad|keyboard|mouse|overlay|resumed)\.png')
group('som/som-29','som',r'binary\.txt|display\.txt|events\.log|playing\.txt|resumed\.txt|paused\.txt|qemu\.wav|audio\.log|sync\.txt|volume\.txt')
xml=list((raw/'jvm').rglob('TEST-*TouchRailTest.xml'))
assert len(xml)==1
copy(xml[0],'jvm/gestos.xml')
copy(Path('unit.log'),'local/unit.log')
(root/'local'/'SHA256SUMS').write_text(digest+'  Station-3.0.1.apk\n')
for name in ['evidence3.py','verify_sound3.py','provas3.py']:
    copy(Path('checks')/name,'checks/'+name)
copy(Path('VALIDACAO-3.md'),'VALIDACAO-3.md')
def verify(folder):
    run=subprocess.run([sys.executable,'-B',str(folder/'checks/provas3.py'),str(folder),str(apk),'--ci'],
                       stdout=subprocess.PIPE,text=True)
    print(run.stdout,flush=True)
    run.check_returncode()
    assert 'STATION_CI_BUNDLE_PASS' in run.stdout
    return run.stdout
(root/'conferencia.txt').write_text(verify(root))
files=sorted(p for p in root.rglob('*') if p.is_file())
lines=[]
for p in files:
    rel=p.relative_to(root).as_posix()
    assert p.suffix in ('.md','.xml','.txt','.log','.png','.mp4','.wav','.py') or p.name=='SHA256SUMS'
    data=p.read_bytes()
    if p.suffix in ('.md','.xml','.log','.txt'):
        assert not re.search(rb'PRIVATE KEY|gh[pso]_[a-zA-Z0-9]{20}|Bearer [a-zA-Z0-9_-]{20}|https://[^\s]+\?.*sig=',data),rel
    lines.append(sha256(data).hexdigest()+'  '+rel+'\n')
manifest=root/'SHA256SUMS.txt'
manifest.write_text(''.join(lines))
archive=Path('Station-3.0.1-Testes.zip')
with zipfile.ZipFile(archive,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=6) as z:
    for p in files+[manifest]:z.write(p,p.relative_to(root).as_posix())
with TemporaryDirectory() as tmp, zipfile.ZipFile(archive) as z:
    assert z.testzip() is None
    z.extractall(tmp)
    for line in lines:
        expected,name=line.strip().split('  ',1)
        assert sha256((Path(tmp)/name).read_bytes()).hexdigest()==expected
    verify(Path(tmp))
assert 0<archive.stat().st_size<95000000
print('STATION_PACKAGE_OK',sha256(archive.read_bytes()).hexdigest(),len(files)+1,archive.stat().st_size)
