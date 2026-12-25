#!/usr/bin/env python3
"""Actual source-voxel checks; not native collision or timed survival."""
import json
from collections import deque
from pathlib import Path
import numpy as np
import scene as s

def passable(a,gate=False):
    return a=='air' or a.startswith('ladder') or '_carpet' in a or ('door' in a and ('open=true' in a or gate and a.startswith('iron_door')))
def full(a):
    return not passable(a) and not any(v in a for v in ('lantern','wall','fence','pane','bed','sign','chain','bell','rail','flower','torch','pressure_plate','button','leaves','lever','door'))
def graph(gate=False):
    pa=np.array([passable(a,gate)for a in s.palette])[s.V]
    fl=np.array([full(a)for a in s.palette])[s.V]
    la=np.array([a.startswith('ladder')for a in s.palette])[s.V]
    stand=np.zeros(s.V.shape,dtype=bool)
    stand[:,:,1:-1]=(fl[:,:,:-2]|la[:,:,1:-1])&pa[:,:,1:-1]&pa[:,:,2:]
    start=tuple(s.markers['entry']);assert stand[start[0],start[2],start[1]]
    seen={start};queue=deque([start])
    while queue:
        x,y,z=queue.popleft()
        for dx,dz in s.DIR:
            xx,zz=x+dx,z+dz
            if not(0<=xx<s.W and 0<=zz<s.D):continue
            for yy in (y-1,y,y+1):
                if not(1<=yy<s.H-1 and stand[xx,zz,yy]):continue
                if yy!=y:
                    a=s.g(xx,yy-1,zz)if yy>y else s.g(x,y-1,z)
                    if '_stairs' in a and 'facing='+s.DIR[(dx,dz)if yy>y else(-dx,-dz)] not in a:continue
                r=(xx,yy,zz)
                if r not in seen:seen.add(r);queue.append(r)
        for yy in (y-1,y+1):
            if 1<=yy<s.H-1 and stand[x,z,yy] and (la[x,z,y]or la[x,z,yy]):
                r=(x,yy,z)
                if r not in seen:seen.add(r);queue.append(r)
    return seen,int(stand.sum())
def near(c,seen):
    x,y,z=c
    return any(abs(a-x)+abs(b-z)<=2 and abs(h-y)<=1 for a,h,b in seen)
def check():
    seen,stands=graph();opened,_=graph(True)
    for name,route in s.routes.items():
        for x,y,z in route:
            assert (x,y+1,z) in seen,(name,x,y,z,'disconnected')
            assert passable(s.g(x,y+1,z)) and passable(s.g(x,y+2,z)),(name,x,y,z,'head')
        for a,b in zip(route,route[1:]):
            x,y,z=a;xx,yy,zz=b
            if y==yy:continue
            if (x,z)==(xx,zz) or (name=='well_escape' and s.g(x,y+1,z).startswith('ladder')):continue
            lo,hi=(a,b)if yy>y else(b,a)
            d=s.DIR[(hi[0]-lo[0],hi[2]-lo[2])]
            assert '_stairs' in s.g(*hi) and 'facing='+d in s.g(*hi),(name,lo,hi,s.g(*hi))
    # All three actual lanes and three clear head blocks on both vertical routes.
    for key in ('east_crypt_return','shelter_descent'):
        for x,y,z in s.routes[key]:
            for xx in range(x-1,x+2):
                assert all(s.g(xx,y+k,z)=='air'for k in (1,2,3)),(key,xx,y,z)
    # Living native legacy interactions retain exact source geometry and block types.
    assert s.g(*s.markers['sign'])=='spruce_wall_sign:facing=west'
    x,y,z=s.markers['sign'];assert full(s.g(x+1,y,z))
    x,y,z=s.markers['frame'];assert s.g(x,y,z)=='air' and full(s.g(x,y,z-1))
    x,y,z=s.markers['grave_gate']
    assert s.g(x,y-1,z)=='chiseled_stone_bricks' and s.g(x,y,z)=='iron_door:half=lower,facing=west,open=false'
    assert s.g(x,y+1,z)=='iron_door:half=upper,facing=west,open=false'
    assert s.g(*s.markers['forge_anvil'])=='anvil' and s.g(*s.markers['forge_cage'])=='spawner'
    assert s.g(*s.markers['bell'])=='bell:attachment=ceiling,facing=south'
    x,y,z=s.markers['bell'];assert full(s.g(x,y+1,z))
    for x in range(105,111):
        for z in range(63,69):
            assert s.g(x,29,z)=='mossy_cobblestone'
            for y in range(30,33):
                assert s.g(x,y,z)==('spawner'if (x,y,z)==tuple(s.markers['forge_cage'])else'air')
    for c in s.caches:
        assert near(c['block'],opened if c['key']=='crypt_relic' else seen),c
        x,y,z=c['block']
        assert s.g(x,y,z).startswith(('chest:','barrel:')),('native container missing',c)
        if s.g(x,y,z).startswith('chest:'):
            assert s.g(x,y+1,z)=='air',('native lid blocked',c,s.g(x,y+1,z))
        if c['key']=='road_supply':
            assert (81,26,132) in seen and s.g(x,y+2,z)=='air'
            assert all(full(s.g(83,h,132)) for h in range(25,30))
        if c['key']=='crypt_relic':assert not near(c['block'],seen),'key bypass'
    assert s.archaeology==[dict(block=[70,32,17],table='riftstrata:archaeology/village'),
                           dict(block=[98,32,11],table='riftstrata:archaeology/village')]
    for row in s.archaeology:
        x,y,z=row['block']
        assert s.g(x,y,z)=='suspicious_gravel' and s.g(x,y-1,z)=='mossy_cobblestone'
        assert s.g(x+1,y,z)=='gravel' and s.g(x,y+1,z)=='air'
        assert s.g(x+1,y-1,z)=='coarse_dirt'
        # Separate, real ordinary standing sides; neither block relies on a
        # hidden inaccessible wall or an event/forced room transition.
        assert (x-1,y,z) in seen and (x,y,z+1) in seen and (x,y,z-1) in seen
        assert all(s.g(a,y,b)==s.g(a,y+1,b)=='air' for a,b in ((x-1,z),(x,z-1),(x,z+1)))
        assert tuple(row['block']) not in {tuple(c['block']) for c in s.caches}
    for a in s.encounters:
        assert tuple(a['block'])in seen,a
        x,y,z=a['block'];need=4 if a['type'].endswith('wendigo') else 2
        assert all(s.g(x,y+h,z)=='air'for h in range(need)),a
    attach=0;lights=0
    for i,name in enumerate(s.palette):
        if name.startswith('ladder'):
            facing=name.split('facing=')[1];dx,dz=next(k for k,v in s.DIR.items()if v==facing)
            for x,z,y in np.argwhere(s.V==i):
                assert full(s.g(x-dx,y,z-dz)),('ladder backing',x,y,z,name,s.g(x-dx,y,z-dz))
                attach+=1
        if 'lantern' in name:
            for x,z,y in np.argwhere(s.V==i):
                direction=1 if 'hanging=true'in name else -1
                support=y+direction
                while direction==1 and s.g(x,support,z)=='chain':support+=1
                assert full(s.g(x,support,z)),('lantern',x,y,z)
                lights+=1
    return dict(scope='static source block graph; native movement, collision, loot, duration not yet measured',dimensions=[s.W,s.H,s.D],sourceSolids=int(np.count_nonzero(s.V)),areas=len(s.roles),routes=len(s.routes),routeCenters=sum(map(len,s.routes.values())),reachableStands=len(seen),allCandidateStands=stands,containers=len(s.caches),ordinaryReachable=15,keyLockedOptional=1,encounters=len(s.encounters),backedLadders=attach,supportedLights=lights,markers=s.markers)
if __name__=='__main__':print(json.dumps(check(),indent=2,ensure_ascii=False))
