#!/usr/bin/env python3
"""Derive physical native witness TSV and actual source-designed forward/reverse paths.
No saved world reads and no adaptation from observed terrain. A detached native receipt
supplies only the accepted instance transform and exact adaptive approach descriptor."""
from pathlib import Path
from collections import deque,Counter
import argparse,gzip,hashlib,json,re,sys,subprocess
import numpy as np
from check_badlands_adaptive_approach import geometry
from badlands_kitchen_door_overlay import apply,DOORS
R=Path(__file__).resolve().parents[1]
A=R/'art/world/badlands';O=R/'src/main/resources/data/riftstrata/badlands_production'
sha=lambda b:hashlib.sha256(b).hexdigest()
def file_sha(p):return sha(p.read_bytes())
def write_new(p,data):
    p=Path(p).resolve();assert not p.exists();p.parent.mkdir(parents=True,exist_ok=True)
    with p.open('xb')as f:f.write(data)
M=json.loads((O/'source-manifest.json').read_text());raw,pal_bytes,overlay=apply((A/'grid.bin').read_bytes(),(A/'palette.txt').read_bytes());assert all(M[k]==v for k,v in overlay.items())
assert sha(raw)==M['gridSHA'] and sha((O/'integration.json').read_bytes())==M['integrationSHA']
v=np.frombuffer(raw,dtype='<u2').reshape(224,224,112)
p=(O/'palette.txt').read_text().splitlines();assert file_sha(O/'palette.txt')==M['paletteSHA'] and (O/'palette.txt').read_bytes()==pal_bytes
assert {tuple(map(int,(x,y,z))):p[int(v[x,z,y])]for x,z,y in np.argwhere(np.isin(v,[p.index(d)for d in DOORS.values()]))}==DOORS
mask_raw=gzip.decompress((O/'column-mask.bin.gz').read_bytes());assert sha(mask_raw)==M['columnMaskSHA']
mask=np.frombuffer(mask_raw,dtype='uint8').reshape(224,224,2)
J=json.loads((O/'integration.json').read_text())
for name,pin in M['partsSHA'].items():assert file_sha(O/name)==pin
def name(x,y,z):
    q=p[int(v[x,z,y])].split(':',1)[0]
    return 'minecraft:'+('skeleton_skull'if q=='wither_skeleton_skull'else q)
def isair(n):
    return n in DOORS.values()or n=='air'or n.startswith(('ladder','rail','powered_rail','iron_door','red_carpet','stone_pressure_plate','dead_bush','spruce_pressure_plate','tripwire','lever','light_weighted_pressure_plate'))
def issolid(n):
    return not isair(n)and not n.startswith('spruce_door:')and not any(s in n for s in ('_fence','_wall','_trapdoor','_pane','_bars','chest','slab','bed:','chain','lantern','water','brewing','cactus','magma','torch','pot','campfire','bell','candle','skull','cobweb'))
assert all(isair(s)and not isair(s.replace('open=true','open=false')) and not issolid(s.replace('open=true','open=false'))for s in DOORS.values())
air=np.array(list(map(isair,p)))[v];floor=np.array(list(map(issolid,p)))[v]
# Existing route graph is provably identical for the production overlay's
# initial open pose only; the native close/open test is still separate.
art_v=np.frombuffer((A/'grid.bin').read_bytes(),dtype='<u2').reshape(224,224,112)
art_p=(A/'palette.txt').read_text().splitlines()
assert np.array_equal(air,np.array(list(map(isair,art_p)))[art_v])
assert np.array_equal(floor,np.array(list(map(issolid,art_p)))[art_v])
assert np.count_nonzero(v!=art_v)==4
del art_v,art_p
walk=floor&np.roll(air,-1,2)&np.roll(air,-2,2)
def g(x,z,y):return p[int(v[x,z,y])]
def valid(q):
    x,z,h=q
    return 0<x<223 and 0<z<223 and 1<=h<109 and (walk[x,z,h]or(g(x,z,h+1).startswith('ladder:')and air[x,z,h+2]))
faces={(1,0):'east',(-1,0):'west',(0,-1):'north',(0,1):'south'}
def links(q):
    x,z,h=q
    if 'ladder'in g(x,z,h+1)or 'ladder'in g(x,z,h):
        for y in (h+1,h-1):
            if valid((x,z,y))and('ladder'in g(x,z,y+1)or walk[x,z,y]):yield x,z,y
    for(dx,dz),face in faces.items():
        a=x+dx;b=z+dz
        if not(0<a<223 and 0<b<223):continue
        if walk[a,b,h]:yield a,b,h
        if g(a,b,h+1).startswith('ladder:')and valid((a,b,h)):yield a,b,h
        if walk[a,b,h+1]and air[x,z,h+3]and('_stairs:facing='+face in g(a,b,h+1)or 'ladder:'in g(x,z,h+1)):yield a,b,h+1
        if walk[a,b,h-1]and air[a,b,h+2]and '_stairs:facing='+faces[-dx,-dz]in g(x,z,h):yield a,b,h-1
        if g(a,b,h).startswith('ladder:')and air[a,b,h+1]and air[a,b,h+2]:yield a,b,h-1
def route(s,t,limit):
    assert valid(s)and valid(t),(s,t)
    q=deque([(s,0)]);prev={s:None}
    while q:
        u,d=q.popleft()
        if u==t:
            path=[]
            while u is not None:path.append(u);u=prev[u]
            return path[::-1]
        if d>=limit:continue
        for a in links(u):
            if a not in prev:prev[a]=u;q.append((a,d+1))
    raise AssertionError(('source route blocked',s,t,limit))
def xzy(q):x,y,z=q;return x,z,y
def xyz(q):x,z,y=q;return x,y,z
# Only explicit known full, dry source floors get native full-support kind.
whole={'stone','deepslate','andesite','diorite','granite','tuff','calcite','red_sandstone','smooth_red_sandstone',
       'sandstone','smooth_sandstone','dirt','coarse_dirt','rooted_dirt','clay','packed_mud','mud_bricks','bricks',
       'stone_bricks','deepslate_bricks','deepslate_tiles','cobbled_deepslate','polished_andesite','polished_basalt',
       'obsidian','crying_obsidian','blackstone','polished_blackstone','polished_blackstone_bricks','bedrock'}
def full(n):
    n=n.split(':')[-1]
    return n in whole or n.endswith(('_terracotta','_planks','_log','_wood','_ore','_wool'))or n=='terracotta'
physical={};lootrows={};role_counts=Counter();part_counts={}
def add(pos,role,prefer_support=False):
    x,y,z=map(int,pos);assert 0<=x<224 and 0<=z<224 and 0<=y<112
    rawname=name(x,y,z);kind='air'if rawname=='minecraft:air'else 'support'if prefer_support and full(rawname)else 'block'
    lo,hi=map(int,mask[x,z])
    assert lo<=y<=hi+3,(pos,role,lo,hi,rawname)
    before=physical.get((x,y,z))
    if before is None or before[1]=='block'and kind=='support':physical[x,y,z]=(role,kind,rawname)
    else:assert before[2]==rawname
    role_counts[role.split('.')[0]]+=1
def path_witness(path,label):
    for ix,(x,z,y)in enumerate(path):
        for k in range(3):add((x,y+k,z),f'route.{label}.{ix}.{k}',k==0)
routes={}
for key,points in J['route_support_blocks'].items():
    segments=[]
    for ix,(a,b) in enumerate(zip(points,points[1:])):
        aa,bb=xzy(a),xzy(b);limit=int(sum(abs(x-y)for x,y in zip(aa,bb))*1.65+9)
        f=route(aa,bb,limit);r=route(bb,aa,limit)
        path_witness(f,f'{key}.{ix}.forward');path_witness(r,f'{key}.{ix}.reverse')
        segments.append(dict(forward=[xyz(u)for u in f],reverse=[xyz(u)for u in r],limit=limit))
    routes[key]=segments
assert len(routes)==24 and sum(map(len,routes.values()))==102
# Exact authored seam to entry; source BFS excludes boundary z223, so explicitly
# join its supported final row to adjacent original row222.
seam=(78,223,34);inner=(78,222,34);entry=(91,198,34)
entry_forward=[seam]+route(inner,entry,120);entry_reverse=route(entry,inner,120)+[seam]
path_witness(entry_forward,'sourceEntry.forward');path_witness(entry_reverse,'sourceEntry.reverse')
for x in (77,78,79):
    for k in range(4):add((x,34+k,223),f'entry.seam.{x}.{k}',k==0)
# All 26 actual source chests and exact production table identities; no loot sample fabrication.
for ix,c in enumerate(J['containers']):
    q=tuple(c['block']);assert name(*q)=='minecraft:chest'
    table=c['table']or f'riftstrata:chests/production/badlands/cache_{ix}'
    if q==(110,10,8):table='riftstrata:chests/production/badlands/deep_hall'
    lootrows[q]=(f'cache.{ix:02}',table);add(q,f'cache.{ix:02}')
    add((q[0],q[1]-1,q[2]),f'cache.{ix:02}.bearing',True)
    add((q[0],q[1]+1,q[2]),f'cache.{ix:02}.head')
# Every functional source mechanism. Properties are in the source JSON report;
# native block witness is exact registry ID, not a fake redstone/collision proof.
mechanisms=[]
for x,z,y in np.argwhere(np.isin(v,[i for i,n in enumerate(p)if any(k in n.split(':',1)[0]for k in ('_door','_trapdoor','_fence_gate','_pressure_plate','_button','tripwire','lever','bell','rail','ladder'))])):
    q=int(x),int(y),int(z);add(q,'mechanism');mechanisms.append((q,g(int(x),int(z),int(y))))
# Source edit positions, all 21 actual source feet and original nearby supports.
for key,area in J['areas'].items():
    for c in area['edits']:add(c['block'],f'event.{key}.edit')
    for c in area['spawn_feet']:
        x,y,z=c['block']
        for dy in (-1,0,1,2):
            assert 0<=y+dy<112;add((x,y+dy,z),f'event.{key}.spawn',dy==-1)
for q in ((109,35,121),(91,37,86),(93,7,14),(94,8,13)):assert tuple(q)in physical
# All retained visible faces and non-geological authored solids, all retained bottom
# source rows. This is still a bounded explicit witness, not hidden raw mass equivalence.
solid=v!=0;visible=np.zeros_like(solid)
visible[1:]|=~solid[:-1];visible[:-1]|=~solid[1:]
visible[:,1:]|=~solid[:,:-1];visible[:,:-1]|=~solid[:,1:]
visible[:,:,1:]|=~solid[:,:,:-1];visible[:,:,:-1]|=~solid[:,:,1:]
visible[[0,-1],:,:]=True;visible[:,[0,-1],:]=True;visible[:,:,-1]=True
yy=np.arange(112)[None,None,:];retained=solid&(yy>=mask[:,:,0,None])&(yy<=mask[:,:,1,None])
geo={'stone','deepslate','andesite','diorite','granite','tuff','calcite','red_sandstone','smooth_red_sandstone','sandstone','smooth_sandstone','dirt','coarse_dirt','rooted_dirt','grass_block','clay','mud','packed_mud','sand','red_sand','gravel'}
geoids=[i for i,n in enumerate(p)if n.split(':',1)[0]in geo or n.split(':',1)[0].endswith(('terracotta','_ore'))]
nong=~np.isin(v,geoids)
for x in range(224):
    for z in range(224):
        lo,hi=map(int,mask[x,z]);assert 0<=lo<=hi<112
        add((x,lo,z),'foundation.lowest',True);add((x,hi,z),'surface.top')
for x,z,y in np.argwhere(retained&(visible|nong)):add((int(x),int(y),int(z)),'authored.visible_or_functional')
for part in J['parts']:
    x,y,z=part['origin'];dx,dy,dz=part['size'];q=retained[x:x+dx,z:z+dz,y:y+dy]
    n=int(q.sum());part_counts[str(part['order'])]=n
    if n:
        a,b,c=map(int,np.argwhere(q)[n//2]);add((x+a,y+c,z+b),f'part.{part["order"]}')
assert len(lootrows)==26 and sum(v>0 for v in part_counts.values())==126
def emit(transform,approach=None):
    rows=[]
    for pos,(role,kind,value)in sorted(physical.items()):
        x,y,z=transform(pos);a,b,c=pos
        rows.append((f'{role}.{a}.{b}.{c}',x,y,z,kind,value))
    for pos,(role,value)in sorted(lootrows.items()):
        rows.append((role+'.loot',*transform(pos),'loot',value))
    if approach:
        end,mode,endx=approach
        localrows,nodes,limit=geometry(end,mode,endx)
        states={'floor':'red_sandstone','air':'air','stairs_south':'red_sandstone_stairs','stairs_north':'red_sandstone_stairs',
                'fence':'spruce_fence','gate':'spruce_fence_gate','ladder':'ladder'}
        for pos,(mat,base)in sorted(localrows.items()):
            rows.append((f'outer.{pos[0]}.{pos[1]}.{pos[2]}',*transform(pos),'air'if mat=='air'else 'support'if mat=='floor'and base else 'block','minecraft:'+states[mat]))
    assert len(rows)==len({r[0]for r in rows})<=250000,len(rows)
    return rows
def rot(x,z,r):
    return {'NONE':(x,z),'CLOCKWISE_90':(223-z,x),'CLOCKWISE_180':(223-x,223-z),'COUNTERCLOCKWISE_90':(z,223-x)}[r]
def main():
    ap=argparse.ArgumentParser();ap.add_argument('--out',type=Path,required=True);ap.add_argument('--manifest',type=Path,required=True)
    ap.add_argument('--receipt',type=Path);ap.add_argument('--receipt-sha');ap.add_argument('--native-log',type=Path)
    aa=ap.parse_args();desc=None
    if aa.receipt:
        assert aa.receipt_sha and file_sha(aa.receipt)==aa.receipt_sha and aa.native_log
        r=json.loads(aa.receipt.read_text());assert r['clean']and r['passed']and r['mode']=='detached'
        donor=(aa.receipt.resolve().parent/'RecoveryBadlandsSynthetic').resolve()
        assert not aa.out.resolve().is_relative_to(donor)and not aa.manifest.resolve().is_relative_to(donor)
        assert file_sha(aa.native_log)==r['rawSHA']
        # A newer test-only generator is allowed, but it cannot read different
        # production geometry/source assets from a neighboring code revision.
        source=r['bind']['source'];assert re.fullmatch('[0-9a-f]{40,64}',source)
        runtime_paths=[R/'src/main/java/dev/riftstrata/world/badlands'/n for n in ('BadlandsProductionTown.java','BadlandsAdaptiveApproach.java','BadlandsProductionSource.java','BadlandsProductionPiece.java')]
        runtime_paths += [O/n for n in ('source-manifest.json','integration.json','palette.txt','parts.tsv','column-mask.bin.gz')]
        for path in runtime_paths:
            frozen=subprocess.check_output(['git','show',source+':'+path.relative_to(R).as_posix()],cwd=R)
            assert frozen==path.read_bytes(),('runtime source differs from actual receipt',path)
        logs=aa.native_log.read_text(errors='strict').splitlines()
        layouts=[m for l in logs if (m:=re.search(r'RECOVERY_QA LAYOUT origin=(-?\d+),(-?\d+),(-?\d+) turn=(NONE|CLOCKWISE_90|CLOCKWISE_180|COUNTERCLOCKWISE_90) version=2 approachEnd=(-?\d+) approachMode=([1-4]) approachEndX=(\d+)$',l))]
        assert len(layouts)==1,'actual detached observer must emit exact approach descriptor'
        m=layouts[0];ox,oy,oz=map(int,m.group(1,2,3));turn=m[4];end,mode,endx=map(int,m.group(5,6,7))
        root=r['root'];assert (ox,oz)==(root[0]*16-112,root[1]*16-112)
        assert r['pieceCount']==(129 if mode==3 else 128)and 66<=endx<=77
        assert (mode!=3 or turn in ('NONE','COUNTERCLOCKWISE_90'))and(mode!=4 or turn in ('CLOCKWISE_90','CLOCKWISE_180'))
        def transform(q):
            x,y,z=q;a,b=rot(x,z,turn);return ox+a,oy+y,oz+b
        rows=emit(transform,(end,mode,endx))
        footprint={tuple(q)for q in r['footprint']}
        assert all((x//16,z//16)in footprint for _,x,y,z,_,_ in rows)
        desc=dict(receiptSHA=aa.receipt_sha,nativeLogSHA=r['rawSHA'],sourceCommit=source,artifactPins=r['bind'],runtimePaths={path.relative_to(R).as_posix():file_sha(path)for path in runtime_paths},root=root,digest=r['digest'],origin=[ox,oy,oz],rotation=turn,approachEnd=end,approachMode=mode,approachEndX=endx)
    else:
        assert aa.receipt_sha is None and aa.native_log is None
        rows=emit(lambda q:q)
    text='# '+('WORLD coordinates pinned to native detached receipt'if desc else 'LOCAL design coordinates only; DO NOT use as actual world coordinates')+'\n'
    text+='\n'.join('\t'.join(map(str,row))for row in rows)+'\n';encoded=text.encode()
    info=dict(scope='Design-source witnesses only; no native physical or survival claim.',generatorSHA=file_sha(Path(__file__)),gridSHA=M['gridSHA'],columnMaskSHA=M['columnMaskSHA'],integrationSHA=M['integrationSHA'],descriptor=desc,tsvSHA=sha(encoded),witnesses=len(rows),kinds=dict(Counter(row[4]for row in rows)),sourceParts=part_counts,hiddenOnlyParts=[k for k,v in part_counts.items()if not v],routes=routes,sourceEntry=dict(forward=[xyz(q)for q in entry_forward],reverse=[xyz(q)for q in entry_reverse]),mechanisms=mechanisms,all26Loot=[dict(block=q,table=t)for q,(_,t) in sorted(lootrows.items())],foundationAnchorCount=224*224,footingNote='Lowest retained source cell exact, actual underlying geology chain must be verified separately by native initial/late footing receipts; no invented native material.')
    write_new(aa.out,encoded);write_new(aa.manifest,(json.dumps(info,indent=2)+'\n').encode())
    print('BADLANDS_DESIGN_WITNESSES',len(rows),info['kinds'],sha(encoded),file_sha(aa.manifest))
if __name__=='__main__':main()
