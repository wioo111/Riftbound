"""Validate the Corrosion Wing contract without claiming Forge or survival coverage."""
import json
import math
from pathlib import Path
from PIL import Image

R = Path(__file__).resolve().parents[1]
A = R / 'src/main/resources/assets/riftbound'
D = R / 'src/main/resources/data/riftbound'
S = R / 'src/main/java/dev/riftbound/world/underground/CorrosionWing.java'
def load(path):
    return json.loads(path.read_bytes())

geo = load(A / 'geo/corrosion_wing.geo.json')['minecraft:geometry'][0]
assert geo['description']['identifier'] == 'geometry.corrosion_wing'
bones = geo['bones']
names = [b['name'] for b in bones]
assert len(names) == len(set(names)) == 8 and names[0] == 'spindle'
assert all(b['parent'] in names[:i] for i,b in enumerate(bones) if i > 0)
im = Image.open(A / 'textures/entity/corrosion_wing.png').convert('RGBA')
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
assert len(rects) >= 23
clips = load(A / 'animations/corrosion_wing.animation.json')['animations']
expected = {'fly':12,'warn_left':12,'warn_right':12,'dive_left':8,'dive_right':8,'recover':18,'hurt':8,'death':20}
assert set(clips) == {'corrosion_wing.'+key for key in expected}
for key,duration in expected.items():
    a = clips['corrosion_wing.'+key]
    seconds = duration/20
    assert math.isclose(a['animation_length'],seconds)
    assert all(b in names for b in a['bones'])
    assert all(0 <= float(t) <= seconds for b in a['bones'].values() for ch in b.values() for t in ch)
m = load(D / 'forge/biome_modifier/corrosion_wing.json')
assert m['type']=='forge:add_spawns' and m['biomes']=='riftbound:corruption'
assert (D / 'worldgen/biome/corruption.json').exists()
assert m['spawners']['minCount'] == m['spawners']['maxCount'] == 1
assert load(D / 'loot_tables/entities/corrosion_wing.json')['pools'] == []
src = S.read_text()
assert 'WINDUP_TICKS=12, DIVE_TICKS=8, RECOVERY_TICKS=18' in src
assert 'd.normalize().scale(.59)' in src and 'if (!moveChecked(locked)) { recover(); break; }' in src
assert 'RayFlight.clear(this, d)' in src and 'RayFlight.strike' in src
assert clips['corrosion_wing.warn_left']['bones']['thorax'] != clips['corrosion_wing.warn_right']['bones']['thorax']
print(f'PASS: {len(names)} bones, {len(rects)} nonoverlapping boxes, 8 aligned clips, bounded dive and sparse spawn contracts')
