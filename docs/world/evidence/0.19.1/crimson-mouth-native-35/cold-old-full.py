import pathlib,sys,json,gzip,hashlib
r=pathlib.Path(sys.argv[1]); receipt=json.loads((r/'terminal.json').read_bytes())
assert receipt['exit']==0 and receipt['eof'] and not receipt['forced'] and len(receipt['four_saves'])==4 and receipt['source_unchanged'] and receipt['query_clear']
world=r/receipt['settings']['level-name']; sys.argv[1]=str(world)
p=pathlib.Path('close-crafts/rechart-natural/read_map_persistence.py');exec(p.read_text().split("d=root/'data")[0])
x,z=receipt['root']; ch=load('region',x,z); st=ch['structures']['starts']['riftstrata:crimson_nest']
assert ch['Status']=='minecraft:full' and st==receipt['old_start']
f=world/'data/chunks.dat'; forced=NBT(gzip.decompress(f.read_bytes())).root()['data'].get('Forced',[]) if f.is_file() else []
assert not forced
d=NBT(gzip.decompress((world/'level.dat').read_bytes())).root()['Data']
assert d['WorldGenSettings']['seed']==-50119
verify={(x,z) for x,z in ((-14,-31),(-14,-30),(-13,-31),(-13,-30))}
desc={}
for c in verify:
 for source in (world,pathlib.Path(receipt['startup_only_source_sealed'])):
  root=source; ret=load('region',*c)
  assert ret['Status']=='minecraft:full'
  footprint={s['Y']:s['block_states'] for s in ret['sections'] if 'block_states' in s}
  if source==world:desc[c]=footprint
  else:assert footprint==desc[c],c
result=dict(cold_copy_seed=-50119,starts_exact=True,same_full_typed_blocks=len(desc),forced=forced,source_untouched=True,root_live=receipt['root_live'],cap_live=receipt['old_cap_live'],raw=receipt['raw_sha'])
print(json.dumps(result))
raise SystemExit(0 if receipt['root_live'] and receipt['old_cap_live'] else 2)
