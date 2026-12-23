from pathlib import Path
import io,struct,gzip,zlib,functools,hashlib,math,json,collections
q=Path(__file__).resolve().parent.parent;ws=q.parent
parser=(q/'native-cave-route-readback.py').read_text()
donors=[
(948123,ws/'qa-route271-gui/CrimsonB-849647-948123/Route271'),
(12001,ws/'qa-route271-gui/lost-village-specific-candidate/native-fixture/run-12042-cursed-A/LostChart271Synthetic'),
(735,ws/'qa-route271-gui/lost-village-specific-candidate/declining273-r2/run-crypt273-A/LostChart271Synthetic'),
(12001,ws/'qa-landform61-guard-worker/B-12001-glade-seep-r2/Landform61Synthetic'),
(2029,ws/'qa-route271-gui/R7-natural-work-2029/Village278Synthetic')]
biomes={'minecraft:river','minecraft:frozen_river','minecraft:swamp','minecraft:mangrove_swamp','minecraft:beach'}
dirs=[(1,0),(-1,0),(0,1),(0,-1)]
air={'minecraft:air','minecraft:cave_air','minecraft:void_air'}
solid={'minecraft:stone','minecraft:grass_block','minecraft:dirt','minecraft:coarse_dirt','minecraft:podzol','minecraft:mud','minecraft:sand','minecraft:red_sand','minecraft:gravel','minecraft:clay','minecraft:terracotta','minecraft:packed_mud','minecraft:snow_block','minecraft:deepslate','minecraft:rooted_dirt','minecraft:cobblestone','minecraft:sandstone','minecraft:red_sandstone','minecraft:andesite','minecraft:diorite','minecraft:granite','minecraft:calcite','minecraft:tuff'}
previous2029=[(1322,-1828),(-1390,814),(578,-1732),(1350,-1824),(2108,-2948),(-3216,1836),(2574,1458),(-2690,-3894),(3376,-504),(582,-1758),(226,-1986),(-288,200),(82,-2496),(-1612,384),(640,-1740),(50,-88)]
out=[]
for seed,donor in donors:
 ns={'io':io,'struct':struct,'gzip':gzip,'zlib':zlib,'lru_cache':lambda maxsize:functools.lru_cache(maxsize=min(maxsize,48)),'LEVEL':donor}
 exec(parser[parser.index('def nbt'):parser.index('# Geometry proof')],ns);chunk=ns['chunk'];state=ns['state']
 assert ns['nbt'](gzip.decompress((donor/'level.dat').read_bytes()))['Data']['WorldGenSettings']['seed']==seed
 keys=set()
 for f in donor.joinpath('region').glob('*.mca'):
  rx,rz=map(int,f.stem.split('.')[1:]);header=f.open('rb').read(4096)
  for i in range(1024):
   if any(header[i*4:i*4+3]):keys.add((rx*32+(i%32),rz*32+i//32))
 def packed(v,i,b):return(v[i//(64//b)]>>((i%(64//b))*b))&((1<<b)-1)
 def height(c,x,z):
  h=c.get('Heightmaps',{}).get('WORLD_SURFACE')
  return packed(h,(z&15)*16+(x&15),9)-64 if h else -300
 def biome(c,x,y,z):
  s=next((v.get('biomes') for v in c.get('sections',[]) if v['Y']==y>>4),None)
  if not s:return None
  p=s['palette'];return p[0]if len(p)==1 else p[packed(s['data'],((y&15)//4)*16+((z&15)//4)*4+(x&15)//4,max(1,(len(p)-1).bit_length()))]
 def full(x,z):
  c=chunk('region',x>>4,z>>4);return c if c and c['Status']=='minecraft:full' else None
 def dry(x,y,z):return full(x,z) and state(x,y,z) in air and state(x,y+1,z) in air and state(x,y-1,z) in solid
 def shallow(x,y,z):return full(x,z) and state(x,y,z)=='minecraft:water' and state(x,y+1,z)in air and state(x,y-1,z)in solid
 def near(x,y,z):return any(shallow(x+dx,y+d,z+dz)for dx,dz in dirs for d in (0,-1))
 accepted=[];anchors=[];visitedFull=0;potentialChunks=0
 for cx,cz in sorted(keys):
  c=chunk('region',cx,cz)
  if not c or c.get('Status')!='minecraft:full':continue
  visitedFull+=1
  # ONLY sections with a registered biome at near-surface elevations can host this shoreline mob.
  if not any(biomes.intersection(v.get('biomes',{}).get('palette',[])) for v in c.get('sections',[]) if 2<=v['Y']<=6):continue
  potentialChunks+=1
  for dx in range(16):
   for dz in range(16):
    x,z=cx*16+dx,cz*16+dz;y=height(c,x,z)
    if y<32 or y>111 or not dry(x,y,z):continue
    b=biome(c,x,y,z)
    if b in biomes:
     old=near(x,y,z);new=not old and any(dry(x+ax,y,z+az)and near(x+ax,y,z+az)for ax,az in dirs)
     if old or new:accepted.append((x,y,z,b,'one'if old else'two'))
    if dx%4==2 and dz%4==2:anchors.append((x,y,z,b))
 print('INDEX',seed,str(donor),'FULL',visitedFull,'registeredNearSurfaceChunks',potentialChunks,'eligible',len(accepted),flush=True)
 # Rank direct saved anchors by actual density within native 24–128 exclusion annulus; record inner 64 separately.
 ranks=[]
 for x,y,z,b in anchors:
  if seed==2029 and any((x-a)**2+(z-c)**2<256**2 for a,c in previous2029):continue
  rows=[v for v in accepted if 26**2<=(v[0]-x)**2+(v[1]-y)**2+(v[2]-z)**2<=100**2]
  inner=[v for v in rows if (v[0]-x)**2+(v[1]-y)**2+(v[2]-z)**2<=64**2]
  if inner:ranks.append(dict(pos=[x,y,z],biome=b,inner=len(inner),outer=len(rows),one=sum(v[4]=='one'for v in inner),two=sum(v[4]=='two'for v in inner)))
 ranks.sort(key=lambda r:(r['inner'],r['outer']),reverse=True)
 selected=[]
 for r in ranks:
  if all((r['pos'][0]-v['pos'][0])**2+(r['pos'][2]-v['pos'][2])**2>=256**2 for v in selected):selected.append(r)
  if len(selected)>=5:break
 print('SELECTED',selected,flush=True)
 out.append(dict(seed=seed,world=str(donor),full=visitedFull,potentialBiomeChunks=potentialChunks,eligibleTotal=len(accepted),accepted=accepted,selected=selected))
(q/'drowner-shore-fix/index-new-shore-v5.json').write_text(json.dumps(out,indent=2))
