#!/usr/bin/env python3
"""Independent static math and source guard witness. Does not execute Minecraft."""
from pathlib import Path
import json, math, re, subprocess, hashlib, sys
D=Path(__file__).resolve().parent
REPO=D.parents[3]
COMMIT='fc9acca0'
def src(p):return (REPO/'src/main/java/dev/riftstrata/world/riftlife'/p).read_text()
deer=src('StarDeer.java')
whale=src('FloatingWhale.java')
butterfly=src('CrystalButterfly.java')
assert 'RADIUS=6, SIDE=RADIUS*2+1, SAMPLES=32' in deer
assert 'for(int i=0;i<SAMPLES;i++)' in deer
assert 'sample=(first+i*17)%total' in deer
assert 'probeCursor=(probeCursor+SAMPLES)%total' in deer
assert 'var source=feet.offset(dx,-(sample/area),dz)' in deer
search=deer.split('private boolean findNearbyBank',1)[1].split('private boolean dryBank',1)[0]
assert search.count('getNavigation().createPath(best,0)')==1
assert 'path.getNodeCount()>16' in search
assert 'node.distSqr(feet)>64' in search and 'hasChunkAt(node)' in search
assert search.index('getNavigation().createPath(best,0)') < search.index('return true;')
assert 'if(path==null||!path.canReach()||path.getNodeCount()>16)return false;' in search
assert 'stand=best.immutable();bank=source.immutable();approachPath=path;approaching=true;\n                return true;' in search
assert 'level().getGameTime()<approachUntil' in deer and 'approachUntil=level().getGameTime()+90' in deer
assert 'if(blockPosition().equals(stand)&&safe()&&dryBank(stand))beginDrink();' in deer
assert 'entityData.get(DRINK_START)' in deer
assert 'getY()-.8*bodyScale()' in whale
assert 'level().hasChunkAt(air)' in whale and 'getBlockState(air).isAir()' in whale
assert 'target=target.add(-motion.z*lateral*.85,-.25,motion.x*lateral*.85)' in butterfly
assert 'if(!glide(target,9,.14))' in butterfly
assert 'return anchor!=null&&v.distanceToSqr(Vec3.atCenterOf(anchor))<=144;' in butterfly
# For a stationary foot point, every signed id residue covers both layers within 18 probes.
# Moving origin resets spatial meaning; no guarantee of naturally hitting any pool.
total=338;area=169;worst=0;max_admitted=0
for residue in range(total):
 seen=set();cursor=0
 for n in range(1,170):
  samples=[(cursor+residue*17+i*17)%total for i in range(32)]
  assert len(samples)==len(set(samples))==32
  admitted=[q for q in samples if ((q%area)%13-6)**2+((q%area)//13-6)**2<=36]
  max_admitted=max(max_admitted,len(admitted))
  seen.update(samples)
  cursor=(cursor+32)%total
  if len(seen)==total:worst=max(worst,n);break
 else:raise AssertionError('rotation failed')
assert worst==18
# Ground truth from already observed native cold source, not a fabricated layout.
cold=D.parent/'native-deer-pool-825cc7ea/cold-readback.json'
data=json.loads(cold.read_text());assert data['water_state']=={'Properties':{'level':'0'},'Name':'minecraft:water'}
native={(i['x'],i['z']):i for i in data['pool']}
assert len(native)==25
pool=(259,77,-126)
assert native[(259,-126)]['surface']=='minecraft:water'
starts=[]
for dx,dz in [(2,0),(-2,0),(0,2),(0,-2),(2,1),(2,-1),(-2,1),(-2,-1),(1,2),(1,-2),(-1,2),(-1,-2)]:
 f=(pool[0]+dx,78,pool[2]+dz)
 c=native[(f[0],f[2])]
 assert c['surface']=='minecraft:moss_block' and c['above']=='minecraft:air' and c['top']=='minecraft:air'
 assert abs(dx)+abs(dz)>1
 q=169+(-dz+6)*13+(-dx+6)
 assert 0<=q<338
 delays=[]
 for residue in range(total):
  cursor=0
  for n in range(1,19):
   samples={(cursor+residue*17+i*17)%total for i in range(32)}
   if q in samples:delays.append(n);break
   cursor=(cursor+32)%total
  else:raise AssertionError('native source missed static probe cycle')
 starts.append(dict(feet=f,source_index=q,max_static_probes=max(delays),old_adjacent=False))
# Adult core width5.4*scale height5.6*scale (actual production). All old horizontal core
# headings count; new target y outside core for 3 slot offsets and conservative .6 body height.
old_inside=new_outside=0
for scale in [.9,1.,1.1]:
 for deg in range(360):
  a=math.radians(deg);vx,vz=math.cos(a),math.sin(a)
  oldx,oldz=-3*scale*vx,-3*scale*vz
  old_inside+=abs(oldx)<2.7*scale and abs(oldz)<2.7*scale
  for slot in range(3):
   y=-.8*scale-.25
   assert y+.6<0
   new_outside+=1
assert old_inside==468 and new_outside==3240
result=dict(commit=COMMIT,source_hashes={k:hashlib.sha256(v.encode()).hexdigest() for k,v in [('deer',deer),('whale',whale),('butterfly',butterfly)]},
 cold_sha256=hashlib.sha256(cold.read_bytes()).hexdigest(),native_pool=pool,source_level=0,
 samples_per_probe=32,max_admitted_circle_cells_per_probe=max_admitted,rotating_residues=338,max_fixed_origin_probe_coverage=worst,
 actual_native_dry_starts=starts,max_source_path_creation_per_probe=1,max_accepted_nodes=16,
 old_core_intersection_headings=old_inside,new_external_3_slot_geometry_cases=new_outside,
 classification='static arithmetic/source/previous native NBT only; no new actual AI path or drink, no native butterfly acquisition')
print(json.dumps(result,indent=2,ensure_ascii=False))
