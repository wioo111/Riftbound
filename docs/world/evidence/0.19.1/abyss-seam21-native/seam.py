import hashlib,json,sys
from pathlib import Path
from preflight_r2 import D,batch as b,UUID
M=D/'breach-r3/AbyssBreach21Synthetic'
ACTOR='443287e13d809f4ef37efc6339d5188c361d0a199a83ca3c6bfa224051df96a6'
P=Path('playerdata')/f'{UUID}.dat'
F='minecraft:full'; L='minecraft:initialize_light'; C='minecraft:carvers'; B='minecraft:biomes'
OLD=((22,-40),(22,-28)); NORTH={(22,-40):F,(22,-41):L,(22,-42):C}; SOUTH={(22,-28):F,(22,-27):L,(22,-26):C,(22,-25):B}
def raw(w,k): return b.read_chunk(w/'region',*k)
def stats(w,ks): return {k:raw(w,k)['Status'] for k in ks}
def block(w,x,y,z): return b.state(b.Terrain(raw(w,(x>>4,z>>4))),x,y,z)
def typed_digest(r,k):
 x,z=(i*16 for i in k); h=hashlib.sha256(); t=b.Terrain(r)
 for y in range(-64,320):
  for dx in range(16):
   for dz in range(16):
    h.update(json.dumps(b.state(t,x+dx,y,z+dz),sort_keys=True,separators=(',',':')).encode()+b'\n')
 return h.hexdigest()
def structure_delta(w,k):
 a=raw(M,k)['structures']; d=raw(w,k)['structures']; sa=a.get('starts',{}); sd=d.get('starts',{})
 ar={name:set(ids) for name,ids in a.get('References',{}).items()}; dr={name:set(ids) for name,ids in d.get('References',{}).items()}
 def signed(v): return v-(1<<32) if v&(1<<31) else v
 def fromlong(v): return (signed(v&0xffffffff),signed((v>>32)&0xffffffff))
 added=[]; removed=[]; valid=True
 for name in sorted(ar.keys()|dr.keys()):
  for v in sorted(ar.get(name,set())-dr.get(name,set())): removed.append((name,fromlong(v)))
  for v in sorted(dr.get(name,set())-ar.get(name,set())):
   q=fromlong(v); r=raw(w,q); st=r.get('structures',{}).get('starts',{}).get(name,{})
   def boxhits(p):
    bb=p.get('BB'); x,z=k[0]*16,k[1]*16
    return bb is not None and len(bb)==6 and bb[0]<=x+15 and bb[3]>=x and bb[2]<=z+15 and bb[5]>=z
   rootbox=st.get('BB'); children=st.get('Children',[])
   boxes=[p['BB'] for p in children if p.get('BB')]
   if rootbox is None and boxes: rootbox=[min(x[i] for x in boxes) if i<3 else max(x[i] for x in boxes) for i in range(6)]
   ok=bool(st and st.get('id') not in (None,'INVALID') and boxhits({'BB':rootbox}));valid=valid and ok
   added.append((name,q,ok))
 return dict(starts_same=sa==sd,removed=removed,added=added,verified=sa==sd and not removed and valid)
def scan():
 rr=D/'breach-r3/receipt.json'
 assert b.sha(rr)=='68fd1001f886e5fbea60bb82f946960d7c968741b7fa63a3d6a232544b0f863d'
 j=json.loads(rr.read_text()); assert j['exit']==0 and not j['hold'] and len(j['dimensions'])==4 and j['old_world_untouched']
 assert b.seed(M)==12001 and not b.force(M) and b.sha(M/P)==ACTOR
 assert stats(M,NORTH)==NORTH and stats(M,SOUTH)==SOUTH
 p=b.nbt(M/P); assert p['Pos']==[349.5,63,-535.5] and p['Air']==300 and p['Health']==20
 assert [(e.get('forge:id'),e['Duration']) for e in p['ActiveEffects']]==[('minecraft:conduit_power',143)]
 assert block(M,360,62,-640)=={'Name':'minecraft:water','Properties':{'level':'0'}}
 return {'north_before':{str(k):v for k,v in NORTH.items()},'south_before':{str(k):v for k,v in SOUTH.items()},'actor_sha':ACTOR}
def cold(w):
 a=b.nbt(M/P);p=b.nbt(w/P)
 ds={str(k):[typed_digest(raw(q,k),k) for q in (M,w)] for k in OLD}
 details={str(k):structure_delta(w,k) for k in OLD}; struct=all(v['verified'] for v in details.values())
 ns=stats(w,NORTH); ss=stats(w,SOUTH)
 water=all(block(w,360,y,z)=={'Name':'minecraft:water','Properties':{'level':'0'}} for z in range(-666,-639) for y in (60,62))
 result=dict(typed_old=ds,old_structures_equal=struct,old_structure_reference_changes=details,real_full_north=all(v==F for v in ns.values()),unvisited_south_unchanged=ss==SOUTH,water_contiguous=water,cold_identity_inventory=a['UUID']==p['UUID'] and a['Inventory']==p['Inventory'],cold_surface=p['Pos']==[349.5,63,-535.5] and p['Air']>=295 and p['Health']==20,cold_forced=b.force(w))
 result['cold_pass']=all((all(d[0]==d[1] for d in ds.values()),struct,result['real_full_north'],result['unvisited_south_unchanged'],water,result['cold_identity_inventory'],result['cold_surface'],not result['cold_forced']))
 return result
if __name__=='__main__': print(json.dumps(scan() if len(sys.argv)==1 else cold(Path(sys.argv[1])),indent=2))
