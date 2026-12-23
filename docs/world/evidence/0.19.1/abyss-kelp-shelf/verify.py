"""Generate private new NBT; exact compare current active overlays and known real travel trace."""
from pathlib import Path
from collections import deque
import gzip, hashlib, json, math, runpy, sys
D=Path(__file__).resolve().parent;R=D.parent/'qa-repo'
sys.path.insert(0,str(R/'tools'));sys.path.insert(0,str(R/'tools/world'))
from generate_crafts_archaeology import overlay,SITES
from check_abyss import nbt_lite,POS,DIR,SWIM
from crafts_stonework_veins import STONES,overlay as stonework
old=runpy.run_path(str(R/'tools/world/abyss.py')); new=runpy.run_path(str(D/'tools/world/abyss.py'))
root=R/'src/main/resources/data/riftstrata'; out=D/'nbt'
new['generate'].__globals__['ROOT']=out
origin=(345,15,-550)
trace=json.loads((R/'docs/world/abyss-v013-evidence/potion-complete-continuous.json').read_text());assert trace['seed']==12001 and trace['complete']
segments=[leg['samples'] for leg in trace['descent_and_city_legs']]+[trace['final_phase_samples']]
def occupied():
 out=set();n=0
 for rows in segments:
  for a,b in zip(rows,rows[1:]):
   assert max(abs(u-v) for u,v in zip(a[:3],b[:3]))<=7
   rr=[range(math.floor(min(a[i],b[i])-(.70,0,.70)[i]-origin[i]),math.floor(max(a[i],b[i])+(.70,2,.70)[i]-origin[i])+1) for i in range(3)]
   out.update((x,y,z) for x in rr[0] for y in rr[1] for z in rr[2]);n+=1
 return out,n
swept,n=occupied()
def typed(doc):
 pal=doc['palette']
 return {tuple(e['pos']):(pal[e['state']],e.get('nbt')) for e in doc['blocks']}
def nat(state):
 return (state[0][0],dict(state[0][1]),state[1])
def name(v):return v[0]['Name'].split(':',1)[1]
def paths(blocks,thermal):
 def cell(q):
  x,y,z=q
  if not(0<=x<31 and 0<=z<29 and 0<=y<51):return 'barrier'
  return name(blocks[q]) if q in blocks else 'water' if 31<=y<=47 else 'stone'
 pairs=list(zip(POS,POS[1:]))+[(POS[2],(13,26,7)),(POS[4],(26,6,14))]
 if thermal:pairs.append(((26,6,14),(26,6,23)))
 moves=[]
 for a,b in pairs:
  for x,y in ((a,b),(b,a)):
   seen={x};queue=deque([(x,0)]);done=None
   while queue:
    h,steps=queue.popleft()
    if h==y:done=steps;break
    for d in DIR:
     k=tuple(u+v for u,v in zip(h,d))
     if k not in seen and cell(k) in SWIM:
      seen.add(k);queue.append((k,steps+1))
   assert done is not None,(x,y);moves.append(done)
 return moves
manifest={}; all_fixture=[]
for thermal,base in ((False,'trench'),(True,'thermal')):
 active=base+'_living'; key='abyss/'+active
 a=old['generate'](thermal,True);b=new['generate'](thermal,True)
 assert old['generate'](thermal,False).blocks==new['generate'](thermal,False).blocks
 assert a.entities==b.entities
 stems=new['KELP_THERMAL' if thermal else 'KELP_SHELF']
 changed={(x,i,z) for x,y,z,h in stems for i in range(y,y+h)}
 assert changed and changed.isdisjoint(swept)
 assert set(a.blocks)==set(b.blocks) and {p for p in a.blocks if a.blocks[p]!=b.blocks[p]}==changed
 b.write(active)
 q=out/f'structures/abyss/{active}.nbt'
 vein=STONES['abyss/{}_living',('trench','thermal')]
 assert stonework(q,*vein,False)==6
 raw=gzip.decompress(q.read_bytes()); after=overlay(raw,key,SITES[key]);q.write_bytes(gzip.compress(after,compresslevel=9,mtime=0))
 cur=root/f'structures/abyss/{active}.nbt'
 A=nbt_lite(gzip.decompress(cur.read_bytes()));B=nbt_lite(after)
 assert A['DataVersion']==B['DataVersion']==3465 and A['size']==B['size']==[31,53,29] and A['entities']==B['entities']
 a0,b0=typed(A),typed(B)
 assert a0.keys()==b0.keys()
 diff={p for p in a0 if a0[p]!=b0[p]};assert diff==changed,(base,diff^changed)
 assert all(a0[p]==({'Name':'minecraft:water'},None) for p in changed)
 assert all(({'Name':typ,**({'Properties':pr} if pr else {})},be)==b0[p] for p in changed for typ,pr,be in (nat(b.blocks[p]),))
 assert {p:v for p,v in a0.items() if v[1] is not None}=={p:v for p,v in b0.items() if v[1] is not None}
 p=(15,23,7);assert a0[p]==b0[p] and a0[p][0]['Name']=='minecraft:suspicious_sand' and a0[p][1]['LootTable']=='riftstrata:archaeology/wreck'
 lights={p for p,v in a0.items() if name(v) in ('sea_lantern','shroomlight')};assert lights.isdisjoint(changed)
 relic={p for p,(mat,nbt) in a.blocks.items() if mat[0] in ('minecraft:bone_block','minecraft:calcite')};assert len(relic)>=50 and relic.isdisjoint(changed)
 for cx,by,cz in new['BELLS']:
  width=3 if cx!=26 else 4
  assert all(not(abs(x-cx)<=width and abs(z-cz)<=width and by<=y<=by+5) for x,y,z in changed)
 routes=paths(a0,thermal);assert routes==paths(b0,thermal)
 for x,y,z,h in stems:
  assert b0[(x,y+h,z)]==({'Name':'minecraft:water'},None)
  for yy in range(y,y+h):
   below=b0[(x,yy-1,z)][0]['Name'];cur0=b0[x,yy,z][0]
   all_fixture.append((below,cur0['Name'],int(cur0.get('Properties',{}).get('age',0)),1 if yy==y+h-1 else 0))
  ghash=lambda x:hashlib.sha256(x.read_bytes()).hexdigest()
 manifest[base]={'changed_water_to_native_kelp':len(diff),'roots_added':len(stems),'max_height':max(x[3] for x in stems),'stems':stems,'before':ghash(cur),'after':ghash(q),'trace_swept_segments':n,'trace_overlap':0,'identical_bell_and_branch_lengths':routes,'lights_preserved':len(lights),'relic_preserved':len(relic),'block_entities_preserved':len([p for p,v in a0.items() if v[1] is not None]),'archaeology':[15,23,7],'stonework_veins_preserved':6,'scope':'NBT and archived-route geometry, not a new game execution'}
print(json.dumps(manifest,indent=2))
(D/'manifest.json').write_text(json.dumps(manifest,indent=2)+'\n')
(D/'test'/'kelp-cells.txt').write_text(''.join(' '.join(map(str,z))+'\n' for z in all_fixture))
