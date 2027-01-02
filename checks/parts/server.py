"""Isolated HTTPS server for the synthetic PS2 disc. Range requests only."""
from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer
import ssl,re,json,pathlib,os
from pathlib import Path

IMAGE=Path('lab312.iso')
size=3020816384
assert IMAGE.stat().st_size==size
game=dict(id='7'*32,title="Station Lab 312",kind="iso",platform="PS2",bytes=size,digest="e"*64)
tag='"lab-test-only-312"'
import hashlib
test_iso=Path("app/src/androidTest/assets/lab309.iso").read_bytes()
other=dict(id='6'*32,title='Jogo local 313',kind='iso',platform='PS2',bytes=len(test_iso),
           digest=hashlib.sha256(test_iso).hexdigest())
listing=json.dumps(dict(schema=1,games=[game,other])).encode()
class Server(BaseHTTPRequestHandler):
    protocol_version="HTTP/1.1"
    def log_message(self,*args):pass
    def do_HEAD(self):self.serve(False)
    def do_GET(self):self.serve(True)
    def serve(self,body):
        if self.path=="/api/catalog":
            self.send_response(200)
            self.send_header("Content-Length",str(len(listing)))
            self.send_header("Content-Type","application/json")
            self.end_headers()
            if body:self.wfile.write(listing)
            return
        if self.path=="/download/"+other["id"]:
            self.send_response(200)
            self.send_header("Content-Length",str(len(test_iso)))
            self.send_header("Content-Type","application/octet-stream")
            self.end_headers()
            if body:
                print("MEDIA_313",len(test_iso),flush=True)
                self.wfile.write(test_iso)
            return
        if self.path!="/download/"+game["id"]:
            self.send_error(404);return
        bounds=re.fullmatch(r"bytes=(\d+)-(\d+)",self.headers.get("Range",""))
        if not bounds:
            print('DENIED_FULL_REQUEST',flush=True);self.send_error(416);return
        lo,hi=map(int,bounds.groups());length=hi-lo+1
        if not 0<=lo<=hi<size or length>524288:
            self.send_error(416);return
        if self.headers.get('If-Range') not in (None,tag):
            self.send_error(412);return
        if body and self.headers.get("If-Range")==tag and Path('unavailable').is_file():
            print('SIMULATED_OUTAGE',lo,flush=True);self.send_error(503);return
        self.send_response(206)
        self.send_header("Content-Length",str(length))
        self.send_header("ETag",tag)
        self.send_header("Content-Type","application/octet-stream")
        self.send_header("Content-Range",f"bytes {lo}-{hi}/{size}")
        self.end_headers()
        if body:
            print('READ' if self.headers.get('If-Range') else 'PREVIEW',lo,length,flush=True)
            with IMAGE.open('rb') as f:
                f.seek(lo)
                self.wfile.write(f.read(length))
        else:print('PROBE',lo,flush=True)

service=ThreadingHTTPServer(('127.0.0.1',9831),Server)
ctx=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
ctx.load_cert_chain('app/src/debug/res/raw/lab312.crt',os.environ['RUNNER_TEMP']+'/lab312.key')
service.socket=ctx.wrap_socket(service.socket,server_side=True)
service.serve_forever()
