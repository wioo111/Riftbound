"""Compare original-server work, complete closure and authored-vs-common physical cells across art revisions."""
import argparse,collections,json,re
from pathlib import Path
from compare_badlands_regression import read
from compare_plant_relocation import rows
from restore_toolchain import WORK,digest
def bound(p,sha):
    assert p.resolve().is_relative_to(WORK.resolve())and digest(p)==sha
    r=json.loads(p.read_bytes());cfg=json.loads((p.parent/'input.json').read_bytes());raw=p.parent/'native.log'
    o=p.parents[1];official=json.loads((o/'official-receipt.json').read_bytes());assert not official['ship']and official['sourceCommit']==r['bind']['source']and official['production']==r['bind']['production']==digest(o/'private-complete.jar')
    assert r['bind']==cfg['bind']and cfg['mode']==r['mode']and digest(raw)==r['rawSHA']and r['clean']and r['javaExit']==0 and r['donorUnchanged']and not any(r['forces'].values())and r['eof']
    assert r['selection']['exact']and r['selection']['selected']==r['root']and cfg['closedSpawnPreparationReused']and not cfg['profiledSeparately']
    root=','.join(map(str,r['root']));pat=re.compile('RECOVERY_QA NATIVE_GENERATE_NS root='+re.escape(root)+r' nanos=(\d+)$');generation=[];startup=[]
    for l in raw.open():
        if 'RECOVERY_QA WITNESS 'in l:continue
        if m:=pat.search(l.rstrip()):generation.append(int(m[1]))
        if m:=re.search(r'Done \(([.0-9]+)s\)! For help',l):startup.append(float(m[1]))
    assert len(generation)==1 and len(startup)==1
    return r,cfg,dict(receipt=sha,raw=digest(raw),source=official['sourceCommit'],package=official['production'],bytes=official['size'],nativeRootNanos=generation[0],serverReadySeconds=startup[0],runSeconds=r['wallTimeSeconds'],observedHWMKiB=r['memory']['observedPeakHWMKiB'])
def main():
    parser=argparse.ArgumentParser()
    for k in ('old','new','out'):parser.add_argument('--'+k,type=Path,required=True)
    for k in ('old-sha','new-sha'):parser.add_argument('--'+k,required=True)
    a=parser.parse_args();assert a.out.resolve().is_relative_to(WORK.resolve())and not a.out.exists()
    arms=[bound(p,h)for p,h in ((a.old,a.old_sha),(a.new,a.new_sha))];(r0,c0,t0),(r1,c1,t1)=arms
    assert t0['source']!=t1['source']and r0['mode']==r1['mode']in('physical','detached')
    assert all(c0[k]==c1[k]for k in('javaSHA','forgeArgsSHA','heap','mode','profiledSeparately','crossVersionSpawnOnlyDonor','freshTargetSlotCount'))
    for k in ('root','pieceCount','footprint','forces','dimensions'):assert r0[k]==r1[k]
    assert all(r0['bind'][k]==r1['bind'][k]for k in ('index','seed'))
    assert r0['selection']['rows']==r1['selection']['rows'] and r0['selection']['examined']==r1['selection']['examined']
    result=dict(old=t0,new=t1,nativeRootSpeedRatio=t0['nativeRootNanos']/t1['nativeRootNanos'],root=r0['root'],seed=r0['bind']['seed'],pieces=r0['pieceCount'],chunks=len(r0['footprint']),exactCandidateRows=r0['selection']['rows'],mode=r0['mode'],heapMiB=c0['heap'],scope='One original independent unprofiled native run per frozen JAR under the same controls. Other integrated changes differ too; no isolated speed or RAM claim.')
    if r0['mode']=='detached':
        assert r0['virgin']==r1['virgin']==dict(checked=3*len(r0['footprint']),hits=[],allAbsent=True)and c0['crossVersionSpawnOnlyDonor']
        result['sameClosedSpawnReceipt']=c0['crossVersionSpawnOnlyDonor']
    else:
        ps=[a.old,a.new];parents=[];maps=[];errs=[];audits=[]
        for q,w,h in zip(ps,(r0,r1),(a.old_sha,a.new_sha)):
            dr=q.parent.parent/(q.parent.name.rsplit('-',1)[0]+'-detached')/'receipt.json';d,config,_=bound(dr,w['priorSHA'])
            assert d['virgin']==dict(checked=3*len(w['footprint']),hits=[],allAbsent=True)and d['root']==w['root']and d['bind']==w['bind']and d['footprint']==w['footprint']
            parents.append(config['crossVersionSpawnOnlyDonor']);old,c,bad,ch=read(q,h);assert old==w
            m=rows(q.parent/'witnesses.tsv');maps.append(m);errors={(x,y,z,kind,v):actual for (_,x,y,z,kind,v),actual in bad.items()};assert len(errors)==len(bad);errs.append(errors)
            audits.append(dict(authored=len(m),nativeMatched=w['witnessAudit']['matched'],closedChecked=c['checked'],closedProblems=len(bad),closedReadbackSHA=ch,witnessSHA=w['witnessSHA']))
        assert parents[0]==parents[1]and parents[0]
        common=maps[0].keys()&maps[1].keys();e0,e1=errs;co=collections.Counter()
        for k in (e0.keys()|e1.keys())&common:co['fixed'if k not in e1 else'new'if k not in e0 else'persisted']+=1
        result.update(sameClosedSpawnReceipt=parents[0],oldChecks=audits[0],newChecks=audits[1],commonAuthoredRows=len(common),commonRowsBothSatisfied=len(common)-sum(co.values()),commonMismatchCategories=dict(co),oldOnlyRows=len(maps[0])-len(common),newOnlyRows=len(maps[1])-len(common),oldOnlyMismatches=len(e0.keys()-common),newOnlyMismatches=len(e1.keys()-common))
    a.out.write_text(json.dumps(result,indent=2)+'\n');print('OBSERVED_COMPARISON',result['mode'],result['nativeRootSpeedRatio'],digest(a.out))
if __name__=='__main__':main()
