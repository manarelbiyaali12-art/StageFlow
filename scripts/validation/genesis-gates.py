#!/usr/bin/env python3
"""Fresh evidence only. Does not deploy or alter a database. No full release promotion."""
import argparse, datetime as dt, json, os, platform, shlex, shutil, subprocess, sys, time
from pathlib import Path
ROOT=Path(__file__).resolve().parents[2]
def now(): return dt.datetime.now(dt.timezone.utc).isoformat()
def main():
    p=argparse.ArgumentParser(); p.add_argument('--output',type=Path,required=True); p.add_argument('--online',action='store_true',help='Allow npm dependency downloads'); p.add_argument('--full',action='store_true',help='Run Maven and Angular when tools/dependencies exist'); a=p.parse_args()
    out=a.output.resolve(); out.mkdir(parents=True,exist_ok=False); results=[]
    env={**os.environ,'PYTHONDONTWRITEBYTECODE':'1','CI':'true','STAGEFLOW_TESSDATA':os.getenv('STAGEFLOW_TESSDATA','/usr/share/tesseract-ocr/5/tessdata')}
    def record(name,cmd=None,cwd=ROOT,requires=(),deps=(),reason=None,timeout=120):
        start=time.monotonic(); r={'id':name,'date_utc':now(),'command':shlex.join(cmd) if cmd else None,'cwd':str(cwd.relative_to(ROOT)),'exit_code':None,'log':None}
        missing=[x for x in requires if not shutil.which(x)]; unmet=[x for x in deps if not any(y['id']==x and y['status']=='PASS' for y in results)]
        if missing or unmet or reason:
            r.update(status='BLOCKED',reason=reason or f'Missing tools: {missing}; unmet gates: {unmet}')
        else:
            log=out/(name+'.log');r['log']=log.name
            with log.open('w',encoding='utf8') as f:
                try:
                    proc=subprocess.run(cmd,cwd=cwd,env=env,stdout=f,stderr=subprocess.STDOUT,timeout=timeout)
                    r.update(status='PASS' if proc.returncode==0 else 'FAIL',exit_code=proc.returncode)
                except subprocess.TimeoutExpired: r.update(status='FAIL',reason='Timed out')
                except OSError as e: r.update(status='BLOCKED',reason=str(e))
            if name=='angular_install' and r['status']=='FAIL' and 'ENOTCACHED' in log.read_text(errors='replace'): r.update(status='BLOCKED',reason='Dependency cache incomplete; online installation requires reachable registry and compatible Node')
            if name=='python_engine' and r['status']=='PASS' and 'skipped=' in log.read_text(errors='replace'): r.update(status='BLOCKED',reason='Tests skipped; inspect log')
        r['seconds']=round(time.monotonic()-start,3);results.append(r)
        # Atomic progress snapshot; never confuse a partial run with a completed run.
        partial=out/'gates.partial.json'; tmp=out/'gates.partial.tmp'
        tmp.write_text(json.dumps({'production':'NO_GO','complete':False,'gates':results},indent=2),encoding='utf8')
        tmp.replace(partial)
        print(name,r['status'],flush=True)
    py=sys.executable
    record('python_engine',[py,'-m','unittest','discover','-s','ai-engine/tests','-v'])
    record('python_research',[py,'-m','unittest','discover','-v'],ROOT/'ai-evaluation')
    record('operator_tools',[py,'-m','unittest','-v','test_mfa_recovery','test_surefire_audit','test_rotate_mfa'],ROOT/'scripts/validation')
    record('nginx_fixture',[py,'scripts/validation/test-nginx-routing.py'],requires=['nginx'])
    record('java_matcher',['bash','scripts/validation/run-offline-v3.sh'],requires=['java','javac','bash'])
    record('java_totp',['bash','scripts/validation/run-offline-totp.sh'],requires=['java','javac','bash'])
    record('java_transport',['bash','scripts/validation/run-unified-transport.sh'],requires=['java','javac','bash'])
    record('career_plan',['bash','scripts/validation/test-career-plan.sh'],requires=['tsc','node','bash'])
    record('career_scenario',['bash','scripts/validation/test-genesis-scenario.sh'],requires=['tsc','node','bash'])
    record('skill_universe',['bash','scripts/validation/test-skill-universe.sh'],requires=['tsc','node','bash'])
    record('near_duplicate_audit',[py,'ai-evaluation/near_duplicate_audit.py','--dataset','ai-evaluation/platinum_synthetic_corpus.csv','--output',str(out/'near-duplicates.json')])
    record('quarantined_synthetic_audit',[py,'ai-evaluation/near_duplicate_audit.py','--dataset','ai-evaluation/synthetic_quarantined.csv','--output',str(out/'quarantined-near-duplicates.json')])
    record('i18n_types',['tsc','--strict','--noEmit','--target','es2022',*[f'frontend/src/app/i18n/{l}.ts' for l in ('en','fr','ar','es-genesis.draft')]],requires=['tsc'])
    record('maven',['mvn','-B','clean','verify'],ROOT/'backend',requires=['mvn','java','docker'],reason=None if a.full else 'Run with --full',timeout=1800)
    record('maven_four_regressions',['mvn','-B','-Dtest=PrivacyLifecycleIntegrationTest,TeamIntegrationTest,EmailDispatcherTest','test'],ROOT/'backend',requires=['mvn','java','docker'],reason=None if a.full else 'Run with --full',timeout=1200)
    record('angular_install',['npm','ci']+([] if a.online else ['--offline']),ROOT/'frontend',requires=['npm'],reason=None if a.full else 'Run with --full',timeout=20 if not a.online else 1200)
    record('angular_build',['npm','run','build'],ROOT/'frontend',requires=['npm'],deps=['angular_install'],timeout=900)
    record('angular_tests',['npx','--no-install','ng','test','--watch=false','--coverage'],ROOT/'frontend',requires=['npx'],deps=['angular_install'],timeout=900)
    record('docker_config',['docker','compose','config','--quiet'],requires=['docker'],reason=None if (ROOT/'.env').is_file() else 'Requires local .env; do not ship credentials')
    for name,why in {'docker_runtime':'Requires authorized isolated Docker stack','mysql_flyway':'Requires real MySQL integration run','clamav':'Requires live scanner integration','playwright':'Requires validated isolated running stack and browser dependencies','mfa_passkeys':'Operator-assisted rotation tested on fixtures; Passkeys and self-service recovery not implemented/validated','security_audit':'Requires authorized live scan and dependency audit','neural_weights':'Requires approved local checkpoint and sentence-transformers','independent_corpus':'Requires licensed independently annotated dataset','lighthouse_load':'Requires running full stack','ssr_seo':'SSR not implemented/validated','backup_restore':'Requires isolated live database','report_slides_video':'R2 note and slides plus historical video; new full artifacts not validated','public_deployment':'Requires authorized infrastructure and domain'}.items(): record(name,reason=why)
    report={'environment':{'platform':platform.platform(),'python':sys.version,'java':shutil.which('java'),'node':shutil.which('node')},'scope':'isolated validation only; full production acceptance not established','production':'NO_GO','complete':True,'gates':results}
    (out/'gates.json').write_text(json.dumps(report,indent=2),encoding='utf8')
    return 0 if all(r['status']=='PASS' for r in results) else 1
if __name__=='__main__': sys.exit(main())
