"""Read only actual closed A/B world: Native piece starts, real materials and possible ordinary route."""
import pathlib,sys,json,gzip
r=pathlib.Path(sys.argv[1]); receipt=json.loads((r/'terminal.json').read_bytes())
assert receipt['exit']==0 and receipt['eof'] and not receipt['forced'] and len(receipt['four_saves'])==4
world=r/receipt['settings']['level-name'];sys.argv[1]=str(world)
d=pathlib.Path('close-crafts/rechart-natural/read_map_persistence.py')
exec(d.read_text().split("d=root/'data")[0])
level=NBT(gzip.decompress((world/'level.dat').read_bytes())).root()['Data']
assert level['WorldGenSettings']['seed']==receipt['seed']
chunks={}
cx,cz=receipt['root']
for z in range(cz-1,cz+2):
 for x in range(cx-1,cx+2):
  try:
   ch=load('region',x,z)
  except (AssertionError,FileNotFoundError):continue
  chunks[x,z]=ch
saved=world/'data/chunks.dat'
forced=NBT(gzip.decompress(saved.read_bytes())).root()['data'].get('Forced',[]) if saved.is_file() else []
assert not forced,forced
assert (cx,cz) in chunks and chunks[cx,cz]['Status']=='minecraft:full'
st=chunks[cx,cz]['structures']['starts']['riftstrata:crimson_nest']
def cell(x,y,z):
 try:secs=chunks[x>>4,z>>4]['sections']
 except KeyError:return 'unknown'
 if chunks[x>>4,z>>4]['Status']!='minecraft:full':return 'not_full'
 for sec in secs:
  if sec['Y']!=y>>4:continue
  if 'block_states' not in sec:return 'unknown'
  s=sec['block_states'];pal=s['palette'];n=max(4,(len(pal)-1).bit_length());idx=(y%16)*256+(z%16)*16+x%16
  return pal[(s['data'][idx//(64//n)]>>(n*(idx%(64//n))))&((1<<n)-1) if 'data' in s else 0]['Name']
 return 'unknown'
rows=[]
for row in st['Children']:
 name=row['pool_element']['location']
 active='mouth_' in name
 b=row['BB']; rec={'location':name,'rotation':row['rotation'],'bounds':b}
 if active:
  palette={}
  for y in range(b[1],b[4]+1):
   for x in range(b[0],b[3]+1):
    for z in range(b[2],b[5]+1):
     k=cell(x,y,z);palette[k]=palette.get(k,0)+1
  rec['actual_palette']=palette
 rows.append(rec)
report={'seed':receipt['seed'],'forced':forced,'full':[x for x,c in chunks.items() if c['Status']=='minecraft:full'],'children':rows,'cold_actual':True}
print(json.dumps(report,sort_keys=True,indent=2))
if receipt['arm']=='B' and not any('mouth_' in x['location'] for x in rows):raise SystemExit(2)
