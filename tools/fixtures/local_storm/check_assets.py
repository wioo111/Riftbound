"""Verify stock lookup IDs and generated resource reproducibility; does not run Forge gameplay."""
import hashlib, json, os, pathlib, subprocess, sys
from PIL import Image

root=pathlib.Path(__file__).resolve().parents[3]
assets=root/'src/main/resources/assets/riftstrata'
def load(p): return json.loads(p.read_text(encoding='utf-8'))
main=load(assets/'models/item/storm_compass.json')
assert len(main['overrides'])==31
assert [row['predicate']['angle'] for row in main['overrides']]==[i/32 for i in range(1,32)]
files=[assets/'models/item/storm_compass.json',assets/'models/item/charged_prism.json',
       assets/'textures/item/charged_prism.png']
sha=set()
for i in range(32):
    tex=assets/f'textures/item/storm_compass_{i:02d}.png'
    model=assets/f'models/item/storm_compass_{i:02d}.json'
    assert load(model)['textures']['layer0']==f'riftstrata:item/storm_compass_{i:02d}'
    with Image.open(tex) as image: assert image.size==(16,16) and image.getbbox()
    sha.add(hashlib.sha256(tex.read_bytes()).hexdigest())
    files.extend([tex,model])
assert len(sha)>=24
before={p:p.read_bytes() for p in files}
subprocess.run([sys.executable,str(root/'tools/crafts_4_assets.py')],check=True,
               env=dict(os.environ,PYTHONDONTWRITEBYTECODE='1'))
assert all(p.read_bytes()==data for p,data in before.items())
loot=load(root/'src/main/resources/data/riftstrata/loot_tables/entities/the_destroyer.json')['pools']
assert [p['entries'][0]['name'] for p in loot]==['riftstrata:destroyer_prism','riftstrata:charged_prism']
assert loot[0]['entries'][0]['functions'][0]['count']==3
locale=load(root/'tools/crafts_4_locales.json')
assert locale['zh_cn'].keys()==locale['en_us'].keys()
source='\n'.join(p.read_text(encoding='utf-8') for p in (root/'src/main/java/dev/riftstrata/world/storm').glob('*.java'))
assert '"angle"' in source and '"storm_compass"' in source and '"charged_prism"' in source
print(f'CRAFTS 04 asset checks PASS: {len(files)} reproducible files, {len(sha)} unique needle images, {len(locale["zh_cn"])} bilingual keys')
