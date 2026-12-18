"""Assertions against captured game ticks. No simulation or synthetic combat events."""
from pathlib import Path
from collections import defaultdict
import sys

base = Path(__file__).resolve().parents[1]/'evidence/v0.2.0'
logs = [Path(s) for s in sys.argv[1:]] or [base/'suite.log',base/'reload.log']
rows, poses = defaultdict(list), defaultdict(list)
records = defaultdict(list)
for log in logs:
    for line in log.read_text(encoding='utf8',errors='replace').splitlines():
        if not line.startswith('QA '): continue
        _,kind,*parts = line.split()
        if kind=='T':
            trial,time,action,age,hp,bhp,dist,z,phase,ice,death = parts
            rows[trial].append(dict(time=int(time),action=action,age=int(age),hp=float(hp),
                boss=float(bhp),dist=float(dist),z=float(z),phase=phase=='true',ice=ice=='true',death=int(death)))
        elif kind=='C':
            trial,action,age,*values=parts
            poses[action].append((int(age),*map(float,values)))
        else: records[kind].append(parts)

def first(trial,skill):
    trace=rows[trial]
    i=next(i for i,r in enumerate(trace) if r['action']==skill)
    cast=[]
    for r in trace[i:]:
        if r['action']!=skill: break
        assert r['time']-trace[i]['time']==r['age']
        cast.append(r)
    return cast

def damage(trial,skill):
    cast=first(trial,skill)
    return [(r['age'],round(prev['hp']-r['hp'],2)) for prev,r in zip(cast,cast[1:]) if prev['hp']>r['hp']]

for trial,skill,expected in [
    ('legacy','slam',[(20,10)]),('swing','swing',[(10,6)]),('spike','spike',[(23,8)]),
    ('wave_middle','wave',[(24,7)]),('wave','wave',[(30,8)]),
    ('combo','combo',[(12,5),(26,5),(45,9)]),('arc_exit','swing',[]),('slam_exit','slam',[]),
    ('sidestep','spike',[]),('charge_exit','charge',[]),('wave_exit','wave',[]),('combo_exit','combo',[])]:
    hits=damage(trial,skill)
    print(trial,hits)
    assert hits==expected,trial

# A knockback across 3 blocks can put the same player into the next annulus.
near=damage('wave_near','wave')
assert near in ([(18,6)],[(18,6),(24,1)])
if len(near)==2: assert first('wave_near','wave')[24]['dist']>=3
print('wave_near',near)
hits=damage('charge','charge')
assert len(hits)==1 and 18<=hits[0][0]<=28 and hits[0][1]==9
assert first('charge','charge')[-1]['z']>9
# The wall ends at z=5. A legal melee attack after navigating around it is expected.
assert all(r['action']!='charge' for r in rows['wall'])
assert all(r['action']=='idle' and r['hp']==20 for r in rows['wall'] if r['z']<4)
assert any(r['z']>5 and r['action']=='swing' for r in rows['wall'])
armor=first('armor','armor')
assert armor[19]['ice'] and not armor[18]['ice']
assert 0<armor[19]['boss']-armor[-1]['boss']<armor[0]['boss']-armor[18]['boss']
phase=first('awaken','awaken')
assert not phase[23]['phase'] and phase[24]['phase']
assert any(r['action']=='wave' for r in rows['awaken'])
assert records['RECIPES'][0]==['true','true']
assert records['USE']==[['froststone_guardian_spawn_egg','CONSUME','left=0','count=1'],
                       ['frost_sigil','CONSUME','left=0','count=1'],['frost_sigil','FAIL','left=1','count=1']]
assert records['REWARD']==[['true','1','true']]
blade=records['BLADE'][0]
assert blade[:2]==['CONSUME','FAIL'] and float(blade[2])<20 and blade[3]=='true'
assert records['KIT'][0][0]=='15' and records['KIT'][0][-1]=='iron_sword'
assert min(r['dist'] for r in rows['iron'])<3 and min(r['boss'] for r in rows['iron'])<240
assert min(r['hp'] for r in rows['iron'])<20
assert records['LOAD'][0][1]=='123.0'
saved=records['SAVE'][0]
assert saved[2:]==['20','true','COMBO']
assert records['RELOADED'][0]==[saved[0],saved[1],'true','NONE']
assert max(r['death'] for r in rows['loot'])>=19
assert any(abs(p[5])>1 and p[7]>=13 for group in poses.values() for p in group)
# Check authored poses at their actual keyframes, with one tick for the render sample.
# Spike lunges left-handed, so inspect the torso dip rather than the off-hand.
for skill,age,col,limit in [('swing',7,1,1.5),('slam',16,1,2.25),('spike',23,3,4.5),
                            ('charge',16,3,4),('armor',19,1,.9),('wave',15,1,1.9),
                            ('combo',40,1,2.2),('awaken',24,1,1.5)]:
    assert any(abs(p[0]-age)<=1 and abs(p[col])>limit for p in poses[skill]),skill
    for a,b in zip(poses[skill],poses[skill][1:]):
        if b[0]==a[0]+1 and a[0]>1 and not b[7]:
            assert abs(a[1]-b[1])<1.1 and abs(a[2]-b[2])<.8,(skill,a,b)
assert max(abs(p[4]) for p in poses['idle'])>.2
print('PASS first casts, dodges, armor, transition, iron kit, items, death, loot, advancement, poses and reload')
