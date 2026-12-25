#!/usr/bin/env python3
"""Static exact packed chest/reward and existing-use contract; no native loot rolls."""
from pathlib import Path
from collections import Counter
import gzip,importlib,json,sys
R=Path(__file__).resolve().parents[1];D=R/'src/main/resources/data/riftstrata'
sys.path.insert(0,str(R/'tools'));sys.path.insert(0,str(R/'tools/world'))
from check_abyss import nbt_lite
def table(name):
 return json.loads((D/'loot_tables/chests/wilderness'/f'{name}.json').read_text())
def bounds(t):
 out={}
 for pool in t['pools']:
  assert pool['rolls']==1 and len(pool['entries'])==1 and not pool.get('conditions')
  e=pool['entries'][0];assert e['type']=='minecraft:item' and not e.get('conditions')
  fs=e.get('functions',[]);assert len(fs)<=1
  if fs:assert fs[0]['function']=='minecraft:set_count'
  k=fs[0]['count']if fs else 1
  assert e['name']not in out
  out[e['name']]=(k,k)if isinstance(k,int)else(k['min'],k['max'])
 return out
spec=[
 ('generate_realm_mining_network','reshape_mine_', 'reshape/mine'),
 ('generate_realm_royal_court','reshape_court_', 'reshape/royal_court'),
 ('generate_far_rift_realm','far_rift_realm_', 'far_rift/realm')]
actual={}
for module,prefix,root in spec:
 expected=importlib.import_module(module).TABLES
 counts=Counter()
 for p in sorted((D/'structures'/root).glob('*.nbt')):
  n=nbt_lite(gzip.decompress(p.read_bytes()))
  for b in n['blocks']:
   be=b.get('nbt',{});loot=be.get('LootTable','')
   if not loot.startswith('riftstrata:chests/wilderness/'+prefix):continue
   k=loot.rsplit('/',1)[1]
   assert be.get('id')=='minecraft:barrel' and 'Items' not in be and k in {prefix+x for x in expected}
   counts[k]+=1
 for k,v in expected.items():
  name=prefix+k;assert table(name)==v and counts[name]>0,(name,counts)
  actual[name]=dict(caches=counts[name],guaranteed=bounds(v))
assert actual['reshape_mine_deep']['caches']==1
assert actual['reshape_court_armory']['caches']==3
assert actual['far_rift_realm_garden']['caches']==1
deep=actual['reshape_mine_deep']['guaranteed']
recipe=json.loads((D/'recipes/mana_crystal.json').read_text())
assert recipe['result']['item']=='riftstrata:mana_crystal'
need=Counter(i['item']for i in recipe['ingredients'])
assert need=={'riftstrata:fallen_star':3,'minecraft:amethyst_shard':1,'minecraft:lapis_lazuli':1}
assert all(deep[item][0]>=count for item,count in need.items())
java=R/'src/main/java/dev/riftstrata'
def source(name):return (java/name).read_text()
assert 'ITEMS.register("mana_crystal"' in source('progression/ProgressionContent.java')
assert 'item("armor_piercing_arrow", () -> new WildWeaponItems.Ammunition(WildArrow.Kind.PIERCING))' in source('world/wildweapons/WildWeapons.java')
w=source('world/wildweapons/WildWeaponItems.java')
assert 'extends ArrowItem' in w and 'new WildArrow(level, owner, kind)' in w and 'isInfinite(ItemStack stack, ItemStack bow, Player player) { return false; }' in w
assert 'special.kind() == WildArrow.Kind.PIERCING && !guardExposed(target)' in source('world/wildweapons/WildWeaponCombat.java')
assert actual['reshape_court_armory']['guaranteed']['riftstrata:armor_piercing_arrow']==(2,2)
f=source('world/crafts/CraftFoods.java')
assert 'add("star_apple",food(4,.5f),null,Benefit.MANA,64)' in f
assert 'PlayerProgression.restoreMana(player,12)' in f and '!player.hasEffect(sickness)' in f
assert actual['far_rift_realm_garden']['guaranteed']['riftstrata:star_apple']==(1,1)
print(json.dumps(dict(scope='static source+packed actual authored unopened barrel table refs and existing registered item/recipe/use; not native gameplay',tables=len(actual),containers=sum(v['caches']for v in actual.values()),targets={k:actual[k] for k in ('reshape_mine_deep','reshape_court_armory','far_rift_realm_garden')}),indent=2))
