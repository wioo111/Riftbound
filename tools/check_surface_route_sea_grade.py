"""Exact SurfaceRoute sea-level endpoint boundary model and optional read-only
historical saved natural corroboration. No native noise query or JVM.
"""
import argparse,collections,hashlib,itertools,json,sys
from pathlib import Path
R=Path(__file__).resolve().parents[1]
SOURCE=R/'src/main/java/dev/riftstrata/world/reshape/SurfaceRoute.java'
EXPECTED_COLD='1580f7148c41d9fe56a660949cd2a665677b8a15e7a4b521f290368fa1b5b57d'
def policies(grade,sea,min_y,max_y,safety,old):
    # Seven independent original native conditions: no BE, fluid empty,
    # not falling, full collision, feet AIR, head AIR, actual adjacent wet pair.
    dry=all(safety[:6]);wet=safety[6]
    if max(min_y,sea+int(old))<=grade<=max_y and dry:return 'DRY'
    if grade<sea and sea+1<=max_y and wet:return 'WET'
    return 'NO_HANDOFF'
def choose(g1,g2,sea,min_y,max_y,s1,s2,old):
    for length,g,s in((16,g1,s1),(24,g2,s2)):
        result=policies(g,sea,min_y,max_y,s,old)
        if result!='NO_HANDOFF':return result,length,g if result=='DRY'else sea+1
    return 'OWNED_LANDING',24,max(max(min_y,sea+1),min(max_y,g2))
def model():
    s=SOURCE.read_text()
    assert s.count('if(grade>=Math.max(min,sea)&&grade<=max){')==1
    assert 'if(grade>=Math.max(min,sea+1)&&grade<=max){'not in s
    # Keep the actual previous safety/external constraints, fallback and
    # floating minimum intact. This checker changes no physical route.
    for t in ('!floor.hasBlockEntity()','floor.getFluidState().isEmpty()','!(floor.getBlock() instanceof FallingBlock)',
              'floor.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,q.atY(grade))','col.getBlock(grade+1).isAir()&&col.getBlock(grade+2).isAir()',
              'if(grade<sea&&sea+1<=max)','col.getBlock(sea-1).is(Blocks.WATER)&&col.getBlock(sea-1).getFluidState().isSource()',
              'next.getBlock(sea-1).is(Blocks.WATER)&&next.getBlock(sea-1).getFluidState().isSource()',
              'Math.max(Math.max(min,sea+1),Math.min(max,grade)),24,sea,Mode.OWNED_LANDING',
              'plan.endGrade()>=c.heightAccessor().getMinBuildHeight()+6'):
        assert t in s,t
    n=change=0
    for sea,min_y,max_y in((63,-63,315),(0,1,123),(63,64,315),(63,-63,62),(63,-63,63),(-10,-63,30)):
      for grade in range(min(min_y,sea)-2,max(max_y,sea)+3):
       for bits in itertools.product((False,True),repeat=7):
        a=policies(grade,sea,min_y,max_y,bits,True);b=policies(grade,sea,min_y,max_y,bits,False);n+=1
        expected=grade==sea and min_y<=sea<=max_y and all(bits[:6])
        if expected:assert a=='NO_HANDOFF'and b=='DRY';change+=1
        else:assert a==b,(grade,sea,min_y,max_y,bits,a,b)
    good=(True,)*7
    assert choose(63,63,63,-63,315,good,good,True)==('OWNED_LANDING',24,64)
    assert choose(63,63,63,-63,315,good,good,False)==('DRY',16,63)
    assert choose(63,70,63,-63,315,good,good,False)==('DRY',16,63)
    for i in range(6):
        bad=list(good);bad[i]=False
        assert choose(63,63,63,-63,315,bad,bad,False)==('OWNED_LANDING',24,64)
        assert choose(63,70,63,-63,315,bad,good,False)==('DRY',24,70)
    assert policies(62,63,-63,315,good,False)=='WET'
    assert policies(63,63,64,315,good,False)=='NO_HANDOFF'
    print('SURFACE_ROUTE_SEA_GRADE_SOURCE_MODEL',n,change,'only newly valid exact sea-level dry endpoint cases; no native runtime')
    return dict(modelCases=n,newDryBoundaryCases=change)
def sha(p):
    with p.open('rb')as f:return hashlib.file_digest(f,'sha256').hexdigest()
def historical(receipt):
    # This is a saved FULL floor/head sample only; never a claim that
    # getBaseColumn at this coordinate was observed before generation.
    sys.path.insert(0,str(R/'tools/fixtures/far_rift_life'))
    from collect_saved_population import read_chunk,palette
    assert sha(receipt)==EXPECTED_COLD
    r=json.loads(receipt.read_text());w=receipt.parent/'StructureCohortSynthetic'
    assert r['mode']=='cold'and r['clean']and r['targetPassed']and r['javaExit']==0 and r['eof']
    assert r['bind']['seed']==7105814753089342048 and r['selection']['root']==[-456,486]
    def snapshot():
        return {p.relative_to(w).as_posix():sha(p)for p in sorted(w.rglob('*'))if p.is_file()and p.name!='session.lock' and not p.is_symlink()}
    assert snapshot()==r['worldFiles'] and sha(receipt.parent/'native.log')==r['rawSHA']
    full={'grass_block','dirt','stone','sandstone','red_sandstone','granite','diorite','andesite','coarse_dirt','clay','mud','tuff','calcite','deepslate','moss_block','podzol','mycelium'}
    matches=[];n=0
    def cell(c,x,y,z):
        s=next((s for s in c.get('sections',[])if s['Y']==y//16),None)
        if not s or 'block_states'not in s:return dict(Name='minecraft:air')
        return palette(s['block_states'],(y%16)*256+(z%16)*16+x%16,4)
    for cx in range(-8,9):
      for cz in range(-8,9):
        c=read_chunk(w/'region',cx,cz)
        if not c or c.get('Status')!='minecraft:full':continue
        st=c.get('structures',{})
        if st.get('References')or any(v.get('id')!='INVALID'for v in st.get('starts',{}).values()):continue
        n+=1
        for z in range(16):
          for x in range(16):
            i=z*16+x;h=c['Heightmaps']['WORLD_SURFACE'];grade=((h[i//7]>>(9*(i%7)))&511)-64-1
            if grade!=63:continue
            a,b,d=[cell(c,x,y,z)for y in(63,64,65)]
            worldx,worldz=cx*16+x,cz*16+z
            if a['Name'][10:]in full and b['Name']==d['Name']=='minecraft:air' and a.get('Properties',{}).get('waterlogged')!='true' and not any((e['x'],e['y'],e['z'])==(worldx,63,worldz)for e in c.get('block_entities',[])):
                matches.append(dict(x=worldx,z=worldz,grade=grade,floor=a,feet=b,head=d,blockEntity=False))
    S={(m['x'],m['z'])for m in matches};pairs=[]
    for m in matches:
        x,z=m['x'],m['z']
        for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
            if(x+dx*8,z+dz*8)in S:pairs.append(dict(diagnosticStart=[x-16*dx,z-16*dz],direction=[dx,dz],endpoint16=[x,z],endpoint24=[x+8*dx,z+8*dz]))
    assert n==217 and len(matches)==1063 and len(pairs)==656
    assert snapshot()==r['worldFiles']
    print('ACTUAL_SAVED_FULL_NATURAL_CORROBORATION',n,len(matches),len(pairs),'immutable donor; not base-column/native selector evidence')
    return dict(receipt=EXPECTED_COLD,seed=r['bind']['seed'],scope='Fixed 17x17 stored FULL natural spawn chunks, no refs or valid native starts; post-feature saved heightmap/floor/head evidence, not getBaseColumn',fullChunks=n,qualifyingColumns=matches,pairedEndpoints=pairs,worldUnchanged=True)
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('--actual-cold',type=Path);p.add_argument('--out',type=Path);a=p.parse_args()
    result=model()
    if a.actual_cold:result['historical']=historical(a.actual_cold)
    if a.out:
        assert not a.out.exists() and(not a.actual_cold or not a.out.resolve().is_relative_to(a.actual_cold.parent.resolve()/'StructureCohortSynthetic'))
        a.out.write_text(json.dumps(result,indent=2)+'\n');print('SOURCE_EVIDENCE',sha(a.out))
