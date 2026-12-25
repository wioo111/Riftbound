"""A production-only clean build must retain *all* compiled classes at all three package boundaries."""
from pathlib import Path
from zipfile import ZipFile
import argparse,hashlib,json
def check(classes,stages,output):
    assert classes.is_dir() and not output.exists()
    compiled={str(p.relative_to(classes)):hashlib.sha256(p.read_bytes()).hexdigest()for p in classes.rglob('*.class')};assert compiled
    stages_result={}
    for s,p in stages.items():
        with ZipFile(p)as z:
            entries={n for n in z.namelist() if n.endswith('.class')};assert len(entries)==sum(n.endswith('.class') for n in z.namelist())
            missing=sorted(compiled.keys()-entries);extras=sorted(entries-compiled.keys())
            changed_pre=[n for n in entries&compiled.keys()if hashlib.sha256(z.read(n)).hexdigest()!=compiled[n]]if s=='mapped' else []
            stages_result[s]=dict(entries=len(entries),missing=missing,extra=extras,changedBeforeReobf=sorted(changed_pre),sha256=hashlib.sha256(p.read_bytes()).hexdigest())
    passed=all(not x['missing'] and not x['extra'] and not x['changedBeforeReobf'] for x in stages_result.values())
    with output.open('x')as w:json.dump(dict(compiled=len(compiled),stages=stages_result,passed=passed,scope='Clean official ordinary build only. Dev probes must not be compiled into this source set; embedded dependency archives are excluded from top-level runtime class counts.'),w,indent=2)
    print('CLASS_PAYLOAD_GATE',passed,len(compiled),{s:(r['entries'],r['missing'][:5])for s,r in stages_result.items()},flush=True)
    return passed
if __name__=='__main__':
    from restore_toolchain import WORK,digest
    p=argparse.ArgumentParser();p.add_argument('--receipt',type=Path,required=True);p.add_argument('--receipt-sha',required=True);a=p.parse_args()
    f=a.receipt.resolve(strict=True);assert f.is_relative_to(WORK.resolve())and digest(f)==a.receipt_sha
    r=json.loads(f.read_bytes());src=WORK/('source-'+r['sourceCommit'][:12]);d=f.parent
    files={'mapped':d/'mapped.jar','reobf':src/'build/reobfJar/output.jar','complete':d/'private-complete.jar'}
    assert all(digest(files[k])==r[n]for k,n in (('mapped','mapped'),('reobf','rawReobf'),('complete','production')))
    raise SystemExit(0 if check(src/'build/classes/java/main',files,d/'class-payload.json')else 2)
