"""Compare two already-closed, independently pinned synthetic old/upgrade donors.
No world mutation; exact saved structure/block/BE identity only.
"""
import argparse,json,sys
from pathlib import Path
from selection import sha
D=Path(__file__).resolve().parent
sys.path.insert(0,str(D.parent/'far_rift_life'))
from collect_saved_population import read_chunk
def tree(root):return {p.relative_to(root).as_posix():sha(p)for p in sorted(root.rglob('*'))if p.is_file()and p.name!='session.lock'}
def main():
    p=argparse.ArgumentParser()
    for k in ('old-receipt','new-receipt','out'):p.add_argument('--'+k,type=Path,required=True)
    p.add_argument('--old-sha',required=True);p.add_argument('--new-sha',required=True);a=p.parse_args()
    refs=[a.old_receipt,a.new_receipt];assert [sha(f)for f in refs]==[a.old_sha,a.new_sha]
    old,new=[json.loads(f.read_text())for f in refs]
    assert old['clean']and new['clean']and old['passed'] and new['passed']
    assert old['bind']['production']!=new['bind']['production']and old['bind']['seed']==new['bind']['seed'] and old['root']==new['root']
    assert new.get('legacyDonorSHA')==a.old_sha, 'needs independently recorded actual old-to-new clone execution; same-root fresh worlds do not count'
    worlds=[(f.parent/'RecoveryBadlandsSynthetic').resolve(strict=True)for f in refs]
    assert worlds[0]!=worlds[1]and not any(a.out.resolve().is_relative_to(w)for w in worlds)and not a.out.exists()
    before=[tree(w)for w in worlds];assert before==[old['worldFiles'],new['worldFiles']]
    target='riftstrata:wild_badlands_settlement';problems=[];count=0;root=tuple(old['root'])
    for q in map(tuple,old['footprint']):
        d=[read_chunk(w/'region',*q)for w in worlds]
        if not all(c and c.get('Status')=='minecraft:full'for c in d):problems.append(['old FULL missing/current not FULL',q]);continue
        # Exact logical sections and block entities; palette ordering differences
        # are conservative HOLD, not inferred damage. No arbitrary normalizing.
        a0,b0=d
        if {s['Y']:s.get('block_states')for s in a0.get('sections',[])}!={s['Y']:s.get('block_states')for s in b0.get('sections',[])}:problems.append(['saved section blocks differ',q])
        if a0.get('block_entities')!=b0.get('block_entities'):problems.append(['saved block entities differ',q])
        if q==root:
            a1=a0.get('structures',{}).get('starts',{}).get(target);b1=b0.get('structures',{}).get('starts',{}).get(target)
            if not a1 or a1!=b1:problems.append(['old native root children/piece tags differ',q])
        count+=1
    assert [tree(w)for w in worlds]==before
    out=dict(oldReceiptSHA=a.old_sha,newReceiptSHA=a.new_sha,sourceDonorUnchanged=True,checkedOldFull=count,problems=problems,passed=count==len(old['footprint'])and not problems,scope='Read-only old→new synthetic native clone exact saved old FULL sections/block entities/root start. Fluid/decorator/palette changes require matched native old stock control; any difference remains HOLD. No world migration performed by this checker.')
    a.out.write_text(json.dumps(out,indent=2)+'\n');print('OLD_FULL_READBACK',out['passed'],sha(a.out));return 0 if out['passed'] else 2
if __name__=='__main__':raise SystemExit(main())
