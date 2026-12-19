"""Acceptance for original art and source boundaries; does not execute Forge."""
import hashlib
import json
from pathlib import Path
import subprocess
import sys
from PIL import Image

root=Path(__file__).resolve().parents[1]
assets=root/'src/main/resources/assets/riftbound'
gen=root/'tools/generate_magic_cast_art.py'
java='src/main/java/dev/riftbound/progression/'
BASE='614e66d5066bf1f945b1b7cbee435bb7983151639b832998e901468d10273b7b'


def region(src,start,end):
    a=src.index(start); b=src.index(end,a+len(start))
    return src[a:b]


def original(file):
    return subprocess.check_output(['git','show',f'{BASE}:{java}{file}'],cwd=root,text=True)


def current(file):
    return (root/java/file).read_text()


paths=[]
for key in ('amethyst_bolt','starlight_bolt'):
    path=assets/f'models/item/{key}.json'
    paths.append(path)
    model=json.loads(path.read_text())
    assert len(model['elements']) >= 4
    assert all(t.startswith('riftbound:item/') for t in model['textures'].values())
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

digest=lambda: {p:hashlib.sha256(p.read_bytes()).hexdigest() for p in paths}
before=digest()
subprocess.run([sys.executable,str(gen)],check=True,cwd=root)
assert before==digest()
print('original model and texture reproducibility PASS')

# This branch is based on the pre-#55 commit; after integration do not use this
# equality check without updating the baseline to the accepted #55 merge.
assert region(original('MagicBolt.java'),'    protected void onHit','        var pos = hit.getLocation();') == region(
       current('MagicBolt.java'),'    protected void onHit','        var pos = hit.getLocation();')
assert 'SpellPresentation.surfaceContact(server,pos,blockHit.getDirection(),star())' in current('MagicBolt.java')
for filename in ('PlayerProgression.java','ProgressionContent.java'):
    assert current(filename)==original(filename)
s=current('SpellItem.java')
assert s.count('PlayerProgression.cast(caster, stack, spell.cost, spell.cooldown)')==1
assert s.count('SpellPresentation.release(')==1
assert region(s,'    private void launch','        level.addFreshEntity(bolt);') == region(
       original('SpellItem.java'),'    private void launch','        level.addFreshEntity(bolt);')
print('one cast; existing projectile launch and hit damage, progression and registrations unchanged PASS')
