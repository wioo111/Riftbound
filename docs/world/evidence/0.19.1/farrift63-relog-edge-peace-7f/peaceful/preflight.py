import json,hashlib,gzip,sys,math
from pathlib import Path
D=Path(__file__).resolve().parent; W=D.parent;R=W.parent
sys.path[:0]=[str(W),str(R/'qa-repo/tools/fixtures/far_rift_life')]
import pins
from collect_saved_population import Terrain,read_chunk,normal_uuid,nbt_lite,DIMENSION,AIR,digest
DONOR=W/'clean-r2/ordinary-7f941a-seed12001/Whale63Synthetic'
ACTOR='f6331200-1000-4000-8000-000000000001'
WHALE='3096f679-9546-4241-9a64-23dec3228986'
SENTINEL='6536121e-4732-469c-b762-4fd43736a1e3'
ROUTE=[(331,68,-11),(330,68,-11),(329,67,-11),(329,68,-10),(328,68,-10),(328,69,-9),(327,70,-9),(326,71,-9),(325,72,-9),(324,73,-9),(323,74,-9),(322,74,-9),(321,75,-9),(320,76,-9),(319,76,-9),(318,77,-9)]
def tree(path):
 rows=[(str(f.relative_to(path)),digest(f)) for f in sorted(path.rglob('*')) if f.is_file() and f.name!='session.lock']
 return len(rows),hashlib.sha256(json.dumps(rows).encode()).hexdigest()
def nbt(p):return nbt_lite(gzip.decompress(p.read_bytes()))
def conditions(world):
 level=nbt(world/'level.dat')['Data'];f=world/DIMENSION/'data/chunks.dat';force=nbt(f)['data']['Forced'] if f.is_file() else []
 return [level['WorldGenSettings']['seed'],level['GameRules']['doDaylightCycle'],level['GameRules']['doMobSpawning'],force]
def entities(world,lo=range(18,26),lz=range(-6,4)):
 for x in lo:
  for z in lz:
   c=read_chunk(world/DIMENSION/'entities',x,z)
   for e in (c or {}).get('Entities',[]):yield normal_uuid(e),e
def anchor(v):
 def signed(n,b):return n-(1<<b) if n>>(b-1) else n
 return [signed(v>>38&0x3ffffff,26),signed(v&4095,12),signed(v>>12&0x3ffffff,26)]
def pre():
 pin=pins.select('7f')
 assert conditions(DONOR)==[12001,'true','true',[]]
 receipt=json.loads((DONOR.parent/'receipt.json').read_text())
 assert receipt['classification']=='PASS-observed-ordinary-whale' and receipt['java_exit']==0 and receipt['all_dimensions_saved']
 assert digest(DONOR.parent/'raw.log')==receipt['raw_sha']
 actor=nbt(DONOR/'playerdata'/f'{ACTOR}.dat')
 assert actor['playerGameType']==0 and actor['Dimension']=='riftstrata:far_rift' and actor['Health']==20
 mob=dict(entities(DONOR));w,s=mob[WHALE],mob[SENTINEL]
 assert (w['id'],w['Health'],anchor(w['CruiseAnchor']))==('riftstrata:floating_whale',24.0,[371,73,-14])
 assert (s['id'],s['Health'],anchor(s['PatrolPost']))==('riftstrata:lost_sentinel',20.0,[331,69,-7])
 cache={}
 def state(x,y,z):
  key=x>>4,z>>4
  if key not in cache:cache[key]=Terrain(read_chunk(DONOR/DIMENSION/'region',*key))
  c=cache[key];assert c.full
  return c.block(x,y,z)
 route=[]
 for x,y,z in ROUTE:
  cells=[state(x,y+i,z) for i in (-1,0,1)]
  assert cells[0] not in AIR|{'minecraft:water','minecraft:lava','waterlogged'} and all(n in AIR for n in cells[1:]),(x,y,z,cells)
  route.append(dict(stand=[x,y,z],cells=cells))
 for a,b in zip(ROUTE,ROUTE[1:]):assert abs(a[0]-b[0])+abs(a[2]-b[2])==1 and abs(a[1]-b[1])<=1
 assert sum((u-v)**2 for u,v in zip(ROUTE[-1],[331,69,-7]))>196
 risks={(331,-2):[state(331,y,-2) for y in range(73)],(329,-13):[state(329,y,-13) for y in range(73)]}
 assert all(n in AIR for vals in risks.values() for n in vals)
 n=state(331,67,-12);assert n not in AIR
 return dict(prod=pin['sha'],mapped=pin['mapped'],mother=str(DONOR.relative_to(R)),tree=tree(DONOR),native_spawn_raw=receipt['raw_sha'],actor=dict(id=ACTOR,pos=actor['Pos'],health=actor['Health'],inventory=actor['Inventory']),
 whale=dict(id=WHALE,pos=w['Pos'],hp=w['Health'],anchor=anchor(w['CruiseAnchor'])),sentinel=dict(id=SENTINEL,pos=s['Pos'],hp=s['Health'],post=anchor(s['PatrolPost']),patrol_phase=s['PatrolPhase']),
 route=route,north_floor=n,void_risks=[list(x) for x in risks],cold_species_count={k:sum(e['id']=='riftstrata:'+k for e in mob.values()) for k in ('star_deer','rock_shell','floating_whale','lost_sentinel','court_guard','rift_hound','void_eel')})
if __name__=='__main__':print(json.dumps(pre(),indent=2))
