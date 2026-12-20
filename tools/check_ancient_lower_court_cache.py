"""Read-only static audit. Established court provenance, not a new gameplay test."""
from fractions import Fraction as F
from hashlib import sha256
from pathlib import Path
import itertools,json
from check_ancient import BASE,unpack

OLD='lower_court'
NEW='lower_court_cache'
Q='riftbound:ancient/'
A=BASE/'structures/ancient'
EXPECTED={(2,1,7),(2,1,5),*((3,y,z) for y in (1,2) for z in (4,5,6)),*((x,0,z) for x,z in ((3,7),(2,7),(2,6)))}
ROTS={'NONE':lambda x,z:(x,z),'CW90':lambda x,z:(-z,x),'CW180':lambda x,z:(-x,-z),'CCW90':lambda x,z:(z,-x)}

def digest(b):return sha256(b).hexdigest()
def read(name):
    data=(A/(name+'.nbt')).read_bytes()
    d=unpack(data)
    p=d['palette'];blocks={tuple(x['pos']):(p[x['state']]['Name'],p[x['state']].get('Properties',{}),x.get('nbt',{})) for x in d['blocks']}
    assert d['DataVersion']==3465 and d['size']==[9,7,11] and len(blocks)==693 and not d['entities']
    return data,blocks
def transform(p,r):
    x,y,z=p;u,v=r(x,z);return u,y,v
def line_hit(a,b,q):
    lo,hi=F(0),F(1)
    for x,y,d in zip(a,b,q):
        if y==x:
            if x<d or x>d+1:return False
            continue
        u,v=sorted(((d-x)/(y-x),(d+1-x)/(y-x)))
        lo=max(lo,u);hi=min(hi,v)
        if lo>=hi:return False
    return True
def stood(p,d):
    x,_,z=p
    return d[x,0,z][0] in ('minecraft:deepslate_bricks','minecraft:cut_copper') and d[x,1,z][0]==d[x,2,z][0]=='minecraft:air'
def box(pts):
    pts=tuple(pts)
    return tuple(map(min,zip(*pts))),tuple(map(max,zip(*pts)))
def overlap(a,b):
    return all(max(a[0][i],b[0][i])<=min(a[1][i],b[1][i]) for i in range(3))
def corners(bb):
    return itertools.product(*[(bb[0][i],bb[1][i]) for i in range(3)])

a,x=read(OLD);b,y=read(NEW)
assert digest(a)=='148e44f94cf0bd386c631b526814c21357917be7368b11e904494a12ccb6306f'
assert {p for p in x if x[p]!=y[p]}==EXPECTED
assert all(0<p[0]<8 and 0<p[2]<10 and p[1]<3 for p in EXPECTED)
assert y[4,1,0]==x[4,1,0] and y[4,2,0]==x[4,2,0]
assert [d for d in x.values() if d[0]=='minecraft:barrel']==[d for d in y.values() if d[0]=='minecraft:barrel']==[y[2,1,5]]
assert y[2,1,5][2]['LootTable']=='riftbound:chests/ancient/tomb'
assert all(y[p][0]=='minecraft:cut_copper' for p in ((3,0,7),(2,0,7),(2,0,6)))
spine=[(4,1,z) for z in range(1,8)]
assert all(stood(p,x) and stood(p,y) for p in spine)
path=[spine[-1],(3,1,7),(2,1,7),(2,1,6)]
assert all(stood(p,y) for p in path)
target=(2,1,5)
for u,v in zip(path,path[1:]+[target]):
    assert sum(abs(i-j) for i,j in zip(u,v))==1
old_evidence=Path('evidence/world-expansion/ancient-railway/versioned-template-0ef24968.json').read_bytes()
assert digest(old_evidence)=='827a5a461e5a73dcdf4d2c05c5607f774ced8d623183cae68dbc3241c4d0c87c'
e=json.loads(old_evidence)['official_old_clone_upgrade']
assert e['pass'] and e['original']['natural_seed']==12001 and e['original']['original_native_start_checked']==[0,191]
relative={}
for p in e['checked_edit_and_underfloor']['pieces']:
    if p['template'].split('/')[-1] not in ('waystation',OLD,'rail_station'):continue
    m=tuple(c-b for c,b in zip(p['bb'][:3],(17,98,3071)))
    M=tuple(c-b for c,b in zip(p['bb'][3:],(17,98,3071)))
    assert p['rotation']=='NONE'
    relative[p['template'].split('/')[-1]]=m,M
assert relative[OLD]==box(x)
pool=json.loads((BASE/'worldgen/template_pool/ancient/city.json').read_text())
assert pool['fallback']=='minecraft:empty'
assert [p['element']['location'] for p in pool['elements']]==[Q+n for n in ('library','tomb',NEW)]
assert all(p['weight']==1 and p['element']['projection']=='rigid' and p['element']['processors']=='minecraft:empty' for p in pool['elements'])
rr={}
for k,r in ROTS.items():
    box_old=box(transform(p,r) for p in x);box_new=box(transform(p,r) for p in y)
    assert box_old==box_new
    other={j:box(transform(q,r) for q in corners(v)) for j,v in relative.items() if j!=OLD}
    assert not any(overlap(p,box_new) for p in other.values())
    t={transform(p,r):v for p,v in y.items()}
    assert all(stood(transform(p,r),t) for p in path)
    # Work in transformed integer-cell centroids, not in rotated real-point offsets.
    eye=tuple(F(v)+offset for v,offset in zip(transform((4,1,1),r),(F(1,2),F(8,5),F(1,2))))
    tip=tuple(F(v)+F(1,2) for v in transform(target,r))
    mark=[transform((3,yy,z),r) for yy in (1,2) for z in (4,5,6)]
    assert any(line_hit(eye,tip,p) for p in mark),k
    rr[k]={'bounds':box_new,'path':[transform(p,r) for p in path],'historical_other_piece_envelopes_disjoint':True}
print(json.dumps({'legacy_sha':digest(a),'new_sha':digest(b),'changed_cells':len(EXPECTED),'unchanged_cells':len(x)-len(EXPECTED),
 'cache_access_steps_from_aisle':len(path)-1,'one_barrel_relocated':True,'existing_tomb_table_unchanged':True,
 'old_natural_receipt_sha':digest(old_evidence),'historical_natural_court_bounds':(17,98,3071,25,104,3081),
 'rotations':rr,'scope':'static geometry, unchanged legacy resources, historical native placement only; no new play/light/loot runtime evidence'},indent=2))
