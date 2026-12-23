from pathlib import Path
import sys,subprocess,json
d=Path(__file__).resolve().parent
tools=Path('/workspace/scratch/8b668d397669/qa-repo/tools')
sys.path[:0]=[str(tools/'world'),str(tools/'fixtures'/'far_rift_life')]
from collect_saved_population import read_chunk
from scout_landforms import sample
root=Path(sys.argv[1]);hits=[];examined=0
for x0,z0,x1,z1 in [(7,23,13,29),(-10,23,-4,29)]:
 for x in range(x0,x1+1):
  for z in range(z0,z1+1):
   c=read_chunk(root/'region',x,z)
   if c is None or c.get('Status') not in ('full','minecraft:full'):continue
   examined+=1
   names={s['Name'] for sec in c['sections'] for s in sec.get('block_states',{}).get('palette',[])}
   if not {'minecraft:calcite','minecraft:shroomlight','minecraft:tuff','minecraft:amethyst_block','minecraft:amethyst_cluster'}<=names:continue
   for h in sample(c):
    cmd=[sys.executable,str(d.parent/'cold-mouth.py'),str(root),*[str(h[k]) for k in ('x','y','z','facing')]]
    a=subprocess.run(cmd,capture_output=True,text=True)
    hits.append(dict(h,geometry_status=a.returncode,geometry=json.loads(a.stdout) if a.returncode==0 else None))
print(json.dumps(dict(full=examined,hits=hits,fan_confirmed=sum(x['variant']=='fan' and x['geometry_status']==0 for x in hits)),indent=2))
