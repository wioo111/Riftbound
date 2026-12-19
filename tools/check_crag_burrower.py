"""Validate the resource contract without claiming Forge or survival coverage."""
import json
import math
from pathlib import Path
from PIL import Image

R = Path(__file__).resolve().parents[1]
A = R / 'src/main/resources/assets/riftbound'
D = R / 'src/main/resources/data/riftbound'
S = R / 'src/main/java/dev/riftbound/world/underground/CragBurrower.java'
def load(path):
    return json.loads(path.read_bytes())

geo = load(A / 'geo/crag_burrower.geo.json')['minecraft:geometry'][0]
assert geo['description']['identifier'] == 'geometry.crag_burrower'
bones = geo['bones']
names = [b['name'] for b in bones]
assert len(names) == len(set(names)) >= 10 and names[0] == 'root'
assert all(b['parent'] in names[:i] for i,b in enumerate(bones) if i > 0)
im = Image.open(A / 'textures/entity/crag_burrower.png').convert('RGBA')
assert im.size == (geo['description']['texture_width'], geo['description']['texture_height'])
rects = []
for cube in (c for b in bones for c in b['cubes']):
    x,y = cube['uv']
    w,h,d = cube['size']
    r=(x,y,x+2*(w+d),y+h+d)
    assert w>0 and h>0 and d>0 and 0<=r[0]<r[2]<=im.width and 0<=r[1]<r[3]<=im.height
    assert not any(r[0]<t[2] and r[2]>t[0] and r[1]<t[3] and r[3]>t[1] for t in rects)
    assert im.getpixel((x+d,y+d))[3] > 0
    rects.append(r)
assert len(rects) >= 35
clips = load(A / 'animations/crag_burrower.animation.json')['animations']
expected = {'idle':32,'move':12,'warning':12,'dash':5,'recover':18,'hurt':8,'death':20}
assert set(clips) == {'burrower.'+key for key in expected}
for key,duration in expected.items():
    a = clips['burrower.'+key]
    seconds = duration/20
    assert math.isclose(a['animation_length'],seconds)
    assert all(b in names for b in a['bones'])
    assert all(0 <= float(t) <= seconds for b in a['bones'].values() for ch in b.values() for t in ch)
m = load(D / 'forge/biome_modifier/crag_burrower.json')
assert m['type']=='forge:add_spawns' and m['biomes']=='riftbound:corruption'
assert (D / 'worldgen/biome/corruption.json').exists()
assert m['spawners']['minCount'] == m['spawners']['maxCount'] == 1
loot = load(D / 'loot_tables/entities/crag_burrower.json')['pools'][0]
assert loot['conditions'] == [{'condition':'minecraft:killed_by_player'}]
assert loot['entries'][0]['name'] == 'minecraft:flint'
src = S.read_text()
assert 'WARNING_TICKS = 12, DASH_TICKS = 5, RECOVERY_TICKS = 18' in src
assert 'world.hasChunksAt(min, max) || !world.noCollision' in src
assert 'getSensing().hasLineOfSight(player)' in src and 'hit = true' in src
print(f'PASS: {len(names)} bones, {len(rects)} nonoverlapping boxes, 7 aligned clips, spawn and loot contracts')
