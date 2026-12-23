"""Check local artwork/spawn consistency only. No Minecraft execution."""
from pathlib import Path
import json
import sys
from PIL import Image

RES = Path(__file__).resolve().parents[1] / 'src/main/resources'
A = RES / 'assets/riftstrata'
RULES = RES / 'data/riftstrata/forge/biome_modifier'
KEYS = {'star_deer','crystal_butterfly','floating_whale','rock_shell','rift_hound','void_eel','lost_sentinel','court_guard'}


def read(path):
    return json.loads(path.read_text())


for key in sorted(KEYS):
    geo = read(A / f'geo/{key}.geo.json')['minecraft:geometry'][0]
    dimensions = (geo['description']['texture_width'], geo['description']['texture_height'])
    skin = Image.open(A / f'textures/entity/{key}.png')
    mask = Image.open(A / f'textures/entity/{key}_glowmask.png')
    assert skin.size == mask.size == dimensions and skin.getbbox() and mask.getbbox()
    seen = set()
    occupied = set()
    for bone in geo['bones']:
        name = bone['name']
        assert name not in seen and ('parent' not in bone or bone['parent'] in seen)
        seen.add(name)
        for cube in bone['cubes']:
            w, h, d = cube['size']
            u, v = cube['uv']
            assert min(w,h,d) >= 1 and u+2*(w+d) <= dimensions[0] and v+h+d <= dimensions[1]
            area = {(x,y) for x in range(u,u+2*(w+d)) for y in range(v,v+h+d)}
            assert not area.intersection(occupied)
            occupied |= area
    anim = read(A / f'animations/{key}.animation.json')['animations']
    assert seen and occupied and anim
    # Damage/death are distinct, non-looping full-body actions, not named placeholders.
    for required, length in [('hurt',8/20),('death',16/20)]:
        assert required in anim
        clip = anim[required]
        assert not clip.get('loop') and clip['animation_length'] == length
        assert len(clip['bones']) >= 4
        assert any(any(value != [0,0,0] for value in frames.values())
                   for channels in clip['bones'].values() for frames in channels.values())

    for clip in anim.values():
        assert set(clip['bones']) <= seen
        for channels in clip['bones'].values():
            for frames in channels.values():
                ordered = sorted((float(t),value) for t,value in frames.items())
                assert ordered[0][0] == 0 and ordered[-1][0] == clip['animation_length']
                if clip.get('loop'):
                    assert ordered[0][1] == ordered[-1][1]
    spawn = read(RULES / f'{key}_spawns.json')
    spawner = spawn['spawners']
    assert spawn['type'] == 'forge:add_spawns' and spawner['type'] == f'riftstrata:{key}'
    assert 0 < spawner['minCount'] <= spawner['maxCount'] <= 2 and spawner['weight'] > 0
    if len(sys.argv) > 1:
        for biome in spawn['biomes']:
            assert (Path(sys.argv[1]) / f'src/main/resources/data/riftstrata/worldgen/biome/{biome.split(":")[1]}.json').is_file()
    print(key, len(seen), 'bones /', len(anim), 'clips: dimensions, UV, texture, mask, curves, spawns PASS')
