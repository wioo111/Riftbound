"""Extract only unchanged Far Rift data from the frozen complete candidate."""
from pathlib import Path
from hashlib import sha256
import json,zipfile
D=Path(__file__).resolve().parent
J=D.parent/'qa-integrated-20261223/offline-359395f7-full/riftstrata-0.19.1-candidate-complete.jar'
assert sha256(J.read_bytes()).hexdigest()=='a8959cc7185472396d597cf822f355a20c62c6a9300314cdb62ac28a08653b92'
prefix=('dimension/','dimension_type/','worldgen/','tags/worldgen/biome/','structures/')
pack=D/'exact-pack';pack.mkdir()
entries={}
with zipfile.ZipFile(J) as z:
 for name in z.namelist():
  if not name.startswith('data/riftstrata/') or name.endswith('/'):continue
  rel=name.removeprefix('data/riftstrata/')
  if 'far_rift' not in rel or not rel.startswith(prefix):continue
  p=pack/name;p.parent.mkdir(parents=True,exist_ok=True)
  data=z.read(name);p.write_bytes(data);entries[name]=sha256(data).hexdigest()
for key in ('lost_shipyard_ruptured','whale_skeleton_fractured','starlit_observatory_screened','collapsed_palace_gallery','deck_courtyard'):
 assert sum(s.endswith('/'+key+'.nbt') for s in entries)==1,key
(pack/'pack.mcmeta').write_text('{"pack":{"pack_format":15,"description":"Private exact Far Rift discovery resources"}}\n')
(D/'exact-pack.json').write_text(json.dumps(entries,indent=2,sort_keys=True)+'\n')
print('VAR68_FILTER_EXACT',len(entries))
