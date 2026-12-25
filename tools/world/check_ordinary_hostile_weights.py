#!/usr/bin/env python3
"""Static spawn-table contract; does not establish actual encounter density."""
from pathlib import Path
import json, re
r=Path(__file__).resolve().parents[2]
s=(r/'src/main/java/dev/riftstrata/world/landforms/OrdinaryHostileWeights.java').read_text()
types=set(re.findall(r't==EntityType\.([A-Z_]+)',s))
assert types=={'ZOMBIE','SKELETON','SPIDER','CREEPER'},types
assert 'Phase.AFTER_EVERYTHING' in s and 'MobCategory.MONSTER' in s and 'row.minCount,row.maxCount' in s
assert '3L*weight+5' in s and 'weight==0?0' in s
for w in (0,1,2,3,4,5,10,20,50,75,100,150,2147483647):
    n=0 if not w else max(1,(3*w+5)//10)
    assert 0<=n<=w and (w<4 or abs(n-.3*w)<=.5)
mods=r/'src/main/resources/data/riftstrata/forge/biome_modifier'
assert json.loads((mods/'ordinary_hostile_weights.json').read_text())=={'type':'riftstrata:ordinary_hostile_weights'}
a=json.loads((mods/'ordinary_cave_shrieker.json').read_text())
b=json.loads((mods/'long_night_shriek_wraith.json').read_text())
tag=json.loads((r/'src/main/resources/data/riftstrata/tags/worldgen/biome/long_night_wraith_surface.json').read_text())
assert not set(tag['values'])&set(b['biomes'])
assert a['spawners']['type']==b['spawners']['type']=='riftstrata:shriek_wraith'
assert a['spawners']['minCount']==a['spawners']['maxCount']==1
print('PASS exact four vanilla identities, native group settings, rounding and non-overlapping cave rows; runtime density not established')
