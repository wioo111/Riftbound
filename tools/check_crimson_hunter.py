"""Validate the Crimson Hunter contract without claiming Forge or survival coverage."""
import json
import math
from pathlib import Path
from PIL import Image

R = Path(__file__).resolve().parents[1]
A = R / 'src/main/resources/assets/riftbound'
D = R / 'src/main/resources/data/riftbound'
S = R / 'src/main/java/dev/riftbound/world/underground/CrimsonHunter.java'
def load(path):
    return json.loads(path.read_bytes())

geo = load(A / 'geo/crimson_hunter.geo.json')['minecraft:geometry'][0]
assert geo['description']['identifier'] == 'geometry.crimson_hunter'
bones = geo['bones']
names = [b['name'] for b in bones]
assert len(names) == len(set(names)) == 15 and names[0] == 'root'
assert all(b['parent'] in names[:i] for i,b in enumerate(bones) if i > 0)
im = Image.open(A / 'textures/entity/crimson_hunter.png').convert('RGBA')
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
assert len(rects) >= 30
clips = load(A / 'animations/crimson_hunter.animation.json')['animations']
expected = {'idle':30,'move':14,'stalk':20,'warning':13,'pounce':5,'retreat':11,'hurt':8,'death':20}
assert set(clips) == {'crimson_hunter.'+key for key in expected}
for key,duration in expected.items():
    a = clips['crimson_hunter.'+key]
    seconds = duration/20
    assert math.isclose(a['animation_length'],seconds)
    assert all(b in names for b in a['bones'])
    assert all(0 <= float(t) <= seconds for b in a['bones'].values() for ch in b.values() for t in ch)
m = load(D / 'forge/biome_modifier/crimson_hunter.json')
assert m['type']=='forge:add_spawns' and m['biomes']=='riftbound:crimson'
assert (D / 'worldgen/biome/crimson.json').exists()
assert m['spawners']['minCount'] == m['spawners']['maxCount'] == 1
assert load(D / 'loot_tables/entities/crimson_hunter.json')['pools'] == []
src = S.read_text()
assert 'WARN_TICKS=13, POUNCE_TICKS=5, RETREAT_TICKS=11' in src
assert 'hasLineOfSight(p)' in src and 'setTarget(null)' in src and 'moveTo(victim,' not in src
assert 'if (!safeStep(locked)) {retreat();return;}' in src
assert 'RayFlight.intersects(hull,position().subtract(before),victim.getBoundingBox())' in src
assert 'RayFlight.clear(this,step)' in src and 'exit=locked.reverse().scale(.39)' in src
assert 'nextPounce=tickCount+55' in src
assert clips['crimson_hunter.warning']['bones']['body'] != clips['crimson_hunter.pounce']['bones']['body']
print(f'PASS: {len(names)} bones, {len(rects)} nonoverlapping boxes, eight clips, visible target only, bounded pounce and retreat, sparse crimson spawn')

# Deterministic geometry-only diagnostics, not Minecraft / Forge execution.
# Synthetic surfaces are (x0,z0,x1,z1,top,fluid). Mirror the pre-move
# points and vertical tolerance; separately vary the swept/loaded gate.
def diagnostic_footing(surfaces, feet=1, loaded=True, swept_clear=True):
    if not loaded or not swept_clear:
        return False
    for x in (0,.29,.58):
        for z in (-.41,0,.41):
            if not any(x0<=x<x1 and z0<=z<z1 and top<=feet+1e-6 and feet-top<=.055 and not fluid
                       for x0,z0,x1,z1,top,fluid in surfaces):
                return False
    return True

assert diagnostic_footing([(-1,-1,1,1,1,False)])               # complete solid footing
assert diagnostic_footing([(-1,-1,1,1,.5,False)], feet=.5)       # walking level atop half slab
assert not diagnostic_footing([(-1,-1,1,1,.5,False)])           # half slab below feet
assert not diagnostic_footing([(-1,-.25,1,.25,1,False)])        # narrow platform
assert not diagnostic_footing([(-1,-1,.5,1,1,False)])           # endpoint across cliff
assert not diagnostic_footing([(-1,-1,.2,1,1,False),(.4,-1,1,1,1,False)])  # mid-step gap
assert not diagnostic_footing([(-1,-1,1,1,1,True)])             # liquid contact
assert not diagnostic_footing([(-1,-1,1,1,1,False)], loaded=False)
assert not diagnostic_footing([(-1,-1,1,1,1,False)], swept_clear=False)
assert src.index('if (!supportedFoot(') < src.index('move(MoverType.SELF,step)')
assert 'level().getFluidState(feetCell)' in src and 'level().getFluidState(floor)' in src
print('PASS (geometry only, not Minecraft): nine footing cases incl. cliff, gap, slab, narrow platform, fluid, unloaded, and blocked sweep')
