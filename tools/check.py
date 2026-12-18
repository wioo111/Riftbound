"""Validate the shipped resource graph, optional production JAR and probe sample."""
import hashlib, json, re, sys, zipfile, subprocess
from pathlib import Path
from PIL import Image

root = Path(__file__).resolve().parents[1]
assets = root/'src/main/resources/assets/riftbound'
def digest():
    return {f:hashlib.sha256(f.read_bytes()).hexdigest() for f in assets.rglob('*') if f.is_file()}

before = digest()
subprocess.run([sys.executable,str(root/'tools/generate.py')],check=True)
assert before == digest(), 'Regeneration changed the assets'
geometry = json.loads(next((assets/'geo').glob('*.json')).read_bytes())['minecraft:geometry'][0]
image = Image.open(next((assets/'textures/entity').glob('*.png')))
assert image.size == tuple(geometry['description']['texture_'+k] for k in ['width','height'])
names = set()
for b in geometry['bones']:
    assert b['name'] not in names and (b['name']=='root' or b['parent'] in names)
    names.add(b['name'])
    for cube in b['cubes']:
        u,v=cube['uv']
        w,h,d=cube['size']
        assert min(w,h,d)>0 and min(u,v)>=0 and u+2*(w+d)<=image.width and v+h+d<=image.height
clips = json.loads(next((assets/'animations').glob('*.json')).read_bytes())['animations']
assert set(clips)=={'idle','walk','hurt','death','slam','swing'}
for name,clip in clips.items():
    assert clip['bones'].keys() <= names
    assert clip['loop']==(name in ['idle','walk'])
java=(root/'src/main/java/dev/riftbound/FroststoneGuardian.java').read_text()
for name in ('swing','slam'):
    impact,end=map(int,re.search(name.upper()+r' = new Strike\((\d+), (\d+)',java).groups())
    assert clips[name]['animation_length']*20==end
    for bone in ('torso','right_arm'):
        assert str(impact/20) in clips[name]['bones'][bone]['rotation']
print('PASS deterministic resources, hierarchy, UV bounds, clips, impact and duration')
for arg in sys.argv[1:]:
    path=Path(arg)
    if path.suffix=='.jar':
        with zipfile.ZipFile(path) as jar:
            assert not jar.testzip()
            assert b'0.1.0-alpha' in jar.read('META-INF/mods.toml')
            assert not any('EncounterProbe' in key or key.startswith('software/bernie') for key in jar.namelist())
            assert b'dev/riftbound' in jar.read('dev/riftbound/Riftbound.class')
            for f in before:
                assert f.read_bytes()==jar.read(f.relative_to(assets.parents[1]).as_posix())
        print('PASS production archive',path)
    else:
        text=path.read_text(encoding='utf8',errors='replace')
        rows=[line.split('RIFT_DATA ')[1].split() for line in text.splitlines() if 'RIFT_DATA ' in line]
        playing=[r for r in rows if r[1].lower()=='survival']
        assert float(playing[0][2])>7 and min(float(r[2]) for r in playing)<3
        damage=[(float(a[3])-float(b[3]),int(b[5])) for a,b in zip(playing,playing[1:]) if float(a[3])>float(b[3])]
        print('Observed HP loss and synchronized frame:',damage)
        for loss,frame in [(6,11),(10,-21)]:
            assert any(d==loss and abs(f-frame)<=1 for d,f in damage)
        # Distinguish real attack poses from idle or gait playing over damage.
        assert any(5<=int(r[5])<=10 and float(r[8])>1.3 for r in playing), 'missing backswing'
        assert any(-18<=int(r[5])<=-13 and float(r[8])>2.3 for r in playing), 'missing overhead lift'
        assert any(-26<=int(r[5])<=-21 and float(r[9])<-.8 for r in playing), 'missing ground contact'
        assert any(int(r[6])>0 and int(r[7])==0 and float(r[9])>.12 for r in rows), 'missing recoil'
        assert any(int(r[7])>=13 and abs(float(r[12]))>1 for r in rows), 'missing fall'
        for col in range(8,13):
            values=[float(row[col]) for row in rows]
            assert max(values)-min(values)>.1
        assert 'RIFT_REMOVED' in text
        print('PASS client samples, pursuit, damage, motion and removal')
