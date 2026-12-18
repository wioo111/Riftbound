"""Check the Destroyer media/data graph and optional exact production JAR."""
import json
import sys
import zipfile
from pathlib import Path
from PIL import Image

ROOT=Path(__file__).resolve().parents[1]
RES=ROOT/'src/main/resources'
ASSETS=RES/'assets/riftbound'
DATA=RES/'data/riftbound'
required=set()
def load(base,name):
    file=base/name
    required.add(file.relative_to(RES).as_posix())
    return json.loads(file.read_bytes())

combat=(ROOT/'src/main/java/dev/riftbound/Destroyer.java').read_text(encoding='utf-8')
motion=load(ASSETS,'animations/the_destroyer.animation.json')['animations']
assert set(motion)=={'drive','aim','damage','break'}
assert motion['aim']['animation_length']==18/20 and 'WINDUP=18' in combat
assert 'BETWEEN_SHOTS=6' in combat and 'RECOVER=31' in combat
assert 'PARTS=36, MAX_PROBES=4' in combat
for name in ('head','body','tail','probe'):
    geo=load(ASSETS,f'geo/the_destroyer_{name}.geo.json')['minecraft:geometry'][0]
    desc=geo['description']; size=(desc['texture_width'],desc['texture_height'])
    seen=set()
    for bone in geo['bones']:
        assert bone['name'] not in seen and ('parent' not in bone or bone['parent'] in seen)
        seen.add(bone['name'])
        for cube in bone['cubes']:
            w,h,d=cube['size']; u,v=cube['uv']
            assert min(w,h,d)>0 and min(u,v)>=0 and u+2*(w+d)<=size[0] and v+h+d<=size[1]
    for clip in motion.values():
        assert clip['bones'].keys()<=seen
        for bone in clip['bones'].values():
            for frames in bone.values():
                assert min(map(float,frames))==0 and max(map(float,frames))<=clip['animation_length']
assert size==(512,512)
skins=[]
for mod in ('','_charge','_spent'):
    for layer in ('','_glowmask'):
        file=ASSETS/f'textures/entity/the_destroyer{mod}{layer}.png'
        required.add(file.relative_to(RES).as_posix())
        with Image.open(file) as img:
            assert img.size==size and img.getbbox()
            if not layer: skins.append(img.tobytes())
assert len(set(skins))==3
for name in ('mechanical_worm','prism_lance','destroyer_prism'):
    sprite=ASSETS/f'textures/item/{name}.png'; required.add(sprite.relative_to(RES).as_posix())
    assert Image.open(sprite).size==(32,32)
    assert load(ASSETS,f'models/item/{name}.json')['textures']['layer0']==f'riftbound:item/{name}'
load(ASSETS,'models/item/the_destroyer_spawn_egg.json')
for name in ('mechanical_worm','prism_lance'):
    recipe=load(DATA,f'recipes/{name}.json')
    assert recipe['result']['item']==f'riftbound:{name}'
    assert set(''.join(recipe['pattern']))-{' '}==recipe['key'].keys()
kill=load(DATA,'advancements/stop_the_machine.json')['criteria']['kill']['conditions']['entity']
assert kill['type']=='riftbound:the_destroyer'
assert load(DATA,'advancements/mechanical_worm_recipe.json')['rewards']['recipes']==['riftbound:mechanical_worm']
assert load(DATA,'loot_tables/entities/the_destroyer.json')['pools'][0]['entries'][0]['name']=='riftbound:destroyer_prism'
for name in ('destroyer_segment','destroyer_probe'):
    assert load(DATA,f'loot_tables/entities/{name}.json')['pools']==[]
for lang in ('zh_cn','en_us'):
    t=load(ASSETS,f'lang/{lang}.json')
    for id in ('entity.riftbound.the_destroyer','entity.riftbound.destroyer_segment','entity.riftbound.destroyer_probe',
               'item.riftbound.mechanical_worm','item.riftbound.the_destroyer_spawn_egg',
               'item.riftbound.destroyer_prism','item.riftbound.prism_lance',
               'item.riftbound.prism_lance.hint','riftbound.destroyer.night','riftbound.destroyer.blocked',
               'riftbound.destroyer.title','riftbound.destroyer.desc','riftbound.destroyer.arrived'):
        assert t[id],id
print(f'PASS Destroyer geometry UVs, clip times, glow states, original sprites, survival graph and localization ({len(required)} resource files)')
if len(sys.argv)>1:
    with zipfile.ZipFile(sys.argv[1]) as jar:
        assert jar.testzip() is None
        # Include all generated runtime types. A Forge jar can compile successfully
        # yet omit a nested record via the build's development-probe exclusion.
        required.update({
            'dev/riftbound/Destroyer.class',
            'dev/riftbound/Destroyer$PointSave.class',
            'dev/riftbound/Destroyer$DroneSave.class',
            'dev/riftbound/DestroyerContent.class',
            'dev/riftbound/DestroyerContent$MechanicalWorm.class',
            'dev/riftbound/DestroyerContent$PrismLance.class',
            'dev/riftbound/combat/WormPath.class',
            'dev/riftbound/combat/WormPath$Point.class',
            'dev/riftbound/combat/WormPath$Pose.class',
            'dev/riftbound/client/DestroyerRenderer.class',
            'dev/riftbound/client/DestroyerRenderer$Model.class',
        })
        missing=required-set(jar.namelist())
        assert not missing,sorted(missing)
        assert not any(name.endswith(('.stl','.glb','.blend','.gltf','.zip')) for name in jar.namelist())
        print(f'PASS Destroyer production JAR inventory ({len(required)} required entries)')
