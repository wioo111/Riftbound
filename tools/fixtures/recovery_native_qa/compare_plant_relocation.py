"""Compare same-root native receipts with four declared authored cells moved, never classify them as terrain repairs."""
import argparse,csv,hashlib,json
from collections import Counter
from pathlib import Path
from compare_badlands_regression import read
from cold_readback import read_chunk,palette,snapshot
from restore_toolchain import WORK,digest
GRID=('fcbfb8ed7e73de6d64ec36f89d047842a991f4d80c9773bb3fbfc2c233deb224','d828d501e22cb63326f5d6f092cca02a63b5ed45583bd59a1ffd24e4b3e06cd8')
PLANTS=(((74,46,58),(73,46,60)),((105,35,194),(105,35,193)))
def rows(p):
    a={}
    for line in p.open():
        if line.startswith('#')or not line.strip():continue
        name,x,y,z,kind,val=line.rstrip().split('\t');key=(int(x),int(y),int(z),kind,val)
        assert key not in a;a[key]=name
    return a
def state(world,q):
    x,y,z=q;c=read_chunk(world/'region',x//16,z//16);assert c['Status']=='minecraft:full'
    section=next(a for a in c['sections']if a['Y']==y//16)
    return palette(section['block_states'],(y%16)*256+(z%16)*16+x%16,4)['Name']
def main():
    p=argparse.ArgumentParser()
    for k in ('old','new','old-manifest','new-manifest','out'):p.add_argument('--'+k,required=True,type=Path)
    for k in ('old-sha','new-sha'):p.add_argument('--'+k,required=True)
    a=p.parse_args();dest=a.out.resolve();assert dest.is_relative_to(WORK.resolve())and not dest.exists()
    srcs=[];observations=[]
    for i, (q,h,f) in enumerate(((a.old,a.old_sha,a.old_manifest),(a.new,a.new_sha,a.new_manifest))):
        r,c,wrong,ch=read(q,h);j=json.loads(f.read_bytes());desc=j['descriptor'];w=q.parent/'RecoveryBadlandsSynthetic'
        assert f.resolve().is_relative_to(WORK.resolve())and j['gridSHA']==GRID[i]and j['tsvSHA']==r['witnessSHA']and desc['receiptSHA']==r['priorSHA']
        assert desc['root']==r['root']==[-558,436]and desc['origin']==[-9040,36,6864]and desc['rotation']=='NONE'
        assert r['bind']['seed']==7105814753089342048 and len(r['footprint'])==197 and r['pieceCount']==128
        raw=rows(q.parent/'witnesses.tsv');diff={}
        for (name,x,y,z,kind,v),s in wrong.items():
            k=x,y,z,kind,v;assert raw[k]==name;diff[k]=s
        actual=[]
        for pair in PLANTS:
            for role,pos in zip(('retired','new'),pair):
                world=tuple(v+d for v,d in zip(pos,desc['origin']));ground=(world[0],world[1]-1,world[2])
                actual.append(dict(role=role,design=pos,world=world,block=state(w,world),support=state(w,ground)))
        assert snapshot(w)==r['worldFiles']
        observations.append(dict(source=r['bind']['source'],nativeReceipt=h,independentColdSHA=ch,ownRows=c['checked'],ownMismatches=len(diff),plantAndSubstrate=actual))
        srcs.append((r,desc,raw,diff))
    (o,od,ow,oe),(n,nd,nw,ne)=srcs
    assert o['footprint']==n['footprint']and od['approachEnd']==nd['approachEnd']and od['approachMode']==nd['approachMode']
    approved={tuple(s+t for s,t in zip(q,od['origin'])) for pair in PLANTS for q in pair}
    def near(k):return any(sum(abs(a-b) for a,b in zip(k[:3],p))<=1 for p in approved)
    oldOnly=ow.keys()-nw.keys();newOnly=nw.keys()-ow.keys();assert oldOnly and newOnly
    assert all(near(k) for k in (oldOnly|newOnly)),'unapproved source oracle drift outside authored plant/boundary cells'
    shared=ow.keys()&nw.keys();counts=Counter()
    for k in (oe.keys()|ne.keys())&shared:counts['repaired' if k not in ne else 'new-regression'if k not in oe else 'same-mismatch' if oe[k]==ne[k]else 'changed-mismatch']+=1
    pairs=observations[1]['plantAndSubstrate'];legal=all(q['block']=='minecraft:dead_bush'and q['support']=='minecraft:red_sand' if q['role']=='new' else q['block']!='minecraft:dead_bush' for q in pairs)
    result=dict(old=observations[0],new=observations[1],sameRoot=o['root'],full=197,pieces=128,sharedSemanticRows=len(shared),unchangedOracleResults=counts,removedDesignRows=[[*k,ow[k]]for k in sorted(oldOnly)],addedDesignRows=[[*k,nw[k]]for k in sorted(newOnly)],sourceDesignMovedCountsAsTerrainRepair=False,actualSurvivingNewBushesAndOldPositionsClear=legal,scope='Exact original stopped Anvil reads; own complete native oracle per build; only common physical rows count towards terrain delta, plant/substrate read separately. No other seed/survival claim.')
    dest.write_text(json.dumps(result,indent=2)+'\n');print('PLANT_RELOCATION_AND_UNCHANGED_ORACLE',legal,dict(counts),len(oldOnly),len(newOnly),digest(dest))
if __name__=='__main__':main()
