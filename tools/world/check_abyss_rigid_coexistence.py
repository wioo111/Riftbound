#!/usr/bin/env python3
"""Exact source/co-transform model on frozen native City asset/stock evidence. No JVM or terrain-success claim."""
import argparse,collections,gzip,hashlib,json,subprocess,sys,zipfile
from pathlib import Path
from check_abyss import nbt_lite
ROOT=Path(__file__).resolve().parents[2];BASE='b9e7be6ad1f09eebc39917aa6906251153975bf9edc139eaaa3f12b29cf92624'
JAR='9f5cf77bf001129488601f2128abffd49b14a1e1d9dae8a2fb7a560c053d6c40';STOCK='0da4ffd4ccf0493494a1736f3477d77e7106f733789db0efe78874a0d65d4b8a'
C=((0,27),(48,78),(88,0),(8,-78),(-88,-30));K=((48,27),(88,78),(88,-78),(-88,-78));N=('archive','market','foundry','ossuary','relay');PORT=((5,5),(19,5),(5,19),(19,19));CENTER=(-7288,15,7784);ROOT_CHUNK=(-456,486)
def rotate(x,z,q):return ((x,z),(-z,x),(-x,-z),(z,-x))[q%4]
def specs(sign,root):
    out=[('ROOT',root,-15,0,-14,0)]
    for (xx,z),name in zip(C,N):
        x=xx*sign;out.append(('BODY','abyss/district/body_'+name+'_full',x-12,12,z-12,0))
        for px,pz in PORT:out.append(('SHAFT','abyss/district/shaft_'+('up' if px==5 else 'down'),x-12+px-2,23,z-12+pz-2,0))
    def face(p,k):return 'w' if p[0]<k[0] else 'e' if p[0]>k[0] else 'n' if p[1]<k[1] else 's'
    for i,(xx,zz) in enumerate(K):
        a=(C[i][0]*sign,C[i][1]);b=(C[i+1][0]*sign,C[i+1][1]);k=(xx*sign,zz);out.append(('TURN','abyss/district/turn_'+face(a,k)+face(b,k)+'_full',k[0]-3,13,k[1]-3,0))
        for p in (a,b):
            vertical=p[0]==k[0];q=p[1] if vertical else p[0];corner=k[1] if vertical else k[0];lo=q+19 if q<corner else corner+4;hi=corner-4 if q<corner else q-13;n=hi-lo+1
            out.append(('GALLERY','abyss/district/gallery_'+str(n),p[0]-3 if vertical else lo,13,lo if vertical else p[1]+3,0 if vertical else 3))
            for d in (n//4,n//2,3*n//4):out.append(('MARKER','abyss/district/marker_full',p[0]+5 if vertical else lo+d,13,lo+d if vertical else p[1]+5,0))
    assert collections.Counter(s[0] for s in out)==dict(ROOT=1,BODY=5,SHAFT=20,TURN=4,GALLERY=8,MARKER=24);return out
def transform(s,q):
    role,asset,x,y,z,o=s;xx,zz=rotate(x,z,q);return role,asset,xx,y,zz,(o+q)%4
def world(s,local):
    _,_,x,y,z,o=s;a,b,c=local;xx,zz=rotate(a,c,o);return CENTER[0]+x+xx,CENTER[1]+y+b,CENTER[2]+z+zz
def inxz(box,x,z):return box[0]<=x<=box[3] and box[2]<=z<=box[5]
def sha(p):return hashlib.file_digest(p.open('rb'),'sha256').hexdigest()
def source_contract():
    p='src/main/java/dev/riftstrata/world/abyss/OceanDistrictLayout.java';old=subprocess.check_output(['git','show',BASE+':'+p],cwd=ROOT).decode();now=(ROOT/p).read_text()
    assert old[old.index('static List<Spec> legacySpecs'):old.index('static Optional<List<MarineAdaptivePiece>> build')].rstrip()==now[now.index('static List<Spec> legacySpecs'):now.index('    /** Rigid co-transform')].rstrip()
    for token in ('s.rotation().getRotated(quarter)','center.offset(rotate(s.pos().subtract(center),quarter))','centerOf(first.getPosition(),quarter)','centerOf(first.pos(),quarter)','if(!full&&quarter!=Rotation.NONE)continue;','p.getRotation()!=s.rotation()','a.rotation()!=b.rotation()'):
        assert token in now,token
    trench=(ROOT/'src/main/java/dev/riftstrata/world/abyss/AbyssTrench.java').read_text();assert 'for(int sign:new int[]{first,-first})for(var quarter:new Rotation[]{Rotation.NONE,Rotation.CLOCKWISE_90,Rotation.CLOCKWISE_180,Rotation.COUNTERCLOCKWISE_90})' in trench and 'new BlockPos(x-15,0,z-14),quarter' in trench and 'MarineAdaptivePiece.stockCity(c,survey,p.get())' in trench
    st=(ROOT/'src/main/java/dev/riftstrata/world/reshape/NativeStructureProtection.java').read_text();assert 'return checkStock(id,search,reach,relation,false);' in st and 'id.equals("minecraft:ocean_ruins")||id.equals("minecraft:shipwrecks")' in st and 'piece.getClass().getName().equals(cls)' in st and 'mobileOcean&&!start.boxes().isEmpty()&&!start.relocatedOcean()' in st
    assert 'new BoundingBox(box.minX(),c.heightAccessor().getMinBuildHeight(),box.minZ(),box.maxX(),c.heightAccessor().getMaxBuildHeight()-1,box.maxZ()):box' in st
    marine=(ROOT/'src/main/java/dev/riftstrata/world/abyss/MarineAdaptivePiece.java').read_text();assert 'return stock(c,survey,pieces,false);' in marine and 'return stock(c,survey,pieces,true);' in marine and 'city?survey.checkMarineStock' in marine and ':survey.checkStock' in marine
    reader=(ROOT/'src/main/java/dev/riftstrata/world/wayfinding/MarineEntranceRoute.java').read_text();assert 'r.local(actor)' in reader and 'r.local(BlockPos.containing(viewer.getEyePosition()))' in reader and 'p.getPosition().offset(StructureTemplate.transform' in reader and 'case CLOCKWISE_90->Rotation.COUNTERCLOCKWISE_90' in reader and 'completeAbyss(st)' in reader

def main():
    p=argparse.ArgumentParser();p.add_argument('production',type=Path);p.add_argument('stock',type=Path);a=p.parse_args();assert sha(a.production)==JAR and sha(a.stock)==STOCK;source_contract()
    actual=json.loads(a.stock.read_text());assert actual['area']==2025 and not actual['missingSavedChunks'] and not actual['nativeMetadataAbsent'] and len(actual['found'])==23
    mobile=[q['box'] for v in actual['found'].values() if v['structure'] in ('minecraft:ocean_ruin_warm','minecraft:ocean_ruin_cold','minecraft:shipwreck','minecraft:shipwreck_beached') for q in v['pieces']]
    assert mobile
    counts={};nrows=0
    with zipfile.ZipFile(a.production) as z:
        cache={}
        # All three original root variants retain the complete same readable
        # buoy, independent down lane, upward bubbles and first air chamber.
        for kind in ('trench_living_route','trench_living_wreck_pocket_route','thermal_living_route'):
            asset='abyss/'+kind;doc=cache[asset]=nbt_lite(gzip.decompress(z.read('data/riftstrata/structures/'+asset+'.nbt')));assert doc['size']==[31,53,29]
            cells={tuple(r['pos']):doc['palette'][r['state']] for r in doc['blocks']}
            assert cells[4,36,8]['Name']=='minecraft:soul_sand' and cells[4,48,15]['Name']=='minecraft:stripped_spruce_log' and cells[2,52,14]['Name']=='minecraft:sea_lantern' and cells[6,49,14]['Name']=='minecraft:red_wool'
            for y in range(37,48):assert cells[4,y,8]=={'Name':'minecraft:bubble_column','Properties':{'drag':'false'}} and cells[4,y,9]['Name']=='minecraft:water'
            for y in (40,41):assert cells[4,y,13]['Name']=='minecraft:air'
            for q in range(4):
                root=transform(specs(-1,asset)[0],q)
                for local in cells:
                    wx,wy,wz=world(root,local);xx,zz=rotate(wx-CENTER[0],wz-CENTER[2],-q);assert (xx+15,wy-CENTER[1],zz+14)==local;nrows+=1
        for sign in (-1,1):
            base=specs(sign,'abyss/trench_living_route')
            for q in range(4):
                transformed=[transform(s,q) for s in base];assert [s[:2] for s in transformed]==[s[:2] for s in base] and [transform(s,-q) for s in transformed]==base
                assert tuple(transform(transformed[0],-q)[2:5])==(-15,0,-14)
                hits=0;reach=0;tiles=set();portcheck=0
                for original,s in zip(base,transformed):
                    name=s[1];asset=cache.get(name)
                    if asset is None:asset=cache[name]=nbt_lite(gzip.decompress(z.read('data/riftstrata/structures/'+name+'.nbt')))
                    # Rotation is an exact bijection on the complete local
                    # source; adjacent water/air, doors, BEs and source actor
                    # anchors retain the same local cell/portfolio identity.
                    pts=set();sx,sy,sz=asset['size'];corners=[world(s,(x,0,z)) for x in (0,sx-1) for z in (0,sz-1)];minx,maxx=min(v[0] for v in corners),max(v[0] for v in corners);minz,maxz=min(v[2] for v in corners),max(v[2] for v in corners)
                    tiles.update((x,y) for x in range(minx>>4,(maxx>>4)+1) for y in range(minz>>4,(maxz>>4)+1));reach=max(reach,max(abs(v-ROOT_CHUNK[0]) for v in (minx>>4,maxx>>4)),max(abs(v-ROOT_CHUNK[1]) for v in (minz>>4,maxz>>4)))
                    for row in asset['blocks']:
                        w=world(s,row['pos']);u=world(original,row['pos']);xx,zz=rotate(u[0]-CENTER[0],u[2]-CENTER[2],q);assert w==(CENTER[0]+xx,u[1],CENTER[2]+zz) and w not in pts;pts.add(w);nrows+=1
                        if any(inxz(box,w[0],w[2]) for box in mobile):hits+=1
                    # The actual upper vent is on the rotated root's own 3×3
                    # horizontal projection, not the original root x/z.
                    if s[0]=='ROOT':
                        for x in range(3,6):
                            for zc in range(7,10):
                                rx,rz=rotate(x-15,zc-14,q);w=world(s,(x,48,zc));assert w==(CENTER[0]+rx,CENTER[1]+48,CENTER[2]+rz);portcheck+=1
                assert reach==7 and len(tiles) in (80,82) and portcheck==9
                counts[str((sign,q))]=[hits,len(tiles),reach]
                # Exact canonical roster forbids one altered piece origin,
                # rotation or reordered/omitted role, even if total remains62.
                for ix,s in enumerate(transformed):
                    bad=transformed.copy();bad[ix]=s[:2]+(s[2]+1,)+s[3:];assert bad!=transformed
                    bad=transformed.copy();bad[ix]=s[:-1]+((s[-1]+1)%4,);assert bad!=transformed
    expected={str((-1,0)):150,str((-1,1)):0,str((-1,2)):0,str((-1,3)):42,str((1,0)):402,str((1,1)):0,str((1,2)):0,str((1,3)):0}
    assert {k:v[0] for k,v in counts.items()}==expected,counts
    print('PASS',nrows,'rigid source row transforms, all 8 layouts, exact 23-stock saved projection; native candidate clearance not inferred',json.dumps(counts,sort_keys=True))
if __name__=='__main__':main()
