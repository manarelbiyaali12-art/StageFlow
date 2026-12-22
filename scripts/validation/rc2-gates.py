#!/usr/bin/env python3
"""Collect fresh evidence, never treat missing tools or skipped commands as pass."""
import argparse,json,os,platform,shutil,subprocess,sys,time
from pathlib import Path
ROOT=Path(__file__).resolve().parents[2]
def run(out, full=False, offline=False):
    out.mkdir(parents=True,exist_ok=False); results=[]
    jobs=[('isolated',['bash','scripts/validation/verify-platinum-isolated.sh'],ROOT,['bash','java','javac','python','tsc'],240)]
    if full:
        jobs += [('maven',['mvn','-B','clean','verify'],ROOT/'backend',['mvn','docker','java'],1800),('angular_install',(['npm','ci','--offline'] if offline else ['npm','ci']),ROOT/'frontend',['npm'],1200),('angular_build',['npm','run','build'],ROOT/'frontend',['npm'],900),('angular_test',['npx','--no-install','ng','test','--watch=false','--coverage'],ROOT/'frontend',['npx'],900),('docker_config',['docker','compose','config','--quiet'],ROOT,['docker'],60)]
    else:
        results.append({'id':'full_stack','status':'NOT_RUN','reason':'Requires --full and authorized development environment'})
    for name,cmd,cwd,tools,timeout in jobs:
        missing=[x for x in tools if not shutil.which(x)]
        if missing: results.append({'id':name,'status':'BLOCKED','missing':missing});continue
        if name.startswith('angular_') and name!='angular_install' and not any(r['id']=='angular_install' and r['status']=='PASS' for r in results):
            results.append({'id':name,'status':'BLOCKED','reason':'npm ci did not pass'});continue
        start=time.monotonic()
        with (out/(name+'.log')).open('w') as f:
            try:
                p=subprocess.run(cmd,cwd=cwd,stdout=f,stderr=subprocess.STDOUT,timeout=timeout,env={**os.environ,'PYTHONDONTWRITEBYTECODE':'1','CI':'true'});status='PASS' if p.returncode==0 else 'FAIL';code=p.returncode
            except subprocess.TimeoutExpired: status='TIMEOUT';code=None
        results.append({'id':name,'status':status,'exit_code':code,'seconds':round(time.monotonic()-start,2)})
    report={'environment':platform.platform(),'python':sys.version,'gates':results,'production':'NO_GO','note':'Browser, independent corpus, real weights, audit, integration and deployment must be verified separately.'}
    (out/'gates.json').write_text(json.dumps(report,indent=2)); print(json.dumps(report,indent=2))
    return 0 if all(r['status']=='PASS' for r in results) else 1
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('--output',type=Path,required=True);p.add_argument('--full',action='store_true');p.add_argument('--offline',action='store_true');a=p.parse_args();sys.exit(run(a.output.resolve(),a.full,a.offline))
