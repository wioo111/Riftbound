"""Offline vanilla 1.20.1 default-style glyph advances; no GUI/runtime assertion."""
import io,json,math,sys,zipfile
from pathlib import Path
from PIL import Image
root=Path(__file__).resolve().parent
qa=root.parent/'gui-qa-new'
index=json.loads((qa/'assets/indexes/5.json').read_text())['objects']
jar=next((qa/'instance').rglob('client-*-extra.jar'))
def asset(k):
 h=index[k]['hash']; return (qa/'assets/objects'/h[:2]/h).read_bytes()
glyph={}
with zipfile.ZipFile(jar) as z:
 def js(k): return json.loads(z.read('assets/minecraft/font/include/'+k+'.json'))
 glyph.update(js('space')['providers'][0]['advances'])
 for p in js('default')['providers']:
  im=Image.open(io.BytesIO(z.read('assets/minecraft/textures/'+p['file'].split(':')[1]))).convert('RGBA')
  rows=p['chars']; w=im.width//len(rows[0]); h=im.height//len(rows)
  for y,row in enumerate(rows):
   for x,c in enumerate(row):
    if c=='\0':continue
    alpha=im.crop((x*w,y*h,(x+1)*w,(y+1)*h)).getchannel('A').getbbox()
    ink=alpha[2] if alpha else 0
    glyph.setdefault(c,math.floor(ink*p.get('height',8)/h+.5)+1)
unip=json.loads(asset('minecraft/font/include/unifont.json'))['providers'][0]
with zipfile.ZipFile(io.BytesIO(asset('minecraft/font/unifont.zip'))) as z:
 for line in z.read(next(n for n in z.namelist() if n.endswith('.hex'))).decode('ascii').splitlines():
  u,bits=line.split(':')
  c=chr(int(u,16))
  if c in glyph: continue
  bound=next(((d['left'],d['right']) for d in unip['size_overrides'] if d['from']<=c<=d['to']),None)
  if bound is None:
   n=len(bits)//16; rows=[int(bits[i:i+n],16) for i in range(0,len(bits),n)]
   union=0
   for row in rows: union|=row
   if union: bound=(4*n-union.bit_length(),4*n-1-(union&-union).bit_length()+1)
  if bound is not None: glyph[c]=(bound[1]-bound[0]+1)//2+1
def width(s):return sum(glyph[c] for c in s)
keys=['item.riftstrata.suspicious_lens.hint_detail','item.riftstrata.worm_food.hint_detail','riftstrata.sigil.hint_detail','item.riftstrata.bloody_spine.hint_detail','riftstrata.moon.sigil_hint_detail','riftstrata.king_slime.crown_hint_detail']
for lang in ('zh_cn','en_us'):
 p=Path('src/main/resources/assets/riftstrata/lang')/(lang+'.json')
 old=json.load(open(sys.argv[1]+'/'+lang+'.json')); new=json.load(p.open())
 for k in keys:
  ks=[v for v in new if v==k or v.startswith(k+'_')]; n=[width(new[t]) for t in ks]
  print(lang,k,'before',width(old[k]),'after',','.join(map(str,n)))
