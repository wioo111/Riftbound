#!/usr/bin/env python3
"""Source-only bounded footing control model; actual closed 200 rows are
optional input, never reconstructed initial contacts or native write evidence."""
from pathlib import Path
import hashlib,json,itertools,collections,sys,zipfile,gzip
from check_abyss_rigid_coexistence import specs,transform,world,nbt_lite
ROOT=Path(__file__).resolve().parents[2]
JAVA=ROOT/'src/main/java/dev/riftstrata/world/abyss'
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def model(column,occupied=(),protected=(),be=(),geode=True,cap=64):
    """Model starts at hypothetical original-contact Y, not proof of actual original Y."""
    edits=[];gravel=False;amethyst=False
    for i,s in enumerate(column[:9]):
        if i in be or i in protected:return None
        if s=='bed':return (tuple(reversed(edits)),gravel,amethyst)
        if s in ('air','water'):
            if i in occupied or len(edits)>=cap:return None
            edits.append(i)
        elif s=='gravel':gravel=True
        elif s=='amethyst' and geode:amethyst=True
        elif s=='own':pass
        else:return None
    return None

def main():
    assert len(sys.argv)==3;jar,report=map(Path,sys.argv[1:]);assert sha(jar)=='f93ac762b0cc87660d0bc9d14afe6afe13edfc6752a00d8ca8e089fb05836332' and sha(report)=='d41d269678796ba9dcfa700cef722749b00679a55a69c967b4390d2c9c86c38c'
    piece=(JAVA/'MarineAdaptivePiece.java').read_text();s=(JAVA/'MarineFreshSettlement.java').read_text();f=(JAVA/'MarineFreshFooting.java').read_text()
    for token in ('if(nativeBed(old,p)){rooted=true;contact=y;','new MarineFreshFooting.Anchor(floor,contact,authoredFloor,originalBed,f.fill())','city,contacts))','role==Role.ROOT||role==Role.BODY||role==Role.GALLERY||role==Role.TURN||role==Role.MARKER||role==Role.SHAFT') :assert token in piece,token
    for token in ('MAX_CONTACTS_LOCAL=512','pending.contacts.size()+newContacts.size()>MAX_CONTACTS_LOCAL','pending.cells.size()+pending.contacts.size()+additions>MAX_LOCAL','fullRows()+additions>MAX_ROWS','wet.size()+r.contacts.size()>MAX_GRAVITY_LOCAL','rows+next.cells.size()+next.contacts.size()>131072','if(wet.isEmpty()&&r.contacts.isEmpty())','r.owners.size()==1?foreignStatus','r.section.get()==key(chunk)&&exact(r.identity,level,chunk)&&!playerNear','ownRepair,finalFooting?cap:MAX_GRAVITY_EDITS','if(finalFooting)','edits.addAll(0,support)','rollback(chunk,setter,edits,used)','readback==null||readback.defer()||finalFooting&&!readback.edits().isEmpty()','occupied.set(i)','a.floorState().equals(proto.getBlockState(a.floor()))','a.originalBed().equals(proto.getBlockState(bp))','if(footing!=null&&footing.defer())return Apply.DEFER_FOOTING','r.nextFootingAttempt=now+20','unknown?MarineFreshFooting.Protection.UNKNOWN' ) :assert token in s,token
    for token in ('REACH=8','Block.stateById((int)(v>>>32))','FallingBlock.isFree(state)','MarineFreshGeology.bearingGeode','occupied.get(at)','MarineFreshSettlement.hasBE','nativeBed(actual,p)','extensionSafe.apply(p)','if(y!=contact||!actual.equals(originalBed))','((int)v)>>>13','Protection.UNKNOWN)return waiting()','ownRepair.contains(p)&&actual.equals(fill)','actual.equals(Blocks.GRAVEL.defaultBlockState())','Comparator.comparingInt(e->e.pos().getY())') :assert token in f,token
    pts={(3,28,8),(3,28,20),(7,24,8),(7,24,20),(11,20,8),(11,20,20),(15,16,8),(15,16,20),(19,12,8),(19,12,20),(23,8,8),(23,8,20),(27,4,14),(14,15,21),(16,15,21)}
    layouts=[];stateKinds=collections.Counter()
    with zipfile.ZipFile(jar)as z:
        cache={}
        for sign,q,root in itertools.product((-1,1),range(4),('trench_living_route','trench_living_wreck_pocket_route','thermal_living_route')):
            byTile=collections.defaultdict(set)
            for raw in specs(sign,'abyss/'+root):
                p=transform(raw,q);role,asset=p[:2]
                if role=='SHAFT':continue
                if asset not in cache:cache[asset]=nbt_lite(gzip.decompress(z.read('data/riftstrata/structures/'+asset+'.nbt')))
                data=cache[asset]
                for row in data['blocks']:
                    local=tuple(row['pos']);st=data['palette'][row['state']];name=st['Name'];fluid=name in ('minecraft:water','minecraft:lava','minecraft:bubble_column','minecraft:seagrass','minecraft:tall_seagrass','minecraft:kelp','minecraft:kelp_plant')or st.get('Properties',{}).get('waterlogged')=='true'
                    if (local not in pts if role=='ROOT' else local[1]!=0 or name in ('minecraft:air','minecraft:cave_air','minecraft:void_air')or fluid):continue
                    assert not fluid and 'nbt' not in row,(p,local,st)
                    w=world(p,local);byTile[w[0]>>4,w[2]>>4].add(w);stateKinds[name]+=1
            assert sum(map(len,byTile.values()))==(6983 if sign<0 else 6899) and max(map(len,byTile.values()))<=256
            layouts.append((sign,q,root,len(byTile),max(map(len,byTile.values()))))
    src=json.loads(report.read_bytes());assert len(src['rows'])==200;counts=collections.Counter();maxgap=0;edits=0;perTile=collections.Counter()
    for row in src['rows']:
        column=[]
        for hi,lo,st,be in row['observedColumnRuns']:
            assert not be
            n=st['Name'].split(':')[1];v=n if n in ('air','water','gravel')else 'amethyst'if n in ('amethyst_block','budding_amethyst')else'bed'
            column.extend([v]*(hi-lo+1))
        r=model(column);assert r is not None,row
        positions,gravel,amethyst=r;counts['gap'if positions else'gravel'if gravel else'geode'if amethyst else'other']+=1;edits+=len(positions);perTile[row["x"]>>4,row["z"]>>4]+=len(positions);maxgap=max(maxgap,len(positions))
    assert counts=={'gravel':180,'gap':18,'geode':2} and max(perTile.values())<=64,counts
    trials=0
    for n in range(9):
        for prefix in itertools.product(('air','water','gravel','amethyst','foreign'),repeat=n):
            # Bounded exhaustive controls at initial lengths 0..5, sampled longer patterns below.
            if n>5:break
            column=prefix+('bed',);r=model(column)
            assert (r is not None)==('foreign' not in prefix)
            if r is not None:
                assert list(r[0])==sorted((i for i,v in enumerate(prefix)if v in ('air','water')),reverse=True)
                for i in range(n+1):assert model(column,protected={i})is None and model(column,be={i})is None
                for i,v in enumerate(prefix):
                    if v in ('air','water'):assert model(column,occupied={i})is None
                if 'amethyst'in prefix:assert model(column,geode=False)is None
            trials+=1
    assert model(('air',)*8+('bed',)) is not None and model(('air',)*9+('bed',))is None and model(('air','bed'),cap=0)is None
    assert model(('gravel','water','bed'))==((1,),True,False) and model(('amethyst','bed'),geode=False)is None
    # Source-derived primitive footprint upper bound, not JVM RSS: fastutil
    # 256 actual local contacts -> capacity512 + sentinel, 4-byte keys and
    # 8-byte values, 128 full +128 gravity entries. Occupancy 384*256 bits,
    # <2x BitSet growth per entry. Shared row caps are checked above.
    print('PASS',len(layouts),'exact package source layouts; maximum256 distinct feet/tile; 200 closed hypothetical-contact models',dict(counts),'candidate gap edits',edits,'max gap',maxgap,'max local gap edits',max(perTile.values()),'synthetic',trials,'no native repair claimed; initial contact Y unavailable in historic raw')
if __name__=='__main__':main()
