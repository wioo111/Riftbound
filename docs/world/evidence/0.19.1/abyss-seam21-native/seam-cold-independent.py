import math,json
import seam as s
r=s.D/'abyss-seam-r1';w=r/'AbyssBreach21Synthetic';b=s.b
j=json.loads((r/'receipt.json').read_text()); s.scan(); cur=b.nbt(w/s.P);par=b.nbt(s.M/s.P); ref=par['Pos']; p=cur['Pos']
def valid(p):
 return math.dist(ref,p)<.07 and p[0]==ref[0] and p[2]==ref[2] and s.block(w,math.floor(p[0]),math.floor(p[1]+1.62),math.floor(p[2]))=={'Name':'minecraft:air'}
assert not j['proof']['cold_pass'] and not j['proof']['cold_surface']
assert b.sha(r/'receipt.json')=='9d3e7dbaae3bf2fc1ea87491ef9c8983c0cd2cf6d0da8c2c5431d1dd591dd6d5'
assert b.sha(r/'raw.log')=='c3ea09cb0c48d9f76946b7c64dd45425107207220357722560e1f8ff831c8486'
assert valid(p) and not valid([349.5,62.8,-535.5]) and not valid([349.6,63,-535.5])
assert (cur['Air'],cur['Health'])==(300,20.0) and cur['UUID']==par['UUID'] and cur['Inventory']==par['Inventory']
assert j['exit']==0 and j['events_ok'] and len(j['dimensions'])==4 and j['old_world_untouched'] and not b.force(w)
assert all(j['proof'][k] for k in ['old_structures_equal','real_full_north','unvisited_south_unchanged','water_contiguous','cold_identity_inventory'])
assert all(v[0]==v[1] for v in j['proof']['typed_old'].values())
assert s.stats(w,s.SOUTH)==s.SOUTH and all(v==s.F for v in s.stats(w,s.NORTH).values())
assert s.block(w,349,62,-536)=={'Name':'minecraft:water','Properties':{'level':'0'}}
proof={'result':'PASS under predeclared native <0.07m dry return rule; original strict-float wrapper HOLD retained','raw_sha':b.sha(r/'raw.log'),'strict_original_receipt_sha':b.sha(r/'receipt.json'),'saved_pos':p,'original_pos':ref,'distance':math.dist(p,ref),'tolerance':.07,'eye':s.block(w,349,64,-536),'water_surface_y62':True,'hp':cur['Health'],'air':cur['Air'],'old_north_south_typed_equal':True,'north_completed':True,'unvisited_south_same':True,'forced':b.force(w),'same_uuid_and_inventory':True,'new_runtime':False,'outside_tolerance_negatives_reject':True}
print(json.dumps(proof,sort_keys=True,separators=(',',':')))
