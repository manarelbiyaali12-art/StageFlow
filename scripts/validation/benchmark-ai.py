"""Local HTTP batch timing; not a production load test or ML quality benchmark."""
import json, os, sys, threading, time, statistics, urllib.request, platform
from pathlib import Path
root=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(root/'ai-engine'))
from stageflow_nlp import server
server.TOKEN='local-benchmark-'+os.urandom(32).hex()
srv=server.BoundedServer(('127.0.0.1',0),server.Handler)
t=threading.Thread(target=srv.serve_forever,daemon=True);t.start()
try:
    timings={}
    for n in [1,50,300]:
        body=json.dumps({'profile':'Java Spring Boot Angular SQL. Docker et Git.','offers':[{'id':i+1,'text':('Java Spring Boot SQL. Develop REST API and automated software testing. ' if i%2 else 'Accounting Excel Budgeting. Financial reporting and project management. ')*4} for i in range(n)]}).encode()
        values=[]
        for _ in range(12):
            req=urllib.request.Request(f'http://127.0.0.1:{srv.server_port}/v1/match',body,{'Content-Type':'application/json','Authorization':'Bearer '+server.TOKEN})
            start=time.perf_counter()
            with urllib.request.urlopen(req,timeout=10) as res: result=json.load(res)
            values.append((time.perf_counter()-start)*1000)
            assert len(result['results'])==n
        timings[str(n)]={'requests':len(values),'median_ms':round(statistics.median(values),2),'max_ms':round(max(values),2)}
    print(json.dumps({'scope':'loopback Python HTTP, sequential, synthetic offers, no Spring/MySQL/production load','python':platform.python_version(),'platform':platform.machine(),'batch_sizes':timings},indent=2))
finally: srv.shutdown();srv.server_close();t.join()
