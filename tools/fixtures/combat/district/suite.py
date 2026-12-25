"""Run the isolated source → natural donor → two fresh controlled fights on one explicit cloud Java lease."""
from argparse import ArgumentParser
from pathlib import Path
import datetime,json,re,sys,subprocess
import cold

def main():
    p=ArgumentParser(description=__doc__)
    for key in ('workspace','official','java','forge','renamer','out'):p.add_argument('--'+key,type=Path,required=True)
    p.add_argument('--receipt-sha',required=True);p.add_argument('--layout',choices=('full','compact'),required=True);p.add_argument('--first-port',type=int,required=True)
    p.add_argument('--confirmed-sole-java-slot',action='store_true',required=True);a=p.parse_args();w=a.workspace.resolve(strict=True)
    if not sys.platform.startswith('linux') or not a.confirmed_sole_java_slot:raise ValueError('Linux cloud, granted single Java lease only')
    for n in ('official','java','forge','renamer'):
        f=getattr(a,n).resolve(strict=True);cold.need(f.is_relative_to(w),('outside workspace',n));setattr(a,n,f)
    o=a.out.resolve();cold.need(o.is_relative_to(w)and o!=w and not o.exists()and 1024<=a.first_port<=65533,'fresh private output and three permitted loopback ports required')
    off=a.official;receipt=off/'official-receipt.json';cold.need(cold.digest(receipt)==a.receipt_sha,'incorrect review pin');r=json.loads(receipt.read_text());prod=off/'private-complete.jar';m=off/'mapped.jar'
    cold.need(r['ship'] is False and cold.digest(m)==r['mapped'] and cold.digest(prod)==r['production'],'official binaries and receipt mismatch');o.mkdir()
    common=[sys.executable,'-B',str(Path(__file__).with_name('run_fixture.py')),'--confirmed-sole-java-slot','--workspace',w,'--java',a.java,'--official-receipt',receipt,'--mapped',m,'--receipt-sha',a.receipt_sha]
    b=o/'observer';donor=o/'donor';nr=donor/'marine-native.json';world=donor/'RiftSeaDonor';ready=False;rows=[]
    def step(name,folder,args,proof):
        now=lambda:datetime.datetime.now(datetime.timezone.utc).isoformat();start=now();path=o/(name+'-launcher.log');rc=None
        with path.open('x') as fp:rc=subprocess.run([str(x)for x in [*common,'--out',folder,*args]],stdout=fp,stderr=subprocess.STDOUT).returncode
        ok=rc==0 and proof.is_file();row=dict(phase=name,exitCode=rc,started=start,ended=now(),verified=ok,log=cold.digest(path),receipt=cold.digest(proof)if proof.is_file()else None)
        rows.append(row)
        with (o/'progress.jsonl').open('a') as f:f.write(json.dumps(row,sort_keys=True)+'\n')
        print(json.dumps(row),flush=True);return ok
    exe=['--production',prod,'--observer',b/'observer-srg.jar','--observer-manifest',b/'observer.json','--forge',a.forge]
    if step('compile',b,['build','--classpath',off/'compile-classpath.txt','--renamer',a.renamer],b/'observer.json'):
        ready=step('natural-donor',donor,['donor',*exe,'--port',a.first_port,'--layout',a.layout],nr)
    if ready:
        pinned=cold.digest(nr)
        for seq,case in enumerate(('hermit','stalker'),1):
            f=o/('controlled-'+case);step(case,f,['run',*exe,'--donor',world,'--native-receipt',nr,'--native-receipt-sha',pinned,'--seed',7105814753089342048,'--rx',-456,'--rz',486,'--case',case,'--port',a.first_port+seq],f/'accepted.json')
    ok=len(rows)==4 and all(row['verified'] for row in rows)
    with (o/'suite.json').open('x') as f:json.dump(dict(layout=a.layout,source=r['sourceCommit'],production=r['production'],receipt=a.receipt_sha,stages=rows,passed=ok,scope='Controlled fixed-root server/Anvil regressions, no client/survival-route certification'),f,indent=2)
    return 0 if ok else 2
if __name__=='__main__':raise SystemExit(main())
