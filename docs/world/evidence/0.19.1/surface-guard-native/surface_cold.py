AIR={'minecraft:air','minecraft:cave_air','minecraft:void_air'}
SOIL={'minecraft:'+n for n in ('grass_block','dirt','coarse_dirt','podzol','moss_block')}
ROCK={'minecraft:'+n for n in ('stone','deepslate','tuff','andesite','diorite','granite','sandstone','red_sandstone','terracotta')}
def state(t,x,y,z):
 s=t.section.get(y//16,{}).get('block_states')
 return palette(s,(y%16)*256+(z%16)*16+x%16,4) if s else {'Name':'minecraft:air'}
def shape(label):
 if label=='obsidian':
  q={(x,0,z):'minecraft:basalt' for x in range(-3,4) for z in (-3,3)}
  q.update({(x,0,z):'minecraft:blackstone' for x in range(-3,4) for z in (-2,2)})
  q.update({(x,y,z):'minecraft:obsidian' for x in range(-3,4) for z in (-2,2) for y in range(1,2+(x+(1 if z>0 else -1))%3)})
  assert len(q)==57;return q
 q={}
 for x,z,f in ((-3,-3,1),(3,-2,1),(0,3,-1)):
  for y in range(3):q[x,y,z]='minecraft:oak_log'
  q[x,1,z+f]='minecraft:shroomlight'
  for u,v in ((0,0),(1,0),(-1,0),(0,1),(0,-1)):q[x+u,3,z+v]='minecraft:azalea_leaves'
  q[x,4,z]='minecraft:azalea_leaves'
 assert len(q)==30;return q
def wooded(p):return p in SOIL
def rock(p):return p in ROCK or p.endswith('_terracotta')
def stable(name,below):return rock(name) or name in ('minecraft:red_sand','minecraft:sand') and rock(below)
def read_site(site):
 label,cx,cz,x,y,z=site
 chunks={k:Terrain(read_chunk(world/'region',*k)) for k in area(cx,cz)}
 assert all(t.full for t in chunks.values()),(label,[k for k,t in chunks.items() if not t.full])
 center=chunks[cx,cz];want=shape(label)
 def get(dx,dy,dz,yy):
  a,b=x+dx,z+dz
  return state(chunks[a>>4,b>>4],a,yy+dy,b)
 rows=[]
 for yy in range(y-3,y+4):
  values={k:get(*k,yy) for k in want}
  matched=sum(v['Name']==want[k] and (want[k]!='minecraft:azalea_leaves' or v.get('Properties',{}).get('persistent')=='true') for k,v in values.items())
  rows.append((matched,yy,values))
 matched,yy,values=max(rows,key=lambda a:(a[0],-abs(a[1]-y)))
 ds=range(-1,2) if label=='obsidian' else range(2)
 route={};reached=(7 if label=='obsidian' else 3)
 for dx in range(-4,5):
  safe=0
  for i,dz in enumerate(ds):
   a={str(dy):get(dx,dy,dz,yy) for dy in (-2,-1,0,1)}
   support=a['-1']['Name'];below=a['-2']['Name']
   has=(stable(support,below) if label=='obsidian' else wooded(support)) and all(a[str(j)]['Name'] in AIR or (label=='obsidian' and a[str(j)]['Name']=='minecraft:dead_bush' and a[str(j)].get('Properties',{}).get('waterlogged','false')=='false') for j in (0,1))
   if has:safe|=1<<i
   route[f'{dx},{dz}']=a
  if label=='obsidian':
   if safe!=7:reached=0
  else:
   reached&=safe
   if reached and safe==3:reached=3
 info=center.raw.get('structures',{})
 return dict(kind=label,origin=[x,yy,z],target_y=y,biome=center.biome(x,yy,z),full=len(chunks),matched=matched,expected=len(want),dry_reciprocal=bool(reached),route=route,shape={','.join(map(str,k)):v for k,v in sorted(values.items())},start_keys=sorted(info.get('starts',{})),reference_keys=sorted(info.get('References',info.get('references',{}))))
proof=[read_site(site) for site in SITES]
(case/'cold.json').write_text(json.dumps(proof,indent=2));print(json.dumps([{k:v for k,v in p.items() if k not in ('route','shape')} for p in proof],indent=2))
def positive(p):
 host=('minecraft:badlands','minecraft:eroded_badlands','minecraft:wooded_badlands') if p['kind']=='obsidian' else ('minecraft:dark_forest','minecraft:old_growth_pine_taiga')
 return p['matched']==p['expected'] and p['dry_reciprocal'] and p['biome'] in host
if arm=='B':
 a=json.loads((home/'native-A/cold.json').read_text())
 for old,now in zip(a,proof):
  assert positive(old) and positive(now),(old['kind'],old['matched'],now['matched'],old['dry_reciprocal'],now['dry_reciprocal'])
  for k in ('origin','biome','shape','route','start_keys','reference_keys'):
   assert old[k]==now[k],(old['kind'],k)
 print('SURFACE_AB_NATURAL_PASS actual fixed 57+30 typed states and reciprocal dry corridors exactly equal')
