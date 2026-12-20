"""Wyrm asset/data checks and optional production timeline/trajectory Java fixture."""
from collections import Counter
import hashlib
import json
import pathlib
import subprocess
import sys
import tempfile
import zipfile

from PIL import Image

ROOT=pathlib.Path(__file__).resolve().parents[1]
RES=ROOT/'src/main/resources'
ASSETS=RES/'assets/riftstrata'
DATA=RES/'data/riftstrata'
JAVA=ROOT/'src/main/java'


def json_file(path):
    def unique(pairs):
        out={}
        for k,v in pairs:
            assert k not in out,(path,k)
            out[k]=v
        return out
    return json.loads(path.read_bytes(),object_pairs_hook=unique)


geo=ASSETS/'geo/eidolon_wyrm.geo.json'
anim=ASSETS/'animations/eidolon_wyrm.animation.json'
bones=json_file(geo)['minecraft:geometry'][0]['bones']
names={x['name'] for x in bones}
assert len(bones)==len(names)==53
assert {f'section_{i}' for i in range(16)}<=names
assert sum(len(b['cubes']) for b in bones)==252
seen=set()
for joint in bones:
    assert joint.get('parent') is None or joint['parent'] in seen
    seen.add(joint['name'])
    for c in joint['cubes']:
        x,y,z = c['size']; u,v=c['uv']
        assert min(x,y,z)>0 and min(u,v)>=0 and u+2*(x+z)<=512 and v+y+z<=512
atlas=[]
files=[geo,anim]
for theme in ('','_rage'):
    base=ASSETS/f'textures/entity/eidolon_wyrm{theme}.png'
    glow=ASSETS/f'textures/entity/eidolon_wyrm{theme}_glowmask.png';files.extend((base,glow))
    with Image.open(base) as pixels, Image.open(glow) as mask:
        assert pixels.size==mask.size==(512,512)
        assert pixels.mode==mask.mode=='RGBA'
        opaque=mask.getchannel('A').histogram()
        assert 1000<opaque[255]<512**2*.14
        assert all(mask.getpixel(p)==pixels.getpixel(p) for p in [(39,39),(51,13)] if mask.getpixel(p)[3])
        flattened=lambda im: im.get_flattened_data() if hasattr(im,"get_flattened_data") else im.getdata()
        assert all(a==b for a,b in zip(flattened(mask),flattened(pixels)) if a[3]),'glow colors differ from base'
        atlas.append(hashlib.sha256(pixels.tobytes()).digest())
assert atlas[0]!=atlas[1]
moves=json_file(anim)['animations']
assert set(moves)=={'animation.eidolon.'+x for x in ('swim','coil','bite','cast','shed','flinch','fall')}
for move in moves.values():
    assert set(move['bones'])<names and 'jaw' in move['bones']
    for bone in move['bones'].values():
        for frames in bone.values():
            assert all(0<=float(t)<=move['animation_length'] for t in frames)
            assert all(len(v)==3 for v in frames.values())
for lang in ('zh_cn','en_us'):
    table=json_file(ASSETS/f'lang/{lang}.json')
    for key in ('entity.riftstrata.eidolon_wyrm','entity.riftstrata.eidolon_young','item.riftstrata.eidolon_scale',
                'item.riftstrata.abyssal_focus','item.riftstrata.abyssal_conch','riftstrata.wyrm.call.water',
                'riftstrata.wyrm.focus.water','riftstrata.wyrm.kill','riftstrata.wyrm.desc'):
        assert table[key]
for item in ('abyssal_conch','abyssal_focus'):
    path=DATA/f'recipes/{item}.json'
    recipe=json_file(path); files.append(path)
    assert recipe['result']['item']=='riftstrata:'+item
    rows=recipe['pattern']
    assert 1<=len(rows)<=3 and 1<=len(rows[0])<=3 and all(len(row)==len(rows[0]) for row in rows),(item,rows)
    counts=Counter(symbol for row in rows for symbol in row if symbol!=' ')
    assert set(counts)==set(recipe['key']) and all(len(key)==1 for key in recipe['key'])
    if item=='abyssal_focus':
        assert counts==Counter({'S':3,'A':1,'P':1,'C':1}) and len(rows)==3 and len(rows[0])==3
    assert json_file(DATA/f'advancements/{item}_recipe.json')['rewards']['recipes']==['riftstrata:'+item]
drop=json_file(DATA/'loot_tables/entities/eidolon_wyrm.json')['pools']
assert drop[0]['conditions'][0]['condition']=='minecraft:killed_by_player'
assert drop[0]['entries'][0]['name']=='riftstrata:eidolon_scale'
assert not json_file(DATA/'loot_tables/entities/eidolon_young.json')['pools']
assert json_file(DATA/'advancements/abyssal_silence.json')['criteria']['kill']['conditions']['entity']['type']=='riftstrata:eidolon_wyrm'
print('PASS Wyrm skeleton, texture/UV/glow, animations, translation, loot, summon and focus recipes')

for arg in sys.argv[1:]:
    if arg=='--java':
        with tempfile.TemporaryDirectory(dir=ROOT/'build') as temp:
            subprocess.run(['javac','-encoding','UTF-8','-d',temp,
                JAVA/'dev/riftstrata/combat/WormPath.java',JAVA/'dev/riftstrata/wyrm/WyrmFight.java',
                ROOT/'tools/fixtures/wyrm/EidolonWyrmTest.java'],check=True)
            subprocess.run(['java','-cp',temp,'EidolonWyrmTest'],check=True)
    elif arg.endswith('.jar'):
        with zipfile.ZipFile(arg) as jar:
            for path in files:
                assert jar.read(path.relative_to(RES).as_posix())==path.read_bytes()
            assert 'dev/riftstrata/wyrm/EidolonWyrm.class' in jar.namelist()
            assert 'dev/riftstrata/client/EidolonRenderer.class' in jar.namelist()
            assert not any('Probe.class' in name for name in jar.namelist())
        print('PASS Wyrm production JAR resource identity')
    else:
        raise SystemExit(f'unknown check option: {arg}')
