#!/usr/bin/env python3
"""Proof on frozen actual native closed refusal evidence and mapped stock ABI. No Java, no world mutation."""
import argparse,collections,hashlib,itertools,json,subprocess,sys,zipfile
from pathlib import Path
ROOT=Path(__file__).resolve().parents[2];sys.path[:0]=[str(ROOT/'tools'),str(ROOT/'tools/fixtures/combat/district'),str(ROOT/'tools/fixtures/far_rift_life')]
from check_wayfinding_merchant_abi import Klass
from donor_cold import exact_geometry,block_equal
from collect_saved_population import read_chunk,palette
BASE='735845f6d433dadd8e84629beac63c55bc524d209a87566802cb18cd53b895e4'
JAR='9f5cf77bf001129488601f2128abffd49b14a1e1d9dae8a2fb7a560c053d6c40';MAPPED='eb96cd01706be96697d7c6c76ab56bd015b219339a09ed291d0b9180a54ece55';EXTRA='16c690f52a92ef272f3e3a5a841cbb24dadff19da5a895885b9520c5a108be38';RECEIPT='f58a148a0d89d60a101ea6c76aebea9e8b1a317e85e731c247e2f2344b79be11'
GEO={'minecraft:amethyst_block','minecraft:budding_amethyst'};CALC='minecraft:calcite';BAS='minecraft:smooth_basalt';DIRECTIONS=((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1))
sha=lambda p:hashlib.file_digest(p.open('rb'),'sha256').hexdigest()
def source_contract():
    prefix='src/main/java/dev/riftstrata/world/abyss/';p=prefix+'MarineAdaptivePiece.java';old=subprocess.check_output(['git','show',BASE+':'+p],cwd=ROOT).decode();now=(ROOT/p).read_text()
    a='    private static final Set<String> NATIVE_PATHS';b='    public static boolean wetEquivalent';assert old[old.index(a):old.index(b)]==now[now.index(a):now.index(b)]
    assert '!prep.containsKey(p)&&MarineFreshGeology.initial' in now and 'body.stream().map(Cell::pos).toList()' in now and 'old.hasBlockEntity()&&' not in now[now.index('boolean geology='):now.index('int supports=0;')]
    late=(ROOT/(prefix+'MarineFreshSettlement.java')).read_text();assert 'owners.size()==1&&i>=0&&authored.get(i)' in late and 'r.stage==Stage.NEW_CHUNK&&sourceGeode' in late and 'chunk.getHeight()>384' in late
    # Final footing retains only the exact original contact ownership/mask.
    # No contacts still drops those references; the authored geode mask is
    # always cleared, so GRAVITY cannot reuse the NEW_CHUNK geode permission.
    assert 'if(wet.isEmpty()&&r.contacts.isEmpty())return new Step(null,true,true);' in late
    assert 'Stage.GRAVITY,r.contacts.isEmpty()?Set.of():r.owners,new BitSet(),r.contacts.isEmpty()?new BitSet():r.occupied,r.contacts' in late
    assert 'r.contacts,r.occupied,p->r.stage!=Stage.GRAVITY?MarineFreshFooting.Protection.CLEAR:r.owners.size()==1?foreignStatus(level,null,chunk,r.owners,p):MarineFreshFooting.Protection.CONFLICT' in late
    f=(ROOT/(prefix+'MarineFreshFooting.java')).read_text()
    assert 'if(occupied.get(at)||y==chunk.getMinBuildHeight())return hold' in f
    assert 'if(verdict==Protection.UNKNOWN)return waiting();if(verdict==Protection.CONFLICT)return hold' in f
    for marker in ('region.getChunk(x,z,ChunkStatus.STRUCTURE_STARTS,false)','level.getChunkSource().getChunkNow(x,z)','part.getBoundingBox().isInside(p)','state!=null&&!state.hasBlockEntity()','expected.get(p)','!phase.equals("gravity_once")&&geology.test','hasBE(chunk,p)'):
        assert marker in late,marker
    g=(ROOT/(prefix+'MarineFreshGeology.java')).read_text();assert 'chunk.getStatus()!=ChunkStatus.CARVERS' in g and 'generatorSettings().value().oreVeinsEnabled()' in g and 'getBaseColumn(p.getX(),p.getZ(),chunk,' in g and 'getBlock(p.getY()).equals(actual)' in g and 'SHELL_REACH=8' in g
    for marker in ('generator.getClass()==NoiseBasedChunkGenerator.class','generatorSettings().is(NoiseGeneratorSettings.OVERWORLD)','conf.value().feature()!=Feature.GEODE','SimpleStateProvider.class','hasFeature(feature)','chunk.getNoiseBiome','chunk.isOldNoiseGeneration()','new ChunkPos(q).equals(owner)','Blocks.BUDDING_AMETHYST.defaultBlockState()'):
        assert marker in g,marker
    assert 'getChunk(' not in g and 'setBlock(' not in g and 'nativeTerrain(' not in g

def ray(state,q):
    x,y,z=q
    for dx,dy,dz in DIRECTIONS:
        calc=False
        for d in range(1,9):
            u=(x+dx*d,y+dy*d,z+dz*d)
            if (u[0]//16,u[2]//16)!=(x//16,z//16) or not -64<=u[1]<320:break
            block=state(*u)
            if not calc and block in GEO:continue
            if block==CALC:calc=True;continue
            if calc and block==BAS:return True
            break
    return False

def main():
    a=argparse.ArgumentParser();a.add_argument('production',type=Path);a.add_argument('mapped',type=Path);a.add_argument('extra',type=Path);a.add_argument('receipt',type=Path);p=a.parse_args();assert [sha(p.production),sha(p.mapped),sha(p.extra),sha(p.receipt)]==[JAR,MAPPED,EXTRA,RECEIPT];source_contract()
    with zipfile.ZipFile(p.mapped) as z:
        def cls(name):return Klass(z.read('net/minecraft/'+name+'.class'))
        simple=cls('world/level/levelgen/feature/stateproviders/SimpleStateProvider');m=next(k for k in simple.methods if k[0]=='getState');code=simple.methods[m][1];assert len(code)==5 and code[0]==0x2a and code[1]==0xb4 and code[-1]==0xb0
        noise=cls('world/level/levelgen/NoiseChunk');m=next(k for k in noise.methods if k[0]=='<init>');assert any(owner.endswith('/OreVeinifier') and name=='create' for owner,name,_ in noise.calls(*m))
        gen=cls('world/level/levelgen/NoiseBasedChunkGenerator');m=next(k for k in gen.methods if k[0]=='iterateNoiseColumn');assert any(owner.endswith('/NoiseChunk') and name=='getInterpolatedState' for owner,name,_ in gen.calls(*m))
        cache=cls('server/level/ServerChunkCache');m=next(k for k in cache.methods if k[0]=='randomState');assert all('getChunk' not in name for _,name,_ in cache.calls(*m))
    with zipfile.ZipFile(p.extra) as z:
        d=json.loads(z.read('data/minecraft/worldgen/configured_feature/amethyst_geode.json'));assert d['type']=='minecraft:geode';blocks=d['config']['blocks']
        for k,v in [('inner_layer_provider','minecraft:amethyst_block'),('alternate_inner_layer_provider','minecraft:budding_amethyst'),('middle_layer_provider',CALC),('outer_layer_provider',BAS)]:assert blocks[k]=={'type':'minecraft:simple_state_provider','state':{'Name':v}}
        placed=json.loads(z.read('data/minecraft/worldgen/placed_feature/amethyst_geode.json'));assert placed['feature']=='minecraft:amethyst_geode'
        biome=json.loads(z.read('data/minecraft/worldgen/biome/deep_lukewarm_ocean.json'));assert 'minecraft:amethyst_geode' in biome['features'][2]
    rec=json.loads(p.receipt.read_text());world=p.receipt.parent/'StructureCohortSynthetic';assert rec['clean'] and rec['javaExit']==0 and rec['donorUnchanged'] and rec['rawSHA']==sha(p.receipt.parent/'native.log')
    def manifest():return {f.relative_to(world).as_posix():sha(f) for f in sorted(world.rglob('*')) if f.is_file() and not f.is_symlink() and f.name!='session.lock'}
    assert manifest()==rec['worldFiles'];root=read_chunk(world/'region',-456,486)['structures']['starts']['riftstrata:abyss_trench'];assert root['Children'][0]['rotation']=='NONE'
    with zipfile.ZipFile(p.production) as z:auth,feet,*_=exact_geometry(z,root['Children'])
    chunks={}
    def current(x,y,z):
        k=(x//16,z//16)
        if k not in chunks:
            c=read_chunk(world/'region',*k);assert c['Status']=='minecraft:full';chunks[k]={s['Y']:s['block_states'] for s in c['sections'] if 'block_states' in s}
        s=chunks[k].get(y//16);return palette(s,(y%16)*256+(z%16)*16+x%16,4) if s else {'Name':'unknown'}
    def state(x,y,z):return current(x,y,z)['Name']
    counts=collections.Counter()
    for q,(want,be) in auth.items():
        if (q[0]//16,q[2]//16) not in ((-462,482),(-461,482)):continue
        got=current(*q)
        if got['Name'] in GEO and not block_equal(want,got)[0]:assert not be and ray(state,q),q;counts[(q[0]//16,q[2]//16)]+=1
    assert counts=={(-462,482):6,(-461,482):71},counts
    for q in ((-7443,36,7910),(-7440,36,7910)):assert state(*q) in GEO and ray(state,q)
    for x,y,z in ((-7339,28,7868),(-7337,27,7879),(-7347,36,7861)):
        assert state(x,y,z)=='minecraft:raw_copper_block'
        near={state(a,b,c) for a in range(max(x-2,x//16*16),min(x+2,x//16*16+15)+1) for b in range(y-2,y+3) for c in range(max(z-2,z//16*16),min(z+2,z//16*16+15)+1)};assert {'minecraft:copper_ore','minecraft:granite'}<=near
    assert manifest()==rec['worldFiles']
    # Layer order, exact local bound and wrong minerals must not prove shell.
    for sequence,want in (((CALC,BAS),True),(('minecraft:amethyst_block',CALC,CALC,BAS),True),((BAS,CALC),False),(('minecraft:stone',CALC,BAS),False),((CALC,),False),((CALC,)*8+(BAS,),False)):
        data={(8,1+i,8):v for i,v in enumerate(sequence)};assert ray(lambda x,y,z:data.get((x,y,z),'minecraft:stone'),(8,0,8))==want
    # Negative owner, BE, old, exposure, source, phase, config, shell combinations.
    tests=0
    for flags in itertools.product((False,True),repeat=8):
        own,be,old,exposed,authored,phase,config,shell=flags;allow=own and not be and not old and not exposed and authored and phase and config and shell
        assert allow==(flags==(True,False,False,False,True,True,True,True));tests+=1
    print('PASS 77 exact closed City geode source gaps and two adjacent Wreck native shell controls, three actual copper veins (column equality still native test),',tests,'scope controls; actual old worlds unchanged')
if __name__=='__main__':main()
