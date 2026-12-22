#!/usr/bin/env python3
"""Local-only bounded stress test of the actual private HTTP service (no Spring/database)."""
import argparse
import concurrent.futures as cf
import json, os, platform, secrets, statistics, sys, threading, time, urllib.request, urllib.error
from collections import Counter
from pathlib import Path
root = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(root / 'ai-engine'))
from stageflow_nlp import server

def run(cold=False):
    server.TOKEN = secrets.token_urlsafe(48)
    srv = server.BoundedServer(('127.0.0.1', 0), server.Handler)
    thread = threading.Thread(target=srv.serve_forever, daemon=True); thread.start()
    data = json.dumps({'profile': 'Python Java Docker SQL Spring Boot Angular analyse de données', 'offers': [{'id': i+1, 'text': ['Java et Spring Boot, Docker et SQL','Python analyse de données et SQL','Angular Java Docker Git'][i%3]} for i in range(50)]}).encode()
    url = f'http://127.0.0.1:{srv.server_port}/v1/match'
    def request(index=None):
        body=data
        if cold:
            payload=json.loads(data)
            for offer in payload['offers']: offer['text'] += ' reference ' + secrets.token_hex(8)
            body=json.dumps(payload).encode()
        start=time.perf_counter(); code='transport_error'
        try:
            with urllib.request.urlopen(urllib.request.Request(url, body, {'Authorization': 'Bearer '+server.TOKEN, 'Content-Type':'application/json'}), timeout=10) as res:
                payload=json.load(res); code=str(res.status) if len(payload['results'])==50 else 'invalid_response'
        except urllib.error.HTTPError as ex: code=str(ex.code)
        except (OSError, ValueError, KeyError): pass
        return code,(time.perf_counter()-start)*1000
    def pct(values, p):
        return round(sorted(values)[max(0, __import__('math').ceil(p*len(values))-1)],2) if values else None
    try:
        scenarios=[]
        for clients in (1,2,4,8,16):
            for _ in range(3): request()
            start=time.perf_counter()
            with cf.ThreadPoolExecutor(max_workers=clients) as pool: rows=list(pool.map(request,range(80)))
            elapsed=time.perf_counter()-start
            ok=[ms for status,ms in rows if status=='200']; all_ms=[ms for _,ms in rows]
            scenarios.append({'clients':clients,'requests':len(rows),'offers_per_request':50,'status_counts':dict(Counter(s for s,_ in rows)), 'duration_s':round(elapsed,3),'successful_requests_per_s':round(len(ok)/elapsed,2),'p50_success_ms':pct(ok,.5),'p95_success_ms':pct(ok,.95),'p95_all_ms':pct(all_ms,.95)})
        print(json.dumps({'scope':'isolated loopback HTTP; synthetic texts; closed-loop clients; no production extrapolation','cache_scenario':'unique offer texts' if cold else 'repeated offer texts','python':platform.python_version(),'platform':platform.platform(),'logical_cpus':os.cpu_count(),'scenarios':scenarios},indent=2))
    finally: srv.shutdown();srv.server_close();thread.join()
if __name__=='__main__':
    parser=argparse.ArgumentParser(); parser.add_argument('--cold',action='store_true'); run(parser.parse_args().cold)
