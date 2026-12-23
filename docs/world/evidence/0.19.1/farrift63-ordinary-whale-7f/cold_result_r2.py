"""Read the already stopped private save, never launch Java or mutate either save."""
from pathlib import Path
import hashlib,json,math,re,sys
D=Path(__file__).resolve().parent; R=D.parent
sys.path.insert(0,str(R/'qa-repo/tools/fixtures/far_rift_life'))
from collect_saved_population import read_chunk,normal_uuid,DIMENSION,digest
RUN=D/'clean-r2'/'ordinary-7f941a-seed12001'
W=RUN/'Whale63Synthetic'
DONOR=R/'qa-wildlife-20261223/runtime-20261222-183627/Wild275Synthetic'
SITE=(355,79,-36)
def tree(path):
 rows=[(str(f.relative_to(path)),digest(f)) for f in sorted(path.rglob('*')) if f.is_file() and f.name!='session.lock']
 return [len(rows),hashlib.sha256(json.dumps(rows).encode()).hexdigest()]
def main():
 receipt=json.loads((RUN/'receipt.json').read_text());raw=RUN/'raw.log'
 assert receipt['raw_sha']==digest(raw) and receipt['java_exit']==0 and receipt['all_dimensions_saved']
 pre=json.loads((D/'preflight-7f.json').read_text());assert tree(DONOR)==pre['ordinary_donor_tree']
 log=raw.read_text().splitlines();cad=[];births={}
 for l in log:
  c=re.search(r'WHALE63_ORDINARY CADENCE gameTime=(\d+) spawnable=(\d+) globalCategoryCount=(\d+) cap=(\d+) globalBelowCap=(true|false)',l)
  if c:
   k,spawn,n,limit=map(int,c.groups()[:4]);assert k%400==0 and (c[5]=='true')==(n<limit)
   cad.append(dict(tick=k,spawnable_chunks=spawn,creature_count=n,global_cap=limit))
  b=re.search(r'MATCHED_NATIVE_JOIN id=riftstrata:floating_whale reason=NATURAL uuid=([a-f0-9-]{36}) initial=BlockPos\{x=(-?\d+), y=(-?\d+), z=(-?\d+)\}',l)
  if b:births[b[1]]=[int(v) for v in b.groups()[1:]]
 assert len(set(c['tick'] for c in cad))==len(cad)
 if not receipt['classification'].startswith('HOLD'):assert len(cad)==12
 xs,zs=SITE[0]>>4,SITE[2]>>4
 centers={(xs,zs)}|{(p[0]>>4,p[2]>>4) for p in births.values()}
 scope={(x+i,z+j) for x,z in centers for i in range(-8,9) for j in range(-8,9)}
 found={}
 for x,z in sorted(scope):
  c=read_chunk(W/DIMENSION/'entities',x,z)
  for e in (c or {}).get('Entities',[]):
   if e.get('id')!='riftstrata:floating_whale':continue
   uid=normal_uuid(e);found[uid]={'pos':e.get('Pos'),'anchor_long':e.get('CruiseAnchor'),'health':e.get('Health'),'raw_chunk':[x,z],'newly_observed':uid in births}
 print(json.dumps(dict(classification=receipt['classification'],cadences=cad,births=births,cold_found_in_bounded_chunks=found,cold_chunks_read=len(scope),cold_positive_uuid=sorted(set(found)&set(births)),natural_donor_unchanged=True),indent=2))
if __name__=='__main__':main()
