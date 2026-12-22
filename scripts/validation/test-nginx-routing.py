#!/usr/bin/env python3
"""Test the actual Nginx routing configuration with a stub upstream and static fixture.
Does not run Angular, Java, MySQL, or a production container. Requires local nginx.
"""
import pathlib, tempfile, subprocess, socket, time, urllib.request, urllib.error, shutil
from http.server import ThreadingHTTPServer, BaseHTTPRequestHandler
from threading import Thread
ROOT=pathlib.Path(__file__).resolve().parents[2]
class Stub(BaseHTTPRequestHandler):
    def do_GET(self):
        self.send_response(200); self.end_headers(); self.wfile.write(b'stub upstream')
    def log_message(self,*args): pass

def main():
    nginx=shutil.which('nginx')
    if not nginx: raise SystemExit('nginx is required')
    upstream=ThreadingHTTPServer(('127.0.0.1',0),Stub)
    Thread(target=upstream.serve_forever,daemon=True).start()
    try:
        with tempfile.TemporaryDirectory(prefix='sf-nginx-') as d:
            p=pathlib.Path(d); (p/'html').mkdir(); (p/'html/index.html').write_text('<html>routing fixture</html>'); (p/'html/main-abcdef123.js').write_text('/* fixture */')
            with socket.socket() as s: s.bind(('127.0.0.1',0)); port=s.getsockname()[1]
            config=(ROOT/'frontend/nginx.conf').read_text().replace('listen 8080;',f'listen 127.0.0.1:{port};').replace('/usr/share/nginx/html',str(p/'html')).replace('/etc/nginx/snippets/security-headers.conf',str(ROOT/'frontend/security-headers.conf')).replace('http://backend:8080',f'http://127.0.0.1:{upstream.server_port}')
            (p/'nginx.conf').write_text(f'pid {p}/nginx.pid; error_log {p}/error.log; events {{ worker_connections 64; }} http {{ access_log off; client_body_temp_path {p}/body; proxy_temp_path {p}/proxy; fastcgi_temp_path {p}/fastcgi; uwsgi_temp_path {p}/uwsgi; scgi_temp_path {p}/scgi; {config} }}')
            p.chmod(0o755)
            cmd=[nginx,'-p',str(p),'-c',str(p/'nginx.conf')]
            subprocess.run(cmd+['-t'],check=True)
            proc=subprocess.Popen(cmd+['-g','daemon off;'])
            try:
                def get(path):
                    try:
                        with urllib.request.urlopen(f'http://127.0.0.1:{port}'+path,timeout=2) as r: return r.status,r.headers,r.read()
                    except urllib.error.HTTPError as e: return e.code,e.headers,e.read()
                for _ in range(30):
                    try: get('/healthz'); break
                    except OSError: time.sleep(.1)
                count=0
                for route in ['/student','/student/profile','/recruiter/offers','/admin','/settings','/login','/register','/check-email','/verify-email','/forgot-password','/reset-password','/invitations/test','/forbidden']:
                    status,headers,body=get(route)
                    assert status==200 and b'routing fixture' in body,route
                    assert 'noindex' in headers.get('X-Robots-Tag',''),f'{route}: noindex missing'
                    assert 'no-store' in headers.get('Cache-Control',''),f'{route}: cache policy missing'
                    assert headers.get('Content-Security-Policy'),f'{route}: CSP missing'
                    count+=1; print('PASS',route)
                for route in ['/','/internships/123','/companies']:
                    status,headers,body=get(route); assert status==200 and b'routing fixture' in body and headers.get('Content-Security-Policy') and 'no-cache' in headers.get('Cache-Control',''),route
                    count+=1; print('PASS',route)
                status,h,b=get('/api/v1/internships'); assert status==200 and b'stub upstream' in b and 'noindex' in h.get('X-Robots-Tag','') and 'no-store' in h.get('Cache-Control',''); count+=1
                status,h,b=get('/main-abcdef123.js'); assert status==200 and 'immutable' in h.get('Cache-Control',''); count+=1
                status,h,b=get('/missing.js'); assert status==404; count+=1
                print(f'{count} routing scenarios passed against Nginx (static fixture + stub API).')
            finally: proc.terminate(); proc.wait(timeout=5)
    finally: upstream.shutdown(); upstream.server_close()
if __name__=='__main__': main()
