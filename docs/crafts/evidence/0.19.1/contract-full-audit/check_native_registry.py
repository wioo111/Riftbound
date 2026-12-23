from pathlib import Path
import struct,zlib,gzip,io,json
root=Path('close-crafts/brush/run-brush-12001/CloseBrushSynthetic')
class NBT:
 def __init__(self,b):self.f=io.BytesIO(b)
 def read(self,fmt):return struct.unpack('>'+fmt,self.f.read(struct.calcsize('>'+fmt)))[0]
 def s(self):return self.f.read(self.read('H')).decode('utf-8','replace')
 def payload(self,t):
  if t in [1,2,3,4,5,6]:return self.read({1:'b',2:'h',3:'i',4:'q',5:'f',6:'d'}[t])
  if t==7:return self.f.read(self.read('i'))
  if t==8:return self.s()
  if t==9:
   u=self.read('B');return [self.payload(u) for _ in range(self.read('i'))]
  if t==10:
   a={}
   while (u:=self.read('B')):k=self.s();a[k]=self.payload(u)
   return a
  if t in [11,12]:return [self.read('i' if t==11 else 'q') for _ in range(self.read('i'))]
  raise ValueError(t)
 def root(self):
  t=self.read('B');_=self.s();return self.payload(t)
import zipfile,sys
p=Path('close-crafts/brush/run-natural-winning-ice-v2-735/CloseBrushSynthetic/level.dat')
if len(sys.argv)>1:
 snap=json.loads(Path(sys.argv[1]).read_text());items=set(snap['items']);potions=set(snap['potions'])
else:
 n=NBT(gzip.decompress(p.read_bytes())).root()['fml']['Registries']
 items={x['K'] for x in n['minecraft:item']['ids']};potions={x['K'] for x in n['minecraft:potion']['ids']}
z=zipfile.ZipFile('qa-repo/artifacts/riftstrata-0.19.1-complete.jar')
ingredients=set();results=set();loot=set()
def ing(v):
 if isinstance(v,list):
  for a in v:ing(a)
 elif isinstance(v,dict) and 'item' in v:ingredients.add(v['item'])
def collect(v):
 if isinstance(v,list):
  for a in v:collect(a)
 elif isinstance(v,dict):
  if v.get('type')=='minecraft:item':loot.add(v['name'])
  for x in v.values():collect(x)
for n in z.namelist():
 if n.startswith('data/riftstrata/recipes/') and n.endswith('.json'):
  x=json.loads(z.read(n))
  for k in ('ingredients','ingredient','template','base','addition'):
   if k in x:ing(x[k])
  for k in x.get('key',{}).values():ing(k)
  if 'result' in x:
   out=x['result'];results.add(out if isinstance(out,str) else out['item'])
 if '/loot_tables/' in n and n.endswith('.json'):collect(json.loads(z.read(n)))
missing=(ingredients|results)-items
print('all recipe unique item inputs',len(ingredients),'outputs',len(results),'missing',sorted(missing));assert not missing
dynamic=sorted(x for x in ingredients if x.startswith('riftstrata:') and x not in results and x not in loot)
print('mod inputs no recipe output or direct loot table',dynamic)
assert set(dynamic)=={'riftstrata:'+x for x in ('fallen_star','raw_crab','raw_eel','raw_shark','raw_venison','rock_shell_fragment','rusted_iron_parts','scrap_copper_parts')}
present=all('riftstrata:'+x in potions for x in ['mana','mana_regeneration','mana_expansion','spirit_sight','warmth','steadfast','hunter_sight','purity','deep_dive','blood_fury'])
print('base potion IDs present',present);assert present
