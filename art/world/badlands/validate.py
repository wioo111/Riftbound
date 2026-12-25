"""Read back the actual templates and placement queue. No imports from the writer."""
import gzip, struct, io, re
from pathlib import Path
from world import V, pal, tables, loot, zones, mobs, np
base=Path('devpack/data/badlands_test')
def template(file):
 f=io.BytesIO(gzip.decompress(file.read_bytes()))
 def take(t):return struct.unpack(t,f.read(struct.calcsize(t)))[0]
 def string():return f.read(take('>H')).decode('utf8')
 def data(kind):
  if kind==1:return take('>b')
  if kind==3:return take('>i')
  if kind==8:return string()
  if kind==9:
   t=take('>B');n=take('>i')
   if t==3 and n==3:return struct.unpack('>iii',f.read(12))
   return [data(t) for _ in range(n)]
  if kind==10:
   d={}
   while (tc:=take('>B')):
    name=string();assert name not in d
    d[name]=data(tc)
   return d
  raise ValueError((file,kind))
 assert take('>B')==10 and string()==''
 root=data(10);assert not f.read()
 return root
def decode(p):
 name=p['Name'].removeprefix('minecraft:')
 props=p.get('Properties',{})
 return pal.index(name+(':'+','.join(k+'='+v for k,v in props.items()) if props else ''))
def read_all():
 volume=np.zeros_like(V);i=0;count=0;chests={};seen=set()
 while True:
  lines=(base/'functions/stage'/('p%d.mcfunction'%i)).read_text().splitlines()
  head=lines[0].split()
  assert head[-6:-4]==['place','template']
  name=head[-4].split(':')[1];assert name not in seen;seen.add(name)
  ox,oy,oz=map(int,head[-3:]);oy-=64
  doc=template(base/'structures'/(name+'.nbt'))
  assert doc['DataVersion']==3465 and doc['entities']==[]
  sx,sy,sz=doc['size']
  ids=[decode(n) for n in doc['palette']]
  for block in doc['blocks']:
   i1,j1,k1=block['pos']
   assert 0<=i1<sx and 0<=j1<sy and 0<=k1<sz
   q=(i1+ox,k1+oz,j1+oy)
   assert volume[q]==0
   volume[q]=ids[block['state']];count+=1
   if 'nbt' in block:
    t=block['nbt']
    assert t['id']=='minecraft:chest'
    if q in tables:assert t['LootTable']==tables[q] and 'Items' not in t
    else:
     assert [(r['id'].split(':')[1],r['Count']) for r in t['Items']]==loot[q]
     assert [r['Slot'] for r in t['Items']]==list(range(len(loot[q])))
    chests[q]=t
  i+=1
  if 'complete set value' in lines[-1]:break
  assert ('schedule function badlands_test:stage/p%d '%i) in lines[-1]
 assert seen=={p.stem for p in (base/'structures').glob('*.nbt')}
 assert chests.keys()==loot.keys()
 assert np.array_equal(volume,V)
 assert np.array_equal(volume,np.fromfile('grid.bin',dtype='uint16').reshape(V.shape))
 assert Path('palette.txt').read_text().splitlines()==pal
 print(f'{i} template files read, {count} non-air voxels, {len(chests)} chests, no differences between model, render volume and placement queue')
def events():
 watch=(base/'functions/watch.mcfunction').read_text()
 actual=[]
 for key,(box,spawns) in zones.items():
  assert watch.count('run function badlands_test:event/'+key+'\n')==1
  rows=(base/'functions/event'/(key+'.mcfunction')).read_text().splitlines()
  assert ('pending.'+key+' set value 1b') in rows[0]
  rows=(base/'functions/spawn'/(key+'.mcfunction')).read_text().splitlines()
  for row in rows:
   if ' run summon ' not in row:continue
   assert 'unless entity @a[gamemode=survival,distance=..4]' in row and row.count(' if block ')==4
   cmd,entity,x,y,z,tags=row.split(' run ',1)[1].split(' ',5)
   assert cmd=='summon' and entity.startswith('riftstrata:') and 'badlands_'+key in tags
   actual.append([entity.split(':')[1],int(float(x)),int(float(z)),int(y)-64])
 assert actual==mobs
 print(len(zones),'zone functions,',len(actual),'encounter positions match')
if __name__=='__main__':
 events();read_all()
