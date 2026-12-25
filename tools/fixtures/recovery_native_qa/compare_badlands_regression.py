"""Compare retained native placement errors against the *identical* oracle on the same root.

Reads bound closed receipts, never edits worlds. Fails closed on oracle/coverage drift.
"""
import argparse,csv,json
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
    (o/'comparison.json').write_text(json.dumps(data,indent=2)+'\n');print('REAL_FIXED_ROOT_DIFFERENCE',len(aw),len(bw),dict(tot))
if __name__=='__main__':main()
