from pathlib import Path
import json,hashlib,collections
s=Path('/tmp/rift19-tomb-reward/find_known_tombs.py').read_text();exec(s[:s.index('answer=[]')])
root=Path('/tmp/rift19-yard-native/native-12001-yard1/Natural61Private');cache={}
def b(x,y,z):
 k=x>>4,z>>4
 if k not in cache:cache[k]=read(root,x,z)
 c=cache[k];assert c['Status']=='minecraft:full',k
 sec=next(i for i in c['sections'] if i['Y']==y>>4);p=sec['block_states']['palette'];v=sec['block_states'].get('data');bits=max(4,(len(p)-1).bit_length());count=64//bits;i=(y%16)*256+(z%16)*16+x%16
 return p[(v[i//count]>>(i%count*bits))&((1<<bits)-1) if v else 0]['Name'].split(':')[-1]
def safe(p):
 x,y,z=p
 return b(x,y,z)==b(x,y+1,z)=='air' and b(x,y-1,z) in {'deepslate_bricks','deepslate_tiles','cut_copper','cobbled_deepslate','white_wool','yellow_wool','polished_deepslate','deepslate','chiseled_deepslate','ochre_froglight','stone','andesite','diorite','granite','tuff','dirt','grass_block'}
# Restrict to actual root/children geometry, no alternate outside/natural tunnels.
def inside(p):
 x,y,z=p
 return y in (107,108) and ((-3518<=x<=-3504 and -2400<=z<=-2376) or(-3503<=x<=-3493 and -2401<=z<=-2393) or(-3529<=x<=-3519 and -2383<=z<=-2375))
def bfs(a,bp):
 assert safe(a) and safe(bp),(a,bp)
 todo=collections.deque([a]);prev={a:None}
 while todo:
  p=todo.popleft()
  if p==bp:
   path=[]
   while p is not None:path.append(p);p=prev[p]
   return path[::-1]
  x,y,z=p
  for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
   for dy in (0,-1,1):
    t=x+dx,y+dy,z+dz
    if t in prev or not inside(t) or not safe(t):continue
    if dy==1 and b(x,y+2,z)!='air':continue
    if dy==-1 and b(t[0],t[1]+2,t[2])!='air':continue
    prev[t]=p;todo.append(t)
 raise Exception((a,bp,'no path'))
# Forge central lane xlocal4. Walk through original threshold from root.
a=(-3505,108,-2397);fs=(-3496,108,-2397);fb=(-3495,108,-2396)
# court entry x=-3519,z=-2379, cache west of short wall; approach on actual copper.
courtEntry=(-3520,108,-2379);courtStand=(-3525,108,-2381)
paths={
 'forge':bfs(a,fs),'forgeLoot':bfs(fs,fb),
 'rootToCourt':bfs(a,courtEntry),'court':bfs(courtEntry,courtStand)
}
data={'site':str(root),'paths':paths,'sizes':{k:len(v)for k,v in paths.items()},'natural_seed':12001}
print(json.dumps(data,indent=2))
manifest={p.relative_to(root).as_posix():hashlib.sha256(p.read_bytes()).hexdigest() for p in sorted(root.rglob('*'))if p.is_file() and p.name!='session.lock'}
Path(__file__).with_name('donor-manifest.json').write_text(json.dumps(manifest,indent=2)+'\n')
