"""Geometry, support, and stable ownership checks for the native ancient lookout."""
import gzip, hashlib, json, sys
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'tools/fixtures/far_rift_life'))
from collect_saved_population import nbt_lite
base=ROOT/'src/main/resources/data/riftstrata'
d=nbt_lite(gzip.decompress((base/'structures/ancient/watchtower.nbt').read_bytes()))
assert d['size']==[7,13,7] and d['DataVersion']==3465
block={tuple(x['pos']):d['palette'][x['state']] for x in d['blocks']}
def name(x,y,z):return block[x,y,z]['Name']
assert len(block)==7*13*7 and not d['entities']
assert all(name(x,0,z)=='minecraft:cobbled_deepslate' for x in range(7) for z in range(7))
for z in (0,6):
 for x in (2,3):
  assert name(x,2,z)==name(x,3,z)=='minecraft:air'
  assert name(x,1,z) in ('minecraft:yellow_wool','minecraft:cut_copper')
for y in range(2,11):
 assert name(1,y,3)=='minecraft:ladder' and block[1,y,3]['Properties']['facing']=='east'
 assert name(0,y,3) in ('minecraft:cobbled_deepslate','minecraft:deepslate_tiles')
assert name(2,9,3)=='minecraft:deepslate_tiles' and name(2,10,3)==name(2,11,3)=='minecraft:air'
assert all(name(x,12,z)=='minecraft:ochre_froglight' for x,z in ((0,0),(0,6),(6,0),(6,6)))
barrels=[b for b in d['blocks'] if d['palette'][b['state']]['Name']=='minecraft:barrel']
assert len(barrels)==1 and barrels[0]['nbt']['LootTable']=='riftstrata:chests/ancient/archive'
signs=[q for q in d['blocks'] if d['palette'][q['state']]['Name']=='minecraft:spruce_sign']
assert len(signs)==2
keys=set()
for sign in signs:
 for line in sign['nbt']['front_text']['messages']:
  k=json.loads(line)['translate']
  assert k.startswith('riftstrata.wayfinding.sign.watchtower_')
  keys.add(k)
assert len(keys)==8
for lang in ('zh_cn','en_us'):
 langmap=json.loads((ROOT/'src/main/resources/assets/riftstrata/lang'/f'{lang}.json').read_text())
 for key in keys:assert 0<len(langmap[key])<=16
source=json.loads((ROOT/'tools/contextual_copy.json').read_text())
assert keys<=source.keys()

struct=json.loads((base/'worldgen/structure/ancient_watchtower.json').read_text());assert struct['type']=='riftstrata:ancient_watchtower' and struct['terrain_adaptation']=='none'
sets=json.loads((base/'worldgen/structure_set/ancient_watchtowers.json').read_text());assert sets['placement']['exclusion_zone']=={'other_set':'minecraft:ancient_cities','chunk_count':8}
assert hashlib.sha256((base/'structures/ancient/waystation_living_railway.nbt').read_bytes()).hexdigest()=='030ec21ae2da2361605c4e731a01f90d29f76025c427f2f979f189af84ab192b'
print('Watchtower: original template byte guard, actual NBT footprint, opposing entries, ladder support, safe deck, copied loot and native structure configuration PASS')
