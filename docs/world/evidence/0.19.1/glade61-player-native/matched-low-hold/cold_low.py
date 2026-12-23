"""Independent low-profile structured Anvil readback. Does not run worlds."""
import json,sys
from pathlib import Path
D=Path(__file__).resolve().parent; R=D.parent.parent
sys.path.insert(0,str(D.parent))
import cold as original
from donor import check, tree, M
b=original.b; r=original.rot; s=r.sc
SHRUBS=((-3,-3,1),(3,-2,1),(0,3,-1))
def footprint(x,y,z,turn):
    out={}
    for a,d,f in SHRUBS:
        for i,h,j,n in [(a,0,d,'oak_log'),(a,1,d,'oak_log'),(a,1,d+f,'shroomlight'),(a,2,d,'azalea_leaves'),(a,2,d+f,'azalea_leaves')]:
            u,v=r.rot(i,j,turn); out[x+u,y+h,z+v]='minecraft:'+n
    return out
def arm(w):
    q=original.arm(w);t=s.tr(w,31,-126); observed=[]
    for x,z in r.order(505,-2010,31,-126):
        H=s.surface(t,x,z)
        for y in range(H-5,H+2):
            for turn in range(4):
                expected=footprint(x,y,z,turn)
                if not all((got:=s.state(t,*p))['Name']==want and (want!='minecraft:azalea_leaves' or got.get('Properties',{}).get('persistent')=='true') for p,want in expected.items()):continue
                def pos(dx,dy,dz):
                    a,d=r.rot(dx,dz,turn); return x+a,y+dy,z+d
                def typ(dx,dy,dz):return s.state(t,*pos(dx,dy,dz))['Name']
                hosts=[s.visible(w,12001,*pos(dx,0,dz)) for dx,dz in r.P]
                reach=3
                for u in range(-4,5):
                    safe=sum(1<<v for v in (0,1) if typ(u,-1,v) in s.SOIL and all(typ(u,h,v) in s.AIR for h in (0,1)))
                    reach &= safe
                    if reach and safe==3:reach=3
                if reach and all(h in s.HOST for h in hosts) and all(typ(u,-1,v) in s.SOIL for u,v,_ in SHRUBS):
                    observed.append(dict(origin=[x,y,z],turn=turn,hosts=hosts,typed={','.join(map(str,p)):s.state(t,*p) for p in expected}))
    q['low_observed']=observed
    return q
def compare(A,B,C):
    assert len({q['mother_sha'] for q in (A,B,C)})==1 and all(q['mother_sha']==q['mother_after_sha'] and q['clean'] for q in (A,B,C))
    assert A['indices']==B['indices']==C['indices'] and A['observer_sha']==B['observer_sha']==C['observer_sha']
    a,b,c=(q['cold'] for q in (A,B,C))
    assert not a['qualified'] and not b['qualified'] and not a['low_observed'] and not b['low_observed']
    assert not c['qualified'] and len(c['low_observed'])==1
    obs=c['low_observed'][0];assert obs['origin']==[505,64,-2010] and obs['turn']==2
    x,y,z=(p['typed_center'] for p in (a,b,c));assert x.keys()==y.keys()==z.keys()
    f=obs['typed'];assert len(f)==15 and all(x[k]['Name'] in s.AIR and y[k]['Name'] in s.AIR and z[k]==v for k,v in f.items())
    def delta(p,q):return {k:[p[k],q[k]] for k in p if k not in f and p[k]!=q[k]}
    ab=delta(x,y);bc=delta(y,z);ac=delta(x,z)
    unexplained={k:pair for k,pair in bc.items() if pair!=ab.get(k)}
    return dict(qualified=not bc,low_15=obs,no_extra_in_matched_pair=not bc,stock_vs_rotated_extras=ab,
        rotated_vs_low_extras=bc,stock_vs_low_extras=ac,unexplained_low_extras=unexplained)
