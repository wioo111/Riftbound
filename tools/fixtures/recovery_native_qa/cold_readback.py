"""Independent Anvil readback; no live world access or mutation."""
import argparse,hashlib,json,sys
from pathlib import Path
from selection import sha
D=Path(__file__).resolve().parent
sys.path.insert(0,str(D.parent/'far_rift_life'))
from collect_saved_population import read_chunk,palette
def snapshot(root):return {p.relative_to(root).as_posix():sha(p)for p in sorted(root.rglob('*'))if p.is_file()and p.name!='session.lock'}
def main():
    p=argparse.ArgumentParser()
    for n in ('receipt','witnesses','out'):p.add_argument('--'+n,type=Path,required=True)
    p.add_argument('--diagnose-failed',action='store_true');p.add_argument('--receipt-sha',required=True);p.add_argument('--witness-sha',required=True)
    a=p.parse_args();assert sha(a.receipt)==a.receipt_sha and sha(a.witnesses)==a.witness_sha
    r=json.loads(a.receipt.read_text());assert r['clean']and (r['passed']or a.diagnose_failed)and r['mode']in ('physical','cold')and r['witnessSHA']==a.witness_sha
    world=a.receipt.parent/'RecoveryBadlandsSynthetic';assert not a.out.resolve().is_relative_to(world.resolve()) and not a.out.exists()
    before=snapshot(world);assert before==r['worldFiles'];root=tuple(r['root']);packed=(root[0]&0xffffffff)|((root[1]&0xffffffff)<<32)
    if packed>=1<<63:packed-=1<<64
    from collections import Counter
    chunks={};problems=[];categories=Counter();target='riftstrata:wild_badlands_settlement'
    for q in map(tuple,r['footprint']):
        f=world/'region'/f'r.{q[0]//32}.{q[1]//32}.mca';assert not f.is_symlink()
        c=read_chunk(world/'region',*q)
        if not c or c.get('Status')!='minecraft:full' or (c.get('xPos'),c.get('zPos'))!=q or c.get('DataVersion')!=3465:
            problems.append(['not exact current FULL',q]);continue
        chunks[q]=c
        if q!=root:
            refs=c.get('structures',{}).get('References',{}).get(target,[])
            if packed not in refs:problems.append(['missing actual native reference',q])
    start=chunks.get(root,{}).get('structures',{}).get('starts',{}).get(target)
    if not start or start.get('id')!=target or (start.get('ChunkX'),start.get('ChunkZ'))!=root or len(start.get('Children',[]))!=r['pieceCount']:problems.append(['actual native saved start mismatch',root])
    sections={q:{k['Y']:k for k in c.get('sections',[])}for q,c in chunks.items()}
    checked=0
    for line in a.witnesses.open():
        line=line.rstrip('\r\n')
        if not line or line.startswith('#'):continue
        i,x,y,z,k,v=line.split('\t');x,y,z=map(int,(x,y,z));c=chunks.get((x//16,z//16))
        if c is None:problems.append(['missing witness chunk',i]);continue
        section=sections[(x//16,z//16)].get(y//16)
        if section is None or 'block_states'not in section:problems.append(['missing actual witness section',i]);continue
        state=palette(section['block_states'],(y%16)*256+(z%16)*16+x%16,4);name=state['Name'];props=state.get('Properties',{})
        if k in ('block','support'):ok=name==v and (k!='support'or props.get('waterlogged')!='true')
        elif k=='air':ok=name in ('minecraft:air','minecraft:cave_air','minecraft:void_air')
        elif k=='loot':
            bes=[b for b in c.get('block_entities',[])if (b.get('x'),b.get('y'),b.get('z'))==(x,y,z)]
            ok=len(bes)==1 and bes[0].get('LootTable')==v
        else:ok=False
        checked+=1
        if not ok:problems.append(['actual saved witness mismatch',i,[x,y,z],name,k,v]);categories[(k,v,name)]+=1
    assert snapshot(world)==before,'read-only audit altered saved world'
    out=dict(nativeReceiptSHA=a.receipt_sha,witnessSHA=a.witness_sha,root=list(root),exactFull=len(chunks),expectedFootprint=len(r['footprint']),actualSavedPieces=len(start.get('Children',[]))if start else 0,checked=checked,priorNativePassed=bool(r['passed']),diagnosticOnly=bool(a.diagnose_failed),mismatchCounts=[{'kind':k,'expected':v,'observed':n,'count':c}for (k,v,n),c in categories.most_common()],problems=problems,passed=bool(r['passed'])and not problems and len(chunks)==len(r['footprint'])and checked>0,scope='Independent stopped Anvil registry/reference and explicit witness state readback. Native collision proof belongs to the prior actual headless receipt; no player movement or complete source equivalence claim.')
    a.out.write_text(json.dumps(out,indent=2)+'\n');print('COLD_ANVIL',out['passed'],sha(a.out));return 0 if out['passed']else 2
if __name__=='__main__':raise SystemExit(main())
