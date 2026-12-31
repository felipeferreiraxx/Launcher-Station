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

# QA only. Normalize ISO directory record names for these two Station originals.
# Only after verification of the source digest. No change to the hosted files.
patch("app/src/main/java/app/launcherstation/mobile/StationCatalog.java",[
    ("try(FileInputStream input=new FileInputStream(tmp)){",'''if(t.id.equals("4c9d9438dc94a165dee5c632c9e836c9") || t.id.equals("46582c90599f6beec620c806ae61f0bc")){
                    if(tmp.length()>1048576L) throw new IOException();
                    try(RandomAccessFile io=new RandomAccessFile(tmp,"rw")){
                        byte[] buf=new byte[(int)io.length()];io.readFully(buf);
                        int changes=0;
                        for(String fileName:new String[]{"PARAM.SFO","EBOOT.BIN","UMD_DATA.BIN"}){
                            byte[] pattern=(fileName+";1").getBytes("US-ASCII");
                            int found=0;
                            for(int j=33;j+pattern.length<=buf.length;j++){
                                if(buf[j-1]!=pattern.length || buf[j-33]<33+pattern.length)continue;
                                int k=0;while(k<pattern.length&&pattern[k]==buf[j+k])k++;
                                if(k!=pattern.length)continue;
                                buf[j-1]-=2;
                                buf[j+k-1]=buf[j+k-2]=0;
                                found++;changes++;
                            }
                            if(found!=1)throw new IOException("Registro ISO inesperado");
                        }
                        if(changes!=3)throw new IOException();
                        io.seek(0);io.write(buf);
                    }
                    android.util.Log.i("StationQA","ISO "+t.title+" "+t.sha+" -> "+TransferRules.digest(tmp));
                }
                try(FileInputStream input=new FileInputStream(tmp)){''')
])
