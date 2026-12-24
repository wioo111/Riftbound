from pathlib import Path
from zipfile import ZipFile
import hashlib,json,sys
from tomllib import loads
h=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
def get(p):
 with ZipFile(p) as z:
  assert z.testzip() is None and len(z.namelist())==len(set(z.namelist()))
  return {n:z.read(n) for n in z.namelist()}
base=Path('/tmp/rift-final-production-build/8f4f4d9b9d6a791e559667c99647e45e3472562d9a2401449c72d75d3a35923c/riftstrata-0.20.0-complete.jar')
hound=Path('/tmp/rift-hound-alarm-private/qa/build/PRIVATE-hound-alarm-complete.jar')
nook=Path('/workspace/scratch/8b668d397669/qa-reading-nook-restore-ready/PRIVATE-reading-nook-overlay-54805.jar')
assert h(base)=='54805db600e592e626e5ea0e66023682d00a904b96d5c282c793027896eb16bf'
assert h(hound)=='34273e1c8001d2904cf2cdada28e981e9c99b87c8bd464a3d71b29b28d6821d7'
assert h(nook)=='aa6027f02ded6747c8abbca3eb2629328d28776936425d07690ba65c8c299542'
final=Path(sys.argv[1]); x,b,n,f=map(get,(base,hound,nook,final))
hc={'assets/riftstrata/animations/rift_hound.animation.json','assets/riftstrata/geo/rift_hound.geo.json','assets/riftstrata/geo/rift_hound_alt.geo.json','dev/riftstrata/world/riftlife/RiftHound$RiftPounceGoal.class','dev/riftstrata/world/riftlife/RiftHound.class'}
nc={'data/riftstrata/worldgen/template_pool/ancient/city.json'};na={'data/riftstrata/structures/ancient/library_reading_nook.nbt'}
assert set(x)==set(b) and {k for k in x if x[k]!=b[k]}==hc
assert set(n)-set(x)==na and not set(x)-set(n) and {k for k in x if x[k]!=n[k]}==nc
expect=x|{k:b[k] for k in hc}|{k:n[k] for k in nc|na}
assert set(f)==set(expect)
changed={k for k in expect if expect[k]!=f[k]}
assert changed<= {'META-INF/MANIFEST.MF','META-INF/mods.toml','pack.mcmeta'},changed
for k in changed:
 assert expect[k].replace(b'0.20.0',b'0.20.1')==f[k],k
assert loads(f['META-INF/mods.toml'].decode())['mods'][0]['version']=='0.20.1'
print(json.dumps({'passed':True,'base':h(base),'hound_actual_overlay':h(hound),'nook_actual_overlay':h(nook),'final':h(final),'members':len(f),'changed_tests':sorted(hc|nc),'new':sorted(na),'version_only':sorted(changed),'all_tested_merge_bytes_exact':True},indent=2))
