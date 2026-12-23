"""Finite exact recipe ingredient overlap audit across actual shipped resources and vanilla 1.20.1."""
import glob,json,pathlib,zipfile,collections,functools
root=pathlib.Path('qa-repo')
paths=[glob.glob('qa-common/forge-server/libraries/net/minecraft/server/*/*-extra.jar')[0],glob.glob('qa-common/forge-server/libraries/net/minecraftforge/forge/*/*-server.jar')[0],str(root/'artifacts/riftstrata-0.19.1-complete.jar')]
recipes={};tags={};unsupported=[]
for path in paths:
 with zipfile.ZipFile(path) as z:
  for n in z.namelist():
   if not n.endswith('.json') or not n.startswith('data/'):continue
   a=n.split('/')
   if len(a)<4:continue
   ns=a[1]
   if a[2]=='recipes':
    key=ns+':'+('/'.join(a[3:]))[:-5];recipes[key]=json.loads(z.read(n))
   if a[2:4]==['tags','items']:
    key=ns+':'+('/'.join(a[4:]))[:-5];d=json.loads(z.read(n))
    if d.get('replace') or key not in tags:tags[key]=[]
    tags[key]+=d.get('values',[])
def ns(x):return x if ':' in x else 'minecraft:'+x
@functools.lru_cache(None)
def expand(t):
 vals=set()
 for v in tags.get(t,[]):
  if isinstance(v,dict):v=v['id']
  if v.startswith('#'):
   if v[1:]!=t:vals.update(expand(ns(v[1:])))
  else:vals.add(ns(v))
 return frozenset(vals)
def ingr(v):
 if isinstance(v,list):return frozenset().union(*(ingr(x) for x in v))
 if isinstance(v,dict):
  if 'item' in v:return frozenset([ns(v['item'])])
  if 'tag' in v:return expand(ns(v['tag']))
 return frozenset()
def kind(r):
 t=r['type'].split(':')[-1]
 return 'blasting' if t=='blast_stack' else 'smithing' if t in ['crafts_imbue','smithing_transform','smithing_trim'] else 'crafting' if t in ['crafting_shaped','crafting_shapeless'] else t
def options(k,r):
 if k=='crafting':
  if 'pattern'in r:
   shape=tuple(tuple(ingr(r['key'][c]) if c!=' ' else frozenset() for c in line) for line in r['pattern'])
   return ('shaped',shape)
  return ('shapeless',tuple(ingr(x) for x in r['ingredients']))
 if k=='smithing':return ('slots',tuple(ingr(r[x]) for x in ['template','base','addition']))
 if k in ['smelting','blasting','smoking','campfire_cooking']:return ('one',(ingr(r['ingredient']),))
 return None
def flattened(typ,arr):
 return [v for line in arr for v in line if v] if typ=='shaped' else list(arr)
def bmatch(a,b):
 if len(a)!=len(b):return False
 poss=[[j for j,y in enumerate(b) if x&y] for x in a]
 poss.sort(key=len)
 def walk(i,used):
  if i==len(poss):return True
  return any(walk(i+1,used|{j}) for j in poss[i] if j not in used)
 return walk(0,set())
def shaped_equal(a,b):
 # MC mirror horizontal and arbitrary crafting grid offset. Patterns are trimmed by serializer; normalize.
 def trim(x):
  rs=[i for i,row in enumerate(x) if any(row)]
  cs=[j for j in range(len(x[0])) if any(row[j] for row in x)]
  return tuple(tuple(row[j] for j in range(min(cs),max(cs)+1)) for row in x[min(rs):max(rs)+1])
 a,b=trim(a),trim(b)
 if len(a)!=len(b) or len(a[0])!=len(b[0]):return False
 return any(all((not x and not y) or bool(x&y) for ra,rb in zip(a,c) for x,y in zip(ra,rb)) for c in (b,tuple(tuple(reversed(x)) for x in b)))
def coll(a,b):
 ta,aa=a;tb,bb=b
 if ta=='shaped' and tb=='shaped':return shaped_equal(aa,bb)
 if ta=='slots' or ta=='one':return len(aa)==len(bb) and all(x&y for x,y in zip(aa,bb))
 return bmatch(flattened(ta,aa),flattened(tb,bb))
opts={id:(kind(r),options(kind(r),r)) for id,r in recipes.items()}
checks=0;hits=[]
for a,(ka,aa) in opts.items():
 if not a.startswith('riftstrata:') or not aa:continue
 for b,(kb,bb) in opts.items():
  if a==b or ka!=kb or not bb or (b.startswith('riftstrata:') and a>=b):continue
  checks+=1
  if coll(aa,bb):hits.append((a,b,ka))
print('actual shipped registry recipes',sum(x.startswith('riftstrata:') for x in recipes),'all actual data recipes',len(recipes),'finite examined pairs',checks)
for h in hits:print('OVERLAP',*h)
print('overlaps',len(hits),'stonecutting intentionally multiple choices, excluded')
