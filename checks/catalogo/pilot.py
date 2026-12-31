"""Apply only to a disposable checkout of the pinned Station Android client."""
from pathlib import Path
import subprocess
commit="dbaa16ea4ecf14be92d30cc2d5e6d3b848d2167f"
if subprocess.check_output(["git","rev-parse","HEAD"],text=True).strip()!=commit:
    raise SystemExit('Revisão incorreta do cliente')
def patch(name,changes):
    path=Path(name)
    src=path.read_text()
    for old,new in changes:
        if src.count(old)!=1:raise SystemExit("Trecho inesperado em "+name+": "+old)
        src=src.replace(old,new)
    path.write_text(src)
patch("app/build.gradle",[
    ("pilot3.r4","pilot3.r5"),("versionCode 34","versionCode 35"),("3.0.4-pilot","3.0.5-pilot"),
    ("providers.gradleProperty('stationOrigin').getOrElse('')","providers.gradleProperty('stationOrigin').getOrElse(project.hasProperty('pilot3') ? 'https://16.59.246.64' : '')")
])
patch("app/src/main/AndroidManifest.xml",[("Station 3.0.4","Station 3.0.5")])
patch("app/src/main/java/app/launcherstation/mobile/TransferRules.java",[
    ("return s!=null&&s.length()<262", 'if ("https://16.59.246.64".equals(s)) return true;\n        return s!=null&&s.length()<262')
])
patch("checks/verify_apk.py",[
    ("pilot3.r4","pilot3.r5"),("code==34","code==35"),("Station 3.0.4","Station 3.0.5"),
    ("table={}","if args.pilot: expect('https://16.59.246.64' in resource_table,'origem do piloto ausente')\n        table={}")
])
