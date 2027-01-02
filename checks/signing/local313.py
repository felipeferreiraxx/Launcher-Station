"""Private input for an opt-in test in a fresh AVD. No file is placed in the worktree."""
from pathlib import Path
import os, re, concurrent.futures, hashlib, http.client, ssl, json, time, tempfile
from contextlib import closing

def provision(adb,sh,prepare,base):
    assert os.environ.get('GITHUB_ACTIONS')=='true' and os.environ.get('TEST_LOCAL_DISC')=='313'
    assert os.environ['ANDROID_SERIAL']=='emulator-5580' and sh('getprop','ro.kernel.qemu')=='1'
    assert sh('settings','get','global','airplane_mode_on')=='1'
    host='16.59.246.64'
    context=ssl.create_default_context()
    total=3020816384
    def conn():return http.client.HTTPSConnection(host,timeout=35,context=context)
    with closing(conn()) as c:
        c.request('GET','/api/catalog',headers={'Accept-Encoding':'identity'})
        reply=c.getresponse()
        assert reply.status==200
        matches=[m for m in json.loads(reply.read(2**20))['games'] if m.get('platform')=='PS2' and m.get('kind')=='iso' and m.get('bytes')==total and re.fullmatch('[0-9a-f]{32}',m.get('id','')) and re.fullmatch('[0-9a-f]{64}',m.get('digest',''))]
        assert len(matches)==1
        item=matches[0]
    with tempfile.TemporaryDirectory(dir=os.environ['RUNNER_TEMP']) as private:
        path=Path(private)/'input.iso'
        with path.open('wb') as f:f.truncate(total)
        def block(lo):
            hi=min(total,lo+8*1024*1024)-1
            for attempt in range(4):
                try:
                    with closing(conn()) as c:
                        c.request('GET','/download/'+item['id'],headers={'Accept-Encoding':'identity','Range':f'bytes={lo}-{hi}'})
                        r=c.getresponse()
                        if r.status in (429,502,503,504):raise OSError('temporarily unavailable')
                        assert r.status==206 and r.getheader('Content-Range')==f'bytes {lo}-{hi}/{total}'
                        assert int(r.getheader('Content-Length'))==hi-lo+1
                        buf=r.read(hi-lo+1)
                        if len(buf)!=hi-lo+1:raise OSError('short response')
                        with path.open('r+b') as f:
                            f.seek(lo);f.write(buf)
                        return
                except (OSError,http.client.HTTPException):
                    if attempt==3:raise
                    time.sleep(1+attempt*2)
        with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
            for index,_ in enumerate(pool.map(block,range(0,total,8*1024*1024))):
                if index%90==0:print('STATION_313_PRIVATE_INPUT',index,flush=True)
        sha=hashlib.sha256();edition=hashlib.sha1()
        with path.open('rb') as f:
            for b in iter(lambda:f.read(2**20),b''):sha.update(b);edition.update(b)
        assert path.stat().st_size==total and sha.hexdigest()==item['digest']
        assert edition.hexdigest()=='a1c4d21c154da8b1d4b15055907edb0abb055e63'
        name='31303130-0000-0000-0000-000000000003.ps2.iso'
        dest=base+'/no_backup/psp-0/'+name
        adb('push','-Z',path,dest)
        prepare(dest)
        assert int(sh('stat','-c','%s',dest))==total
        print('STATION_313_LOCAL_VERIFIED bytes=3020816384 catalog_hash=1 edition=USA network_on_device=0')
    return dest,name,sha.hexdigest(),'@file.ps2.iso.store.'+item['id']
