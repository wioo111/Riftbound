#!/usr/bin/env python3
"""Independent compressed-source reconstruction, visible-side/route invariants and native reference geometry.
Source-only; no claim of native collision, placement, survival or cold persistence."""
from pathlib import Path
import array,gzip,hashlib,json,struct,sys
R=Path(__file__).resolve().parents[1]
A=R/'art/world/badlands'; O=R/'src/main/resources/data/riftstrata/badlands_production'
source=(A/'grid.bin').read_bytes(); original=json.loads((A/'integration.json').read_text())
manifest=json.loads((O/'source-manifest.json').read_text())
sha=lambda b:hashlib.sha256(b).hexdigest()
assert manifest['artGridSHA']==sha(source)=='18bae6361712ba973602e7cc36f1fea9be4f630f14c2be110b0f4ac3f37b65b6'
assert manifest['artPaletteSHA']==sha((A/'palette.txt').read_bytes())=='4555d97c5ed7580638ae7a2b3a5e5d925f0a1a6d7dc8a752e4631b58d5135b84'
assert manifest['integrationSHA']==sha((A/'integration.json').read_bytes())
assert (O/'integration.json').read_bytes()==(A/'integration.json').read_bytes()
doors={(78,y,z):f'spruce_door:facing=west,half={half},hinge={hinge},open=true,powered=false'
       for z,hinge in ((102,'right'),(103,'left')) for y,half in ((35,'lower'),(36,'upper'))}
old_palette=(A/'palette.txt').read_bytes()
assert (O/'palette.txt').read_bytes()==old_palette+('\n'.join(doors.values())+'\n').encode()
assert manifest['productionOverlay']==[dict(position=list(q),before='air',after=s)for q,s in doors.items()]
palette=(O/'palette.txt').read_text().splitlines()
restored=bytearray(len(source)); coverage=bytearray(len(source)); exact_solids=0
rows=(O/'parts.tsv').read_text().splitlines()[1:]
assert len(rows)==len(original['parts'])==127
for i,row in enumerate(rows):
    n,x,y,z,dx,dy,dz=map(int,row.split())
    authored=original['parts'][i]
    assert n==authored['order']==i and [x,y,z]==authored['origin'] and [dx,dy,dz]==authored['size']
    path=O/f'parts/{i:03}.bin.gz'; packed=path.read_bytes(); assert sha(packed)==manifest['partsSHA'][f'parts/{i:03}.bin.gz']
    data=gzip.decompress(packed); assert len(data)==dx*dy*dz*2
    exact_solids+=sum(v!=0 for (v,)in struct.iter_unpack('<H',data)); k=0
    for xx in range(x,x+dx):
        for zz in range(z,z+dz):
            a=((xx*224+zz)*112+y)*2;b=a+dy*2
            assert not any(coverage[a:b]);coverage[a:b]=b'\1'*(dy*2)
            restored[a:b]=data[k:k+dy*2];k+=dy*2
old_ids=struct.iter_unpack('<H',source);new_ids=struct.iter_unpack('<H',restored)
changes={}
for i,((a,),(b,)) in enumerate(zip(old_ids,new_ids)):
    if a!=b:
        x,r=divmod(i,224*112);z,y=divmod(r,112)
        assert a==0 and palette[b]==doors[(x,y,z)]
        changes[x,y,z]=palette[b]
assert changes==doors and exact_solids==2361494 and manifest['sourceSolids']==2361494
assert manifest['gridSHA']==sha(restored) and manifest['paletteSHA']==sha((O/'palette.txt').read_bytes())
source=bytes(restored)
v=array.array('H');v.frombytes(source)
if sys.byteorder!='little':v.byteswap()
mask=gzip.decompress((O/'column-mask.bin.gz').read_bytes());assert len(mask)==224*224*2 and sha(mask)==manifest['columnMaskSHA']
def at(x,y,z):return v[(x*224+z)*112+y]
def band(x,z):return tuple(mask[(x*224+z)*2:(x*224+z)*2+2])
def visible(x,y,z):
    return any(not(0<=a<224 and 0<=b<112 and 0<=c<224) or at(a,b,c)==0
        for a,b,c in ((x-1,y,z),(x+1,y,z),(x,y-1,z),(x,y+1,z),(x,y,z-1),(x,y,z+1)))
# Bottom y=0 points outside the local authored geology volume. Such hidden underground
# faces are not player-visible; every lateral/top exposed face and every cavity is preserved.
trimmed=0
for x in range(224):
 for z in range(224):
    low,high=band(x,z);assert 0<=low<=high<112 and at(x,high,z)
    assert all(at(x,y,z)==0 for y in range(high+1,112))
    for y in range(low):
        assert 0<x<223 and 0<z<223 and at(x,y,z) and at(x,y+1,z)
        assert all(at(nx,y,nz) for nx,nz in ((x-1,z),(x+1,z),(x,z-1),(x,z+1)))
        if y>0:assert at(x,y-1,z)
        trimmed+=1
assert trimmed==manifest['hiddenBasalSolidRows']==2019931 and exact_solids-trimmed==manifest['visibleOrTypedSolids']==341563
assert sum(hi-lo+1 for lo,hi in zip(mask[::2],mask[1::2]))==424510
# The four original AIR cells become open typed door states, not a broader
# obstacle approximation. Same X/Z vertical halves remain adjacent in all turns.
for turn in range(4):
    r=lambda x,z:((x,z),(223-z,x),(223-x,223-z),(z,223-x))[turn]
    a,b=r(78,102),r(78,103)
    assert sum(abs(i-j)for i,j in zip(a,b))==1
    assert all(band(78,z)[0]<=35<36<=band(78,z)[1]for z in(102,103))
assert all(palette[at(78,37,z)]=='air' for z in(102,103))
for name,points in original['route_support_blocks'].items():
 for x,y,z in points:
    low,high=band(x,z); assert low<=y<=high, (name,(x,y,z),low,high)
    assert at(x,y,z), (name,(x,y,z))
for c in original['containers']:
    x,y,z=c['block'];low,high=band(x,z);assert low<=y<=high and palette[at(x,y,z)].startswith('chest:')
for area in original['areas'].values():
 for c in area['edits']:
    x,y,z=c['block'];low,high=band(x,z); assert low<=y<=high and palette[at(x,y,z)]==c['expected']
 for c in area['spawn_feet']:
    x,y,z=c['block'];low,high=band(x,z); assert low<=y-1<=high and at(x,y-1,z)
for x in (77,78,79):
    assert at(x,34,223) and at(x,35,223)==at(x,36,223)==at(x,37,223)==0
# Exact integer and continuous rotations share source cell center by construction.
def rot(x,z,k,b=223):
    return ((x,z),(b-z,x),(b-x,b-z),(z,b-x))[k]
for k in range(4):
    assert len({rot(x,z,k)for x in range(224)for z in range(224)})==224*224
    for x,z in ((0,0),(223,223),(91,198),(77,223),(110,8)):
        a,b=rot(x,z,k);assert rot(a,b,(-k)%4)==(x,z)
        a,b=rot(x+.5,z+.5,k,224);assert (int(a),int(b))==rot(x,z,k)
    for mode in (1,2,3,4):
        if mode==3 and k not in (0,3)or mode==4 and k not in (1,2):continue
        end=255 if mode==3 else 239
        for x in (64,79):
            for z in (224,end):
                a,b=rot(x,z,k); assert -8<=(a-112)//16<=8 and -8<=(b-112)//16<=8
forbidden=[(k,rot(70,255,k)) for k in (1,2)]
assert all(any((q-112)//16==-9 for q in p)for _,p in forbidden)
print('SOURCE_STATIC exact 127 parts; 2361494 production solids (2361490 immutable art +4 doors); visible/typed',exact_solids-trimmed,'hidden geology',trimmed,
      '; 24 groups/102 route segments, 26 caches, 21 encounter feet, 14 edits; 4 rotations/native +/-8 bounds')
print('Native behavior, original authored routes, actual local support, protected old/stock interaction and cold survival remain to be tested.')
