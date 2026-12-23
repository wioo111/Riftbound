from pathlib import Path
import uuid
make=Path('close-crafts/rechart-natural/read_map_persistence.py')
exec(make.read_text().split("d=root/'data")[0])
D=Path('/tmp/rift35-corruption');E=D/'evidence-corruption35'
boss='86011d50-02c3-4fd4-9c57-ec0aa1703563';actor='35000000-0000-4000-8000-000000000036'
uuid_str=lambda a:str(uuid.UUID(bytes=struct.pack('>iiii',*a)))
summary={}
for name,r in (('approach','native-a895'),('traverse','resume/native'),('settle','resume/final-settle/native')):
 root=D/r/'CorruptionSeal35Synthetic';a=E/name
 term=json.loads((a/'terminal.json').read_bytes());assert (a/'native.log').read_bytes()==(root.parent/'native.log').read_bytes()
 assert sha(a/'native.log')==term['raw_sha'] and sha(a/'CorruptionSeal35-PRIVATE.jar')==term['observer']
 assert term['exit']==0 and term['eof'] and not term['forced'] and len(term['dimensions'])==4 and term['source_untouched']
 player=root/'playerdata'/f'{actor}.dat';ledger=root/'data/riftstrata_corruption_seal.dat'
 assert sha(player)==sha(a/'synthetic-actor.dat') and sha(ledger)==sha(a/'seal-ledger.dat')
 p=NBT(gzip.decompress(player.read_bytes())).root();l=NBT(gzip.decompress(ledger.read_bytes())).root()['data'];assert uuid_str(l['Active'])==boss
 assert uuid_str(p['UUID'])==actor and p['Health']==20 and all(i['Slot']>=100 for i in p['Inventory'])
 assert term['passed']==bool(name=='settle')
 assert not list((root/'data').glob('*chunks*.dat'))
 roots=[]
 for z in (-33,-32,-31):
  for x in (-21,-20,-19):
   try: els=load('entities',x,z)['Entities']
   except (FileNotFoundError,AssertionError):continue
   roots.extend((e,x,z) for e in els if e['id']=='riftstrata:eater_of_worlds')
 assert len(roots)==1 and uuid_str(roots[0][0]['UUID'])==boss
 e,x,z=roots[0];chain=e['Chain'];assert e['Health']==12 and sorted(t['Slot'] for t in chain)==list(range(67)) and all(t['HP']==6 for t in chain)
 seal_q=(-307,79,-511);sx,sy,sz=seal_q;c=load('region',sx>>4,sz>>4);assert c['Status']=='minecraft:full'
 states=next(t['block_states'] for t in c['sections'] if t['Y']==sy>>4);pal=states['palette'];bits=max(4,(len(pal)-1).bit_length());n=64//bits;i=(sy%16)*256+(sz%16)*16+sx%16
 seal=pal[(states['data'][i//n]>>(bits*(i%n)))&((1<<bits)-1)] if 'data' in states else pal[0]
 assert seal['Name']=='riftstrata:corruption_seal' and seal['Properties']['spent']=='true'
 summary[name]={'terminal_sha':sha(a/'terminal.json'),'raw_sha':term['raw_sha'],'strict_pass':term['passed'],'observer':term['observer'],'four_dimensions':term['dimensions'],
  'cold_player':{'uuid':actor,'xyz':p['Pos'],'health':p['Health'],'on_ground':bool(p['OnGround']),'inventory_only_armor':True,'sha':sha(player)},
  'cold_seal':{'xyz':seal_q,'state':seal,'ledger_sha':sha(ledger),'active':uuid_str(l['Active'])},
  'cold_boss':{'uuid':boss,'xyz':e['Pos'],'health':e['Health'],'uniq_chain_slots':len(chain),'same_health_each_slot':6,'region':f'r.{x>>5}.{z>>5}.mca','region_sha':sha(root/'entities'/f'r.{x>>5}.{z>>5}.mca')},
  'forced_entries':0}
assert summary['settle']['cold_player']['on_ground'] and not summary['traverse']['cold_player']['on_ground']
assert all(abs(a-b)<.000001 for a,b in zip(summary['settle']['cold_player']['xyz'],summary['traverse']['cold_player']['xyz']))
print(json.dumps({'production':term['prod'],'seed':948123,'arms':summary,'scope':'Synthetic native actor; one cold continuity across three JVMs; no new item, second Boss, terrain alteration or fight. Seal at y79 is not a cave biome crossing.'},indent=2))
