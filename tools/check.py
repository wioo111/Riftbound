"""Validate the shipped resource graph and optional production JAR."""
import hashlib, json, re, sys, zipfile
from pathlib import Path
from tomllib import loads as load_toml
from PIL import Image
from check_asset_regeneration import asset_files, assert_regeneration

root = Path(__file__).resolve().parents[1]
assets = root/'src/main/resources/assets/riftstrata'
def normalized(f, data):
    return data.replace(b'\r\n',b'\n') if f.suffix=='.json' else data

before = list(asset_files(root / 'src/main/resources').values())
assert_regeneration(root, 'generate.py')
geometry = json.loads((assets/'geo/froststone_guardian.geo.json').read_bytes())['minecraft:geometry'][0]
image = Image.open((assets/'textures/entity/froststone_guardian.png'))
assert image.size == tuple(geometry['description']['texture_'+k] for k in ['width','height'])
names = set()
for b in geometry['bones']:
    assert b['name'] not in names and (b['name']=='root' or b['parent'] in names)
    names.add(b['name'])
    for cube in b['cubes']:
        u,v=cube['uv']
        w,h,d=cube['size']
        assert min(w,h,d)>0 and min(u,v)>=0 and u+2*(w+d)<=image.width and v+h+d<=image.height
clips = json.loads((assets/'animations/froststone_guardian.animation.json').read_bytes())['animations']
assert set(clips)=={'idle','walk','hurt','death','slam','swing','spike','charge','combo','wave','armor','awaken'}
for name,clip in clips.items():
    assert clip['bones'].keys() <= names
    assert clip['loop']==(name in ['idle','walk'])
    for bone in clip['bones'].values():
        for frames in bone.values():
            assert min(map(float,frames))==0 and max(map(float,frames))<=clip['animation_length']
java=(root/'src/main/java/dev/riftstrata/combat/Action.java').read_text()
timeline=re.findall(r'    [A-Z]+\("([a-z]+)", (\d+),(.+?)(?=\n    [A-Z]+\(|;)',java,re.S)
assert len(timeline)==9
for name,end,definition in timeline:
    if name=='idle': continue
    frames=clips[name]['bones']['torso']['rotation']
    assert round(clips[name]['animation_length']*20)==int(end)
    times=list(map(int,re.findall(r'new Strike\((\d+),',definition)))
    if name=='charge': times=list(range(18,29))
    if name=='armor': times=[19]
    if name=='awaken': times=[24]
    assert times and all(str(t/20) in frames for t in times),name
for f in before:
    if f.suffix=='.json': json.loads(f.read_bytes())
for name in ('armored','awakened','armored_awakened'):
    assert Image.open(assets/f'textures/entity/froststone_guardian_{name}.png').size==image.size
print('PASS deterministic resources, hierarchy, textures, UV bounds, clips, events and durations')
ray = json.loads((assets/'geo/rift_ray.geo.json').read_bytes())['minecraft:geometry'][0]
width,height = (ray['description']['texture_'+k] for k in ['width','height'])
names=set()
for bone in ray['bones']:
    assert bone['name'] not in names and (bone['name']=='root' or bone['parent'] in names)
    names.add(bone['name'])
    for cube in bone.get('cubes', []):
        u,v=cube['uv']
        w,h,d=cube['size']
        assert min(w,h,d)>0 and min(u,v)>=0 and u+2*(w+d)<=width and v+h+d<=height
for side in ('left','right'):
    assert {'root','bank','body','lantern',*(side+'_'+k for k in ('root','mid','tip','tail0','tail4'))} <= names
for suffix in ('','_gold'):
    for mask in ('','_glowmask'):
        tex=Image.open(assets/f'textures/entity/rift_ray{suffix}{mask}.png')
        assert tex.size==(width,height) and tex.getbbox()
clips=json.loads((assets/'animations/rift_ray.animation.json').read_bytes())['animations']
assert set(clips)==set('hover weave turn call windup windup_fast dive brake molt hurt death'.split())
for key,ticks in dict(call=36,windup=24,windup_fast=16,dive=14,brake=40,molt=50).items():
    assert round(clips[key]['animation_length']*20)==ticks
for name,clip in clips.items():
    assert clip['bones'].keys() <= names
    for bone in clip['bones'].values():
        for frames in bone.values():
            assert min(map(float,frames))==0 and max(map(float,frames))<=clip['animation_length']
sounds=json.loads((assets/'sounds.json').read_bytes())
entrances=dict(frost='froststone_guardian',ray='rift_ray',eye='eye_of_cthulhu',deer='deerclops',
               slime='king_slime',eater='eater_head',brain='brain_of_cthulhu',machine='the_destroyer_head',
               abyss='eidolon_wyrm',moon='moon_lord')
assert (set('ray_lock ray_call ray_rush ray_molt'.split())|{'arrival_'+k for k in entrances}) <= sounds.keys()
atlas=json.loads((assets/'animations/arrivals.animation.json').read_bytes())['animations']
assert len(atlas)==10
cues=(root/'src/main/java/dev/riftstrata/Riftstrata.java').read_text(encoding='utf8')
shapes=re.findall(r'Arrival.Shape\.([A-Z]+), Arrival.Response\.([A-Z]+)',cues)
assert len(shapes)==len({shape for shape,_ in shapes})==len(entrances)
effects=(root/'src/main/java/dev/riftstrata/client/Manifestation.java').read_text(encoding='utf8')
assert all('case '+shape+' ->' in effects for shape,_ in shapes)
for key,model in entrances.items():
    move=atlas['arrival.'+key]
    skeleton=json.loads((assets/('geo/'+model+'.geo.json')).read_bytes())['minecraft:geometry'][0]
    assert set(move['bones']) <= {b['name'] for b in skeleton['bones']} and not move['loop']
    assert re.search('tone\\("arrival_'+key+'"\\),\\s*net.minecraft.core.particles.ParticleTypes.[A-Z_]+,'+
                     str(round(move['animation_length']*20))+r',\s*Arrival\.Shape\.[A-Z]+, Arrival\.Response\.[A-Z]+, '
                     r'\(\) -> net\.minecraft\.world\.effect\.MobEffects\.[A-Z_]+, [1-9]\d*\);',cues)
    for bone in move['bones'].values():
        for track in bone.values():
            assert min(map(float,track))==0 and max(map(float,track))==move['animation_length']
print('PASS ten entrance skeletons, server durations and sound IDs')
# The three #279 original-game ambience aliases intentionally reuse fixed
# vanilla sound events so their distinct subtitles match the actual source.
# No arbitrary alias, recursion, external asset, or unvalidated local stream is allowed.
vanilla_ambience_aliases = {
    'blood_ambience.empty_bell': 'minecraft:block.bell.resonate',
    'blood_ambience.old_boards': 'minecraft:block.wooden_door.close',
    'blood_ambience.blue_lantern': 'minecraft:block.respawn_anchor.ambient',
}
assert set(vanilla_ambience_aliases) <= sounds.keys()
for lang in ('zh_cn','en_us'):
    items=json.loads((assets/f'lang/{lang}.json').read_bytes())
    assert all('arrival.riftstrata.'+response.lower() in items for _,response in shapes)
    assert 'arrival.riftstrata.success' in items
    assert {'entity.riftstrata.rift_ray','item.riftstrata.sky_lure','item.riftstrata.rift_fin'} <= items.keys()
    for event, sound in sounds.items():
        assert isinstance(items[sound['subtitle']], str) and items[sound['subtitle']].strip(), event
        assert sound['sounds'], event
        if event in vanilla_ambience_aliases:
            assert sound['subtitle'] == 'subtitles.riftstrata.'+event
            assert sound['sounds'] == [{'name':vanilla_ambience_aliases[event], 'type':'event'}], (event,sound)
            continue
        for value in sound['sounds']:
            if isinstance(value,dict):
                assert ((set(value)=={'name','stream'} and value['stream'] is True)
                        or (set(value)=={'name','attenuation_distance'}
                            and type(value['attenuation_distance']) is int
                            and 1<=value['attenuation_distance']<=64)), (event,value)
                name=value['name']
            else:
                assert isinstance(value,str), (event,value)
                name=value
            match = re.fullmatch(r'riftstrata:([a-z0-9_/-]+)', name)
            assert match and all(match[1].split('/')), (event, name)
            assert (assets/'sounds'/(match[1]+'.ogg')).read_bytes().startswith(b'OggS'), event
data=assets.parents[1]/'data/riftstrata'
assert json.loads((data/'recipes/sky_lure.json').read_bytes())['result']['item']=='riftstrata:sky_lure'
assert b'riftstrata:rift_fin' in (data/'loot_tables/entities/rift_ray.json').read_bytes()
assert b'riftstrata:rift_ray' in (data/'advancements/break_dive.json').read_bytes()
print('PASS ray skeleton, UV, phase skins, glow masks, actions, sound bindings, recipe, loot, advancement')
eye = json.loads((assets/'geo/eye_of_cthulhu.geo.json').read_bytes())['minecraft:geometry'][0]
bones = {b['name'] for b in eye['bones']}
assert len(bones)==len(eye['bones']) and {'aim','iris','maw','upper','lower'} <= bones
for bone in eye['bones']:
    if 'parent' in bone: assert bone['parent'] in bones
    for cube in bone.get('cubes',[]):
        u,v=cube['uv']
        x,y,z=cube['size']
        assert min(u,v)>=0 and u+2*(x+z)<=1024 and v+y+z<=1024
clips=json.loads((assets/'animations/eye_of_cthulhu.animation.json').read_bytes())['animations']
assert set(clips)==set('idle flight windup rush brake recover transform hurt death'.split())
assert all(set(c['bones'])<=bones and c['animation_length']>0 for c in clips.values())
for layer in ('','_glowmask'):
    textures=set()
    for form in ('','_maw','_frenzy'):
        with Image.open(assets/f'textures/entity/eye_of_cthulhu{form}{layer}.png') as im:
            assert im.size==(1024,1024) and im.getbbox()
            textures.add(hashlib.sha256(im.tobytes()).digest())
    if not layer: assert len(textures)==3
assert b'riftstrata:night_iris' in (data/'loot_tables/entities/eye_of_cthulhu.json').read_bytes()
assert b'riftstrata:eye_of_cthulhu' in (data/'advancements/end_gaze.json').read_bytes()
print('PASS Eye skeleton, UV, animation targets, three skins and masks, loot and advancement')
worm = json.loads((assets/'animations/eater.animation.json').read_bytes())['animations']
assert set(worm)=={'swim','bite','flinch'}
for part in ('head','body','tail','spit'):
    geo=json.loads((assets/f'geo/eater_{part}.geo.json').read_bytes())['minecraft:geometry'][0]
    ids={b['name'] for b in geo['bones']}
    assert all(set(a['bones'])<=ids for a in worm.values())
    for b in geo['bones']:
        if 'parent' in b: assert b['parent'] in ids
        for cube in b.get('cubes',[]):
            x,y,z=cube['size']
            u,v=cube['uv']
            assert min(x,y,z)>0 and min(u,v)>=0 and u+2*(x+z)<=512 and v+y+z<=512
for suffix in ('','_glowmask'):
    with Image.open(assets/f'textures/entity/eater{suffix}.png') as texture:
        assert texture.size==(512,512) and texture.getbbox()
for lang in ('zh_cn','en_us'):
    table=json.loads((assets/f'lang/{lang}.json').read_bytes())
    for key in ('entity.riftstrata.eater_of_worlds','entity.riftstrata.eater_segment','entity.riftstrata.vile_spit',
                'item.riftstrata.worm_food','item.riftstrata.shadow_scale'):
        assert table[key]
assert b'riftstrata:shadow_scale' in (data/'loot_tables/entities/eater_of_worlds.json').read_bytes()
assert b'riftstrata:eater_of_worlds' in (data/'advancements/last_link.json').read_bytes()
assert b'riftstrata:worm_food' in (data/'recipes/worm_food.json').read_bytes()
print('PASS Eater models, plates, joints, animations, UV, glow, localization and survival data')
properties = dict(
    line.split('=', 1)
    for line in (root/'gradle.properties').read_text(encoding='utf-8').splitlines()
    if '=' in line and not line.lstrip().startswith('#')
)
for arg in sys.argv[1:]:
    path=Path(arg)
    if path.suffix=='.jar':
        with zipfile.ZipFile(path) as jar:
            assert not jar.testzip()
            assert 'META-INF/EYE-CREDITS.txt' in jar.namelist() and not any(k.startswith('dev/riftstrata/aerial/') for k in jar.namelist())
            mods = load_toml(jar.read('META-INF/mods.toml').decode('utf-8'))['mods']
            assert any(mod['modId']==properties['mod_id'] and mod['version']==properties['mod_version']
                       for mod in mods)
            assert not any('Probe' in key or key.startswith('software/bernie') for key in jar.namelist())
            assert b'dev/riftstrata' in jar.read('dev/riftstrata/Riftstrata.class')
            for f in before:
                assert normalized(f,f.read_bytes())==normalized(f,jar.read(f.relative_to(assets.parents[1]).as_posix()))
        print('PASS production archive',path)
