"""Acceptance for original art and source boundaries; does not execute Forge."""
import json
from pathlib import Path
import subprocess
import sys
import shutil
from tempfile import TemporaryDirectory
from PIL import Image

root=Path(__file__).resolve().parents[1]
assets=root/'src/main/resources/assets/riftstrata'
gen=root/'tools/generate_magic_cast_art.py'
java='src/main/java/dev/riftstrata/progression/'
BASE='7943d15269013258e72c8df50d433b4dbf96e974d391465aa11960685a229bd6'


def region(src,start,end):
    a=src.index(start); b=src.index(end,a+len(start))
    return src[a:b]


def original(file):
    return subprocess.check_output(['git','show',f'{BASE}:{java}{file}'],cwd=root,text=True)


def current(file):
    return (root/java/file).read_text(encoding='utf8')


paths=[]
for key in ('amethyst_bolt','starlight_bolt'):
    path=assets/f'models/item/{key}.json'
    paths.append(path)
    model=json.loads(path.read_text())
    assert len(model['elements']) >= 4
    assert all(t.startswith('riftstrata:item/') for t in model['textures'].values())
    for element in model['elements']:
        for a,b in zip(element['from'],element['to']):
            assert 0<=a<b<=16
        if 'rotation' in element:
            turn=element['rotation']
            assert turn['axis'] in ('x','y','z') and turn['angle'] in (-45,-22.5,0,22.5,45)
        assert set(element['faces']) == {'north','south','east','west','up','down'}
        assert all(face['texture'][1:] in model['textures'] for face in element['faces'].values())
    for texture in sorted(set(model['textures'].values())):
        p=assets/f'textures/{texture.split(":")[1]}.png'
        paths.append(p)
        im=Image.open(p)
        assert im.size==(16,16) and im.getbbox()
    print(key,len(model['elements']),'closed model cubes and atlas paths PASS')

(root/'.local').mkdir(exist_ok=True)
with TemporaryDirectory(prefix='riftstrata-magic-regen-', dir=root/'.local') as tmp:
    isolated=Path(tmp)
    (isolated/'tools').mkdir()
    out=isolated/'src/main/resources/assets/riftstrata'
    for sub in ('models/item','textures/item'):
        (out/sub).mkdir(parents=True)
    copy=Path(shutil.copyfile(gen,isolated/'tools'/gen.name))
    subprocess.run([sys.executable,str(copy)],check=True,cwd=isolated)
    for p in paths:
        regen=out/p.relative_to(assets)
        if p.suffix=='.json':
            assert json.loads(p.read_text(encoding='utf8'))==json.loads(regen.read_text(encoding='utf8')),p
        else:
            with Image.open(p) as before, Image.open(regen) as after:
                assert before.size==after.size and before.convert('RGBA').tobytes()==after.convert('RGBA').tobytes(),p
print('original model and texture reproducibility (pixel and JSON) PASS')

assert region(original('MagicBolt.java'),'    protected void onHit','        var pos = hit.getLocation();') == region(
       current('MagicBolt.java'),'    protected void onHit','        var pos = hit.getLocation();')
assert 'BoltSurfaceContact.emit(server, pos, wall.getDirection(), star())' in current('MagicBolt.java')
for filename in ('PlayerProgression.java','ProgressionContent.java'):
    assert current(filename)==original(filename)
s=current('SpellItem.java')
assert s.count('PlayerProgression.cast(caster, stack, spell.cost, spell.cooldown)')==1
assert s.count('SpellPresentation.release(')==1
assert region(s,'    private void launch','        level.addFreshEntity(bolt);') == region(
       original('SpellItem.java'),'    private void launch','        level.addFreshEntity(bolt);')
print('one cast; existing projectile launch and hit damage, progression and registrations unchanged PASS')
