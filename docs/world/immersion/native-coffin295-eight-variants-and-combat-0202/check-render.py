"""Independent actual real post-render UUID, chosen resource and screenshot audit; no new pixels."""
from pathlib import Path
import json,re,hashlib,uuid
d=Path(__file__).resolve().parent;log=d/'client-console.log';expected=json.loads((d/'expected-textures.json').read_text())
text=log.read_text(errors='replace');matches=re.findall(r'COFFIN295_RENDER_POST uuid=([0-9a-f-]+) mask=(\d+) texture=riftstrata:([^ ]+) resourceSHA=([0-9a-f]{64}) sealTipHidden=(true|false) lidChipHidden=(true|false) actualPost=true',text)
by={int(m[1]):m for m in matches};assert len(matches)==len(by)==8
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
rows=[]
for i in range(8):
 m=by[i];uid=uuid.UUID(f'29500000-0000-4000-8000-00000000000{i}');assert m[0]==str(uid) and uid.int&7==i
 key='textures/entity/coffin_revenant'+('' if i==0 else '_ash' if i==1 else f'_variant_{i}')+'.png'
 assert m[2]==key and m[3]==expected[key] and (m[4]=='true')==bool(i&2) and (m[5]=='true')==bool(i&4),m
 img=d/'screenshots'/f'native-coffin-v{i}-front.png';assert img.is_file()
 rows.append(dict(uuid=str(uid),mask=i,resource=key,resource_sha=m[3],seal_tip_hidden=m[4],lid_chip_hidden=m[5],actual_screenshot_sha=sha(img)))
lid=[s for s in text.splitlines() if 'COFFIN295_LID_POST' in s]
print(json.dumps(dict(scope='actual post-render proof and native screenshot file presence; visual inspection remains required; no natural or dynamic combat claim',raw_sha=sha(log),variants=rows,actual_lid_samples=len(lid)),indent=2))
