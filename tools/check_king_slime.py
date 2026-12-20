"""Static resource checks and standalone Java checks for Boss #11; no game launched."""
from pathlib import Path
from tempfile import TemporaryDirectory
from PIL import Image
import argparse
import json
import os
import subprocess
import sys
import zipfile

ROOT=Path(__file__).resolve().parents[1]
ASSETS=ROOT/'src/main/resources/assets/riftstrata'
DATA=ROOT/'src/main/resources/data/riftstrata'
ID='king_slime'
FILES=[
    ASSETS/f'geo/{ID}.geo.json',ASSETS/f'animations/{ID}.animation.json',
    ASSETS/f'textures/entity/{ID}.png',ASSETS/'textures/item/slime_crown.png',
    ASSETS/'textures/item/gel_hopper.png',ASSETS/'models/item/slime_crown.json',
    ASSETS/'models/item/gel_hopper.json',ASSETS/'models/item/king_slime_spawn_egg.json',
    DATA/'recipes/slime_crown.json',DATA/'advancements/recipes/slime_crown.json',
    DATA/'loot_tables/entities/king_slime.json',DATA/'loot_tables/entities/crown_slime.json',
    DATA/'advancements/crown_falls.json',
]

def load(path):
    return json.loads(path.read_text(encoding='utf8'))

def check(jar=None):
    for path in FILES:
        assert path.is_file(),path
    geo=load(FILES[0])['minecraft:geometry'][0]
    bones={entry['name']:entry for entry in geo['bones']}
    assert len(bones)==len(geo['bones']) and {'root','body','face','inside','royal','gel_shell'}==set(bones)
    assert bones['royal']['parent']=='root' and bones['inside']['parent']=='body'
    model=geo['description']
    with Image.open(FILES[2]) as tile:
        assert tile.mode=='RGBA' and tile.size==(model['texture_width'],model['texture_height'])
        opacity=set(tile.getchannel('A').getdata())
        assert {0,255}<opacity
    for name,bone in bones.items():
        assert name!=bone.get('parent')
        if 'parent' in bone:
            assert bone['parent'] in bones
        for cube in bone['cubes']:
            w,h,d=cube['size']
            u,v=cube['uv']
            assert min(w,h,d)>0 and u>=0 and v>=0
            assert u+2*(w+d)<=model['texture_width'] and v+h+d<=model['texture_height']
    for name,anim in load(FILES[1])['animations'].items():
        assert name in ('idle','ready','air','land','fade','return','death')
        for bone,tracks in anim['bones'].items():
            assert bone in bones
            for channel,frames in tracks.items():
                assert channel in ('position','rotation','scale')
                assert all(0 <= float(t) <= anim['animation_length'] for t in frames)
    assert load(FILES[8])['result']['item']=='riftstrata:slime_crown'
    assert load(FILES[10])['pools'][0]['conditions']==[{'condition':'minecraft:killed_by_player'}]
    assert load(FILES[11])['pools']==[]
    for lang in ('en_us','zh_cn'):
        keys=load(ASSETS/f'lang/{lang}.json')
        for key in ('entity.riftstrata.king_slime','entity.riftstrata.crown_slime','riftstrata.king_slime.blocked',
            'item.riftstrata.king_slime_spawn_egg','riftstrata.king_slime.crown_hint','riftstrata.king_slime.hopper_hint'):
            assert keys.get(key),key
    if jar:
        with zipfile.ZipFile(jar) as z:
            resource=ROOT/'src/main/resources'
            for path in FILES:
                assert z.read(path.relative_to(resource).as_posix())==path.read_bytes(),path
            assert 'dev/riftstrata/kingslime/KingSlime.class' in z.namelist()
            assert 'dev/riftstrata/kingslime/CrownSlime.class' in z.namelist()
            assert not any('probe' in name.lower() and name.endswith('.class') for name in z.namelist())
    # Heavy Forge Gradle is separate. Compile the deterministic rule check with the existing JDK 17.
    java=Path(os.environ['JAVA_HOME'])/'bin'
    ext='.exe' if os.name=='nt' else ''
    temp_root=ROOT/'.local'
    temp_root.mkdir(exist_ok=True)
    with TemporaryDirectory(prefix='king-slime-rules-',dir=temp_root) as tmp:
        subprocess.run([str(java/f'javac{ext}'),'-d',tmp,
            str(ROOT/'src/main/java/dev/riftstrata/kingslime/KingSlimeRules.java'),
            str(ROOT/'tools/fixtures/king_slime/KingSlimeRulesCheck.java')],check=True)
        subprocess.run([str(java/f'java{ext}'),'-cp',tmp,'KingSlimeRulesCheck'],check=True)
    print('King Slime rule, asset and data checks passed.')

if __name__=='__main__':
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument('--jar',type=Path)
    check(cli.parse_args().jar)
