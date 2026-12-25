"""Compare retained native placement errors against the *identical* oracle on the same root.

Reads bound closed receipts, never edits worlds. Fails closed on oracle/coverage drift.
"""
import argparse,csv,json,re
from collections import Counter
from pathlib import Path
from restore_toolchain import WORK,digest

def read(path,expected):
    p=path.resolve(strict=True);assert p.is_relative_to(WORK.resolve()) and digest(p)==expected
    r=json.loads(p.read_bytes());d=p.parent;assert r['mode']=='physical' and r['clean'] and r['javaExit']==0
    s=r['witnessAudit'];assert s['expected']==s['observed'] and not s['missing'] and s['expected']>0
    c=d/('closed-anvil-readback.json' if r['passed'] else 'failed-independent-cold-anvil.json')
    a=json.loads(c.read_bytes());assert a['nativeReceiptSHA']==expected and a['witnessSHA']==r['witnessSHA'] and a['checked']==s['observed'] and a['exactFull']==a['expectedFootprint']==len(r['footprint']) and a['actualSavedPieces']==r['pieceCount']
    wrong={}
    for err in a['problems']:
        assert len(err)==6 and err[0]=='actual saved witness mismatch'
        _,i,q,actual,kind,v=err;key=(i,*q,kind,v);assert key not in wrong;wrong[key]=actual
    assert len(wrong)==s['observed']-s['matched']==sum(s['faults'].values())
    assert a['passed']==r['passed'] and a['root']==r['root'] and digest(d/'witnesses.tsv')==a['witnessSHA']
    return r,a,wrong,digest(c)
def main():
    p=argparse.ArgumentParser()
    for k in ('old','new','out'):p.add_argument('--'+k,type=Path,required=True)
    for k in ('old-sha','new-sha'):p.add_argument('--'+k,required=True)
    x=p.parse_args();o=x.out.resolve();assert o.is_relative_to(WORK.resolve()) and not o.exists()
    a,ac,aw,ah=read(x.old,x.old_sha);b,bc,bw,bh=read(x.new,x.new_sha)
    assert a['bind']['source']!=b['bind']['source'] and a['bind']['seed']==b['bind']['seed'] and a['bind']['index']==b['bind']['index'] and a['root']==b['root'] and a['footprint']==b['footprint'] and a['witnessSHA']==b['witnessSHA'] and a['digest']==b['digest']
    o.mkdir();tab=o/'changes.tsv';tot=Counter()
    with tab.open('x')as f:
        w=csv.writer(f,delimiter='\t',lineterminator='\n');w.writerow(('status','id','x','y','z','kind','expected','old_observed','new_observed'))
        for k in sorted(aw.keys()|bw.keys()):
            k2='repaired'if k not in bw else 'new-regression'if k not in aw else 'same-mismatch'if aw[k]==bw[k]else 'changed-mismatch'
            tot[k2]+=1;w.writerow((k2,*k,aw.get(k,'(witness satisfied)'),bw.get(k,'(witness satisfied)')))
    data=dict(oldSource=a['bind']['source'],newSource=b['bind']['source'],oldReceipt=x.old_sha,newReceipt=x.new_sha,oldIndependentColdSHA=ah,newIndependentColdSHA=bh,root=a['root'],seed=a['bind']['seed'],exactUnchangedWitnessSHA=a['witnessSHA'],exactNativeRootDigest=a['digest'],fullChunks=bc['exactFull'],comparedRows=bc['checked'],olderErrors=len(aw),newerErrors=len(bw),counts=tot,changeTSVSHA=digest(tab),scope='Exact same pre-registered seed/target, complete closed native reads. A repaired row does not certify other seeds, gameplay, or the whole milestone.')
    def timing(receipt,r):
        v=json.loads((receipt.parent/'input.json').read_bytes())
        assert not v.get('profiledSeparately',False) and v['closedSpawnPreparationReused'] and digest(receipt.parent/'native.log')==r['rawSHA']
        nanos=[];ready=[];spawn=[]
        with (receipt.parent/'native.log').open()as raw:
            for row in raw:
                if 'RECOVERY_QA WITNESS 'in row:continue
                if m:=re.search(r'RECOVERY_QA NATIVE_GENERATE_NS root=-?\d+,-?\d+ nanos=(\d+)',row):nanos.append(int(m[1]))
                if m:=re.search(r'Done \(([.0-9]+)s\)! For help',row):ready.append(float(m[1]))
                if m:=re.search(r'Time elapsed: (\d+) ms',row):spawn.append(int(m[1]))
        assert len(nanos)==1 and len(ready)==1 and len(spawn)==1
        return dict(nativeRootGenerationSeconds=nanos[0]/1e9,serverReadySeconds=ready[0],spawnPreparationSeconds=spawn[0]/1e3,completeObservationWallSeconds=r['wallTimeSeconds'],observedPeakHWMKiB=r['memory']['observedPeakHWMKiB'],actualHeapMiB=v['heap'],closedPreparationReused=v['closedSpawnPreparationReused'])
    data['unprofiledSingleProcessComparison']={'old':timing(x.old,a),'new':timing(x.new,b),'limits':'One independent execution per build, identical seed/footprint/witness work. Both packages also include other changes; not a repeated or isolated optimization proof.'}
    (o/'comparison.json').write_text(json.dumps(data,indent=2)+'\n');print('REAL_FIXED_ROOT_DIFFERENCE',len(aw),len(bw),dict(tot))
if __name__=='__main__':main()
