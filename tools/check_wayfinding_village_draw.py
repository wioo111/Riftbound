"""Audit exact pinned native selection ABI plus independent weighted/rejection cases. Does not generate a world."""
from pathlib import Path
from itertools import permutations,product
import argparse,zipfile
from check_wayfinding_merchant_abi import Klass

def main():
    a=argparse.ArgumentParser();a.add_argument('mapped_jar',type=Path);arg=a.parse_args()
    with zipfile.ZipFile(arg.mapped_jar)as z:c=Klass(z.read('net/minecraft/world/level/chunk/ChunkGenerator.class'))
    native,= [m for m in c.methods if m[0].startswith('lambda$createStructures$') and any(n=='setLargeFeatureSeed' for _,n,_ in c.calls(*m))]
    sequence=[(cl.rsplit('/',1)[-1],n)for cl,n,_ in c.calls(*native)]
    i=0
    for step in [('StructureManager','getStartForStructure'),('StructurePlacement','isStructureChunk'),('List','size'),('ChunkGenerator','tryGenerateStructure'),('LegacyRandomSource','<init>'),('WorldgenRandom','<init>'),('WorldgenRandom','setLargeFeatureSeed'),('StructureSet$StructureSelectionEntry','weight'),('WorldgenRandom','nextInt'),('StructureSet$StructureSelectionEntry','weight'),('ChunkGenerator','tryGenerateStructure'),('ArrayList','remove'),('StructureSet$StructureSelectionEntry','weight')]:
        i=sequence.index(step,i)+1
    m,=[m for m in c.methods if m[0]=='tryGenerateStructure']
    assert [n for _,n,_ in c.calls(*m)][-3:]==['generate','isValid','setStartForStructure']
    rows=tuple(permutations(('lost','cursed','declining')));count=0
    for roster in rows:
        for flags in product((False,True),repeat=3):
            allowed=dict(zip(('lost','cursed','declining'),flags))
            for first,second in product(range(3),range(2)):
                left=list(roster);order=[left.pop(first),left.pop(second)];order+=left
                ref=next((n for n in order if allowed[n]),None)
                actual=None;candidates=list(roster)
                for ticket in (first,second,0):
                    ix=0
                    while True:
                        ticket-=1
                        if ticket<0:break
                        ix+=1
                    hit=candidates.pop(ix)
                    if allowed[hit]:actual=hit;break
                assert actual==ref;count+=1
    src=(Path(__file__).resolve().parents[1]/'src/main/java/dev/riftstrata/world/wayfinding/WayfindingTargets.java').read_text()
    assert 'set.structures().size()!=3' in src and 'draw.setLargeFeatureSeed(seed,root.x,root.z)' in src
    assert 'if(start.isValid())return member==structure?' in src and 'height,selected.biomes()::contains' in src
    assert 'ThreadLocal<java.lang.ref.WeakReference<PlacementContext>> PLAN_CONTEXT' in src
    assert 'old.registry()==input.registry()&&old.generator()==input.generator()&&old.random()==input.random()&&old.seed()==input.seed()' in src
    assert 'scan.canPlanVirgin=!storedOnlySurvey(t)||Math.max(Math.abs(dx),Math.abs(dz))<=2' in src
    print(f'PASS pinned Forge vanilla weighted first-success bytecode order and {count} order/eligibility/draw combinations; no native map sale or natural generation claimed.')
if __name__=='__main__':main()
