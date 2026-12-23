import sys,json
from collections import deque
from pathlib import Path
src=Path('close-crafts/rechart-natural/read_map_persistence.py')
exec(src.read_text().split("d=root/'data")[0])
piece,=load('region',-18,82)['structures']['starts']['riftstrata:crimson_nest']['Children']
assert piece['rotation']=='NONE' and piece['pool_element']['location']=='riftstrata:world/corruption/nest_deep_0'
cache={}
def block(q):
 x,y,z=q;k=x>>4,z>>4
 if k not in cache:
  c=load('region',*k);assert c['Status']=='minecraft:full';cache[k]={r['Y']:r['block_states'] for r in c['sections'] if 'block_states' in r}
 a=cache[k][y>>4];p=a['palette'];bit=max(4,(len(p)-1).bit_length());i=(y%16)*256+(z%16)*16+x%16;n=64//bit
 return p[(a['data'][i//n]>>(bit*(i%n)))&((1<<bit)-1) if 'data'in a else 0]
def st(q):return block(q)['Name'].split(':')[-1]
def ladder(q):
 s=block(q);return s['Name']=='minecraft:ladder' and s['Properties']['waterlogged']=='false'
def clear(q):return st(q) in ('air','cave_air') or ladder(q)
def stable(q):
 x,y,z=q;return st((x,y-1,z)) in ('stone','dirt','grass_block','red_sandstone','cut_red_sandstone','smooth_red_sandstone','chiseled_red_sandstone','cobbled_deepslate','red_terracotta','deepslate','granite','andesite','mud_bricks','bricks','tuff','blackstone','red_nether_bricks') or ladder(q)
def valid(q):
 x,y,z=q
 return -288<=x<=-258 and -41<=y<=65 and 1314<=z<=1342 and clear(q) and clear((x,y+1,z)) and stable(q)
def edges(q):
 x,y,z=q
 for dx,dz in ((-1,0),(1,0),(0,-1),(0,1)):
  for dy in (0,1,-1):
   v=x+dx,y+dy,z+dz
   if valid(v) and (dy==0 or (clear((x,y+2,z)) if dy==1 else clear((v[0],y+1,v[2])))):
    yield v
 for dy in (1,-1):
  v=x,y+dy,z
  if valid(v) and (ladder(q) or ladder(v)):yield v
entry=(-274,64,1315);goal=(-273,-41,1327)
assert valid(entry) and valid(goal)
q=deque([entry]);parents={entry:None}
while q and goal not in parents:
 p=q.popleft()
 for v in edges(p):
  if v not in parents:parents[v]=p;q.append(v)
assert goal in parents,len(parents)
path=[];t=goal
while t is not None:path.append(t);t=parents[t]
path.reverse()
assert all(a in list(edges(b)) for a,b in zip(path,path[1:]))
for v in [path[0],path[-1],*filter(ladder,path[::10])]:
 print(v,block(v),file=sys.stderr)
end=load('region',goal[0]>>4,goal[2]>>4)
bio=[row['biomes'] for row in end['sections'] if row['Y']==goal[1]>>4][0]
idx=(goal[1]%16//4)*16+(goal[2]%16//4)*4+goal[0]%16//4; bits=max(1,(len(bio['palette'])-1).bit_length());n=64//bits
assert bio['palette'][(bio['data'][idx//n]>>(bits*(idx%n)))&((1<<bits)-1) if 'data' in bio else 0]=='riftstrata:crimson'
print(json.dumps({'source':str(root),'levelSha':sha(root/'level.dat'),'start':entry,'finish':goal,'points':path,'ladder_points':sum(map(ladder,path)),'floor_y_range':[min(y for x,y,z in path),max(y for x,y,z in path)],'footprint':sorted(cache),'piece':piece,'kind':'saved geometry only, no actual movement'},indent=2))
