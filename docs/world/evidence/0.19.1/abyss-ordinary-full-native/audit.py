import json,sys,collections,gzip,hashlib,re
from pathlib import Path
D=Path('/tmp/rift33-relic');W=Path.cwd()
A=D/'ordinary-native';B=D/'combined/native-joint-fresh'
h=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
for r,want in [(A,'2336a404bd5c6fd5d97b1767bff31d2f26e7068aa0a362edc3b9c0fc8d9c4aac'),(B,'1d0262a7fcd6495b40c523eb20066008523894db542e560baeb38a4dbb06b99a')]:
 t=json.loads((r/'terminal.json').read_bytes())
 assert t['passed'] and t['eof'] and t['exit']==0 and not t['forced'] and t['source_untouched'] and h(r/'native.log')==want==t['raw_sha']
 assert set(t['dimensions'])=={'minecraft:overworld','minecraft:the_nether','minecraft:the_end','riftstrata:far_rift'}
src=W/'close-crafts/rechart-natural/read_map_persistence.py'
sys.argv=[str(src),str(A/'Abyss33Synthetic')]
exec(src.read_text().split("d=root/")[0])
player=root/'playerdata/33000000-0000-4000-8000-000000000001.dat';v=NBT(gzip.decompress(player.read_bytes())).root()
assert v['Pos']==[349.5,63.,-535.5] and v['Air']==300 and v['Health']==20.0 and not v.get('ActiveEffects')
gear={x['id']:x['Count'] for x in v['Inventory'] if x['Slot']>=100}
assert gear=={'minecraft:iron_boots':1,'minecraft:iron_chestplate':1,'minecraft:iron_leggings':1,'minecraft:iron_helmet':1}
expected={'minecraft:cooked_cod':2,'minecraft:iron_ingot':3,'minecraft:prismarine_shard':3,'minecraft:copper_ingot':10,'minecraft:redstone':4,'minecraft:prismarine':1}
held={x['id']:x['Count'] for x in v['Inventory'] if x['Slot']<36}
assert held==expected
boxes={}
for (x,y,z),name in [((358,43,-534),'wreck'),((369,28,-534),'city')]:
 c=load('region',x>>4,z>>4)
 assert c['Status']=='minecraft:full'
 a,=[a for a in c['block_entities'] if (a['x'],a['y'],a['z'])==(x,y,z)]
 assert a['id']=='minecraft:chest' and a['Items']==[] and 'LootTable' not in a
 boxes[name]=[x,y,z]
data=root/'data/chunks.dat'
assert not data.exists() or not NBT(gzip.decompress(data.read_bytes())).root()['data']['Forced']
text=(A/'native.log').read_text(); legs=[tuple(map(int,m)) for m in re.findall(r'LEG_METRICS eachTickMinAir=(\d+) elapsed=(\d+) totalWetTicks=(\d+)',text)]
assert len(legs)==12 and min(x[0] for x in legs)==122 and legs[-1][2]==1328
report=dict(production='d1955943804f2461ccd581ee76e70ba6b21b3ecf117b09254414c41569f514a0',raw=h(A/'native.log'),player_save=h(player),actual_saved_position=v['Pos'],health=v['Health'],air=v['Air'],active_effects=[],gear=gear,real_recovered_items=held,chests_seen_empty_without_loot_table=boxes,leg_metrics=[dict(min_air=a,elapsed_ticks=b,cumulative_water_ticks=c) for a,b,c in legs],first_elapsed_includes_donor_readiness=True,no_forced_chunks=True,scope='actual server controlled player, no GUI/relog/healing/temporary navigation effects; same surface return native seed12001')
print(json.dumps(report,indent=2))
