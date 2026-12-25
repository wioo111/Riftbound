"""Independent expanded city roster. Old 62-component anchor must not prove this new layout."""
from pathlib import Path
from collections import Counter
C=((0,27),(48,78),(88,0),(8,-78),(-88,-30)); K=((48,27),(88,78),(88,-78),(-88,-78));NAMES=('archive','market','foundry','ossuary','relay')
def expected(root_asset,sign):
    rows=[('ROOT',root_asset,'NONE',-15,0,-14)]
    def add(role,name,x,y,z,rot='NONE'):rows.append((role,'abyss/district/'+name,rot,x,y,z))
    centers=[(x*sign,z)for x,z in C];corners=[(x*sign,z)for x,z in K]
    for (x,z),name in zip(centers,NAMES):
        add('BODY','body_'+name+'_full',x-12,12,z-12)
        for dx,dz in ((5,5),(19,5),(5,19),(19,19)):add('SHAFT','shaft_'+('up'if dx==5 else 'down'),x-14+dx,23,z-14+dz)
    for a,b,k in zip(centers,centers[1:],corners):
        def direction(p):
            d=(p[0]-k[0],p[1]-k[1]);assert bool(d[0])!=bool(d[1]);return 'west'[0] if d[0]<0 else 'east'[0] if d[0]>0 else 'north'[0] if d[1]<0 else 'south'[0]
        add('TURN','turn_'+direction(a)+direction(b)+'_full',k[0]-3,13,k[1]-3)
        for p in (a,b):
            vertical=p[0]==k[0];assert vertical or p[1]==k[1]
            start,corner=(p[1],k[1])if vertical else(p[0],k[0]); assert start!=corner
            # local body occupied span -12..18, turn occupied -3..3; leave no unlabeled gap.
            from_,to_=(start+19,corner-4)if start<corner else(corner+4,start-13)
            length=to_-from_+1;assert length>=18
            add('GALLERY','gallery_'+str(length),p[0]-3 if vertical else from_,13,from_ if vertical else p[1]+3,'NONE'if vertical else 'COUNTERCLOCKWISE_90')
            for m in (length//4,length//2,3*length//4):
                add('MARKER','marker_full',p[0]+5 if vertical else from_+m,13,from_+m if vertical else p[1]+5)
    assert Counter(r[0]for r in rows)==dict(ROOT=1,BODY=5,SHAFT=20,GALLERY=8,TURN=4,MARKER=24)
    return rows
