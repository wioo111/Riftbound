from pathlib import Path
import sys,gzip,json
sys.path.insert(0,'/workspace/scratch/8b668d397669/qa-repo/tools/fixtures/far_rift_life')
from collect_saved_population import nbt_lite,read_chunk,Terrain,palette
for p in map(Path,sys.stdin.read().splitlines()):
 try:
  lv=nbt_lite(gzip.decompress((p/'level.dat').read_bytes()))
  if lv['Data']['WorldGenSettings']['seed']!=12001:continue
  t=Terrain(read_chunk(p/'region',0,191))
  start=t.raw['structures']['starts']['riftstrata:ancient_waystation']
  a=start['Children'][0]
  def b(x,y,z):return palette(t.section[y//16]['block_states'],(y%16)*256+(z%16)*16+x%16,4)
  print(json.dumps({'save':str(p), 'full':t.full,'anchor':[a.get(x) for x in ('PosX','PosY','PosZ','rotation')],'asset':a['pool_element']['location'],'gap':b(11,90,3063),'torch':b(11,90,3062),'lamp':b(11,91,3062),'support':b(11,89,3062)}))
 except (OSError,TypeError,KeyError,AssertionError,IndexError,AttributeError):pass
