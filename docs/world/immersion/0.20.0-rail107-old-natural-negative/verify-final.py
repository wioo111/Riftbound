"""Independent read-only post-runtime #107 original old-station physical proof. No launch or world changes."""
from pathlib import Path
import sys,hashlib,json,gzip,re,fcntl
D=Path(__file__).resolve().parent;W=Path('/workspace/scratch/8b668d397669')
sys.path.insert(0,str(W/'qa-repo/tools/fixtures/far_rift_life'))
from collect_saved_population import read_chunk,palette,nbt_lite
sys.path.insert(0,str(W/'qa-repo/tools/authoring'))
from verify_save_registry import registry_maps,mod_blocks,convert_key
def H(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def tree(w):return {f.relative_to(w).as_posix():H(f) for f in sorted(w.rglob('*')) if f.is_file() and f.name!='session.lock'}
def sealed(d,raw=None,expected_dims=None):
 rec=json.loads((d/'terminal.json').read_text());w=d/'RailOld107Synthetic'
 assert rec['world_after']==tree(w) and rec['raw_sha']==H(d/'native.log') and (raw is None or raw==rec['raw_sha'])
 assert rec['exit']==0 and rec['eof'] and rec['source_untouched'] and (expected_dims is None or rec['dimensions']==expected_dims)
 return rec,w
def nbt(p):return nbt_lite(gzip.decompress(p.read_bytes()))
r1,w1=sealed(Path('/tmp/rift107-old-natural/old'),'653b451523096b5010c0c50a725421a3baba6b1b13efbaf100c028485e150813',3)
r2,w2=sealed(Path('/tmp/rift107-old-natural-r2/old'),'bb5489ac453ef9d079689ae31169af4e4b3bcaa9aa11795cd52927d26dab7bcb',3)
old,r3=sealed(D/'old','8e32cd760630664775a2f3f0fd21a0005adcb022c64d4411bdce6a1f671f1b49',3)
current,w=sealed(D/'current')
assert current['package']=='afefe4e0d21e3dfabdf6c1e855fcfde97cfc5d3a87251ad2046fcccdf7464af0'
assert not r1['passed'] and not r2['passed'] and old['passed']
assert H(D/'old/terminal.json')=='cf4244dc384176c44d14c500c783e44672032eda6d47087bb6560570b415c89f'
assert H(D/'old/independent-cold.json')=='73bc31be102036f706782928c26562477b410aa6c8aada03c2b015c6956b9f35'
assert H(D/'current/offline-conversion.json')=='c8222f65014f9359d6daf6e07104a65563cf9a8569c603568154f562756d9c31'
assert H(D/'current/input.json')=='2219e89249f016bc130a3a4bffa5f605058d94e22dd13b2070168a241ee21085'
stage=json.loads((D/'current/input.json').read_text());conv=json.loads((D/'current/offline-conversion.json').read_text());assert stage['source']==tree(r3) and conv['source_untouched'] and conv['old']==conv['converted']
marks=current['markers']
checks=[('same fresh actor',lambda x:'RAIL107_ADMISSION convertedOldSameActor' in x),('true native old root',lambda x:'RAIL107_READY native old start=' in x and 'namespace=riftstrata realEntityTick=true' in x),('actual native press',lambda x:'RAIL107_PRESS case=old_exact_marker_ordinary_button' in x and 'powered=true' in x),('next tick zero',lambda x:'RAIL107_NEXT case=old_exact_marker_ordinary_button' in x and 'count=0 sparks=0' in x),('native repeat/release',lambda x:'RAIL107_CASE_PASS old_exact_marker_ordinary_button count=0' in x and 'repeatNoDuplicate=true' in x),('native terminal',lambda x:'RAIL107_OLD_CURRENT_PASS ' in x and 'actualButtonPressedReleased=true zeroCue=true nativeNoForce=true' in x)]
native={k:sum(f(x) for x in marks) for k,f in checks}
assert all(v==1 for v in native.values()),native
assert not any('RAIL107_BUTTON_SOUND' in x or 'RAIL107_BUTTON_SPARK' in x or 'RAIL107_PLACEMENT_SOUND' in x or 'RAIL107_HOLD' in x for x in marks)
raw=(D/'current/native.log').read_text();dims=sorted(set(re.findall(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",raw)))
def rename(o):
 if isinstance(o,str):return o.replace('riftbound:','riftstrata:')
 if isinstance(o,list):return [rename(v) for v in o]
 if isinstance(o,dict):return {rename(k):rename(v) for k,v in o.items()}
 return o
def sample(w,ns):
 c=read_chunk(w/'region',0,191);assert c['Status']=='minecraft:full';start=c['structures']['starts'][ns+':ancient_waystation']
 def block(x,y,z):
  q=next(a for a in c['sections'] if a['Y']==y//16)
  return palette(q['block_states'],(y%16)*256+(z%16)*16+x%16,4)
 pts=[(2,98,3064),(2,99,3064),(2,100,3064),(3,98,3065)]
 vals={str(p):block(*p) for p in pts}
 assert vals==conv['converted']['states']
 p=nbt(w/'playerdata/c1bb63c9-42eb-45cc-8a3e-41670aaea109.dat')
 assert p['UUID']==conv['old']['player']['UUID'] and p['Health']>=9 and p['Inventory']==[] and p['playerGameType']==0 and p['Dimension']=='minecraft:overworld'
 assert all(abs(a-b)<.06 for a,b in zip(p['Pos'],[3.5,99,3065.5]))
 for dim in ('','DIM-1','DIM1','dimensions/riftstrata/far_rift'):
  q=w/dim/'data/chunks.dat';assert not q.exists() or not nbt(q)['data'].get('Forced',[])
 return start['Children'],vals,{k:p[k] for k in ('UUID','Pos','Health','Inventory','playerGameType')}
with (w/'session.lock').open('rb') as lock:
 fcntl.lockf(lock,fcntl.LOCK_SH|fcntl.LOCK_NB)
 a,tiles,actor=sample(r3,'riftbound');b,other,newactor=sample(w,'riftstrata')
 assert rename(a)==b and tiles==other
 oldactor='playerdata/c1bb63c9-42eb-45cc-8a3e-41670aaea108.dat'
 assert H(w1/oldactor)==H(r3/oldactor)=='4c76bfce28e287b4a5cb3a2c846d3ba38ecbe2b46e1cd70b20b65345c2b69590'
 assert H(w/oldactor)==stage['staged'][oldactor]
 before=registry_maps(r3);after=registry_maps(w)
 missing=[];shifted=[]
 for reg,vals in before.items():
  for k,v in vals.items():
   new=convert_key(k,'riftbound')
   if new not in after.get(reg,{}):missing.append([reg,new])
   elif after[reg][new]!=v:shifted.append([reg,new,v,after[reg][new]])
 known={convert_key(k,'riftbound'):v for k,v in mod_blocks(r3,'riftbound').items()}
 actual=mod_blocks(w,'riftstrata')
 lost={k:sorted(v-actual.get(k,set())) for k,v in known.items() if v-actual.get(k,set())}
 # Keep native gameplay and cross-version registry/four-dimension claims explicitly separable.
 proof=dict(native_old_button_PASS=True,actual_no_force=True,native_markers=native,actual_four_dimensions=len(dims)==4,dimensions=dims,
  native_raw=current['raw_sha'],old_original_root_and_children_exact_typed=True,old_actor_file_unchanged_in_old_and_current=True,new_same_actor= newactor,old_button_and_floor=tiles,
  registry=dict(old_count=sum(map(len,before.values())),missing=missing,numeric_shifts=shifted,original_mod_block_positions=sum(map(len,known.values())),lost_mod_block_positions=lost),
  all_legacy_compatibility_gates=not missing and not shifted and not lost and len(dims)==4,source_old_R1_R2_R3_preserved=True)
 print(json.dumps(proof,indent=2));raise SystemExit(0 if proof['all_legacy_compatibility_gates'] else 2)
