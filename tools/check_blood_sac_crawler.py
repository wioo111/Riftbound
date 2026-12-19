"""Validate the Blood Sac Crawler contract without claiming Forge or survival coverage."""
import json
import math
from pathlib import Path
from PIL import Image

R = Path(__file__).resolve().parents[1]
A = R / 'src/main/resources/assets/riftbound'
D = R / 'src/main/resources/data/riftbound'
S = R / 'src/main/java/dev/riftbound/world/underground/BloodSacCrawler.java'
def load(path):
    return json.loads(path.read_bytes())

geo = load(A / 'geo/blood_sac_crawler.geo.json')['minecraft:geometry'][0]
assert geo['description']['identifier'] == 'geometry.blood_sac_crawler'
bones = geo['bones']
names = [b['name'] for b in bones]
assert len(names) == len(set(names)) == 21 and names[0] == 'root'
assert all(b['parent'] in names[:i] for i,b in enumerate(bones) if i > 0)
im = Image.open(A / 'textures/entity/blood_sac_crawler.png').convert('RGBA')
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
assert len(rects) >= 40
clips = load(A / 'animations/blood_sac_crawler.animation.json')['animations']
expected = {'idle':32,'walk':16,'climb':14,'flee':8,'hurt':8,'death':20}
assert set(clips) == {'blood_sac_crawler.'+key for key in expected}
for key,duration in expected.items():
    a = clips['blood_sac_crawler.'+key]
    seconds = duration/20
    assert math.isclose(a['animation_length'],seconds)
    assert all(b in names for b in a['bones'])
    assert all(0 <= float(t) <= seconds for b in a['bones'].values() for ch in b.values() for t in ch)
m = load(D / 'forge/biome_modifier/blood_sac_crawler.json')
assert m['type']=='forge:add_spawns' and m['biomes']=='riftbound:crimson'
assert (D / 'worldgen/biome/crimson.json').exists()
assert m['spawners']['minCount'] == m['spawners']['maxCount'] == 1
assert load(D / 'loot_tables/entities/blood_sac_crawler.json')['pools'] == []
src = S.read_text()
assert 'extends Spider implements GeoEntity' in src
assert 'goalSelector.addGoal(1,new FleeAfterHit())' in src
assert 'DefaultRandomPos.getPosAway' in src and 'getNavigation().isDone()' in src
assert 'level().hasChunkAt(lower)' in src and 'level().hasChunkAt(next)' in src
assert 'onClimbable() ? CLIMB' in src and 'remaining=12' in src
assert 'doHurtTarget' not in src and 'targetSelector.addGoal' not in src
assert all(len([name for name in names if name.startswith(side)])==8 for side in ('port','starboard'))
assert clips['blood_sac_crawler.climb']['bones']['sled'] != clips['blood_sac_crawler.walk']['bones']['sled']
print(f'PASS: {len(names)} bones, {len(rects)} nonoverlapping boxes, six clips, vanilla climbing, bounded retreat and sparse crimson spawn')
