"""Generate #287 original sprites, ward candle variants and block loot."""
import argparse
import json
from pathlib import Path
import struct
import zlib

PACK=Path(__file__).resolve().parents[1]/'src/main/resources'
COLOURS={'spirit_sight':'9c81da','warmth':'de693c','steadfast':'a5917a','hunter_sight':'c99165',
         'purity':'eae9cf','deep_dive':'578fbe','blood_fury':'9e2336'}

def zchunk(tag,data):
 return struct.pack('!I',len(data))+tag+data+struct.pack('!I',zlib.crc32(tag+data)&0xffffffff)
def png(pixel,n):
 raw=b''.join(b'\0'+b''.join(bytes(pixel(x,y)) for x in range(n)) for y in range(n))
 return b'\x89PNG\r\n\x1a\n'+zchunk(b'IHDR',struct.pack('!IIBBBBB',n,n,8,6,0,0,0))+zchunk(b'IDAT',zlib.compress(raw,9))+zchunk(b'IEND',b'')
def sprite(id):
 def candle(x,y):
  if (x in (7,8) and y in (2,3)) or (5<=x<=10 and 4<=y<=11) or (4<=x<=11 and 12<=y<=13):
   if y<4:return (55,29,43,255)
   if x in (4,5,10,11) or y==13:return (50,72,97,255)
   if (x+y)%5==0:return (174,236,237,255)
   return (105,163,176,255)
  return (0,0,0,0)
 def bottle(x,y):
  if 6<=x<=9 and 2<=y<=4:return (97,102,125,255)
  if 6<=x<=9 and y==5:return (206,236,244,255)
  if (5<=x<=10 and 6<=y<=12) or (4<=x<=11 and 8<=y<=11):
   if x in (4,11) or y==12:return (48,91,143,255)
   if x in (6,9) or (x+y)%5==0:return (196,247,255,255)
   return (99,158,226,255)
  return (0,0,0,0)
 return png(candle if id=='ward_candle' else bottle,16)
def effect(id):
 col=bytes.fromhex(COLOURS[id])
 arms=list(COLOURS).index(id)
 def point(x,y):
  dx,dy=x-8.5,y-8.5
  d=abs(dx)+abs(dy)
  if d>8:return (0,0,0,0)
  if d>=6.7:return (46,36,52,255)
  if ((x+y+arms)%5==0 and d<4) or (abs(dx)<1.1 and dy<-1) or (abs(dy)<1.1 and dx<0):
   return tuple(min(255,b+54) for b in col)+(255,)
  return tuple(max(0,b-(32 if dy>2 else 0)) for b in col)+(255,)
 return png(point,18)
def wax(x,y):
 palette=((57,80,104,255),(101,165,181,255),(130,191,193,255),(187,227,218,255))
 return palette[(0 if y>12 else 1)+(1 if (x+y*7)%11<2 else 0)+(1 if y<3 else 0)]
def model(positions):
 entries=[]
 for x,z in positions:
  for x0,y0,z0,x1,y1,z1,tex in ((x-1,0,z-1,x+1,5,z+1,'wax'),(x-.35,5,z-.35,x+.35,6,z+.35,'wick')):
   entries.append({'from':[x0,y0,z0],'to':[x1,y1,z1],'faces':{side:{'texture':'#'+tex} for side in ('up','down','north','south','west','east')}})
 return {'ambientocclusion':False,'render_type':'minecraft:cutout',
         'textures':{'wax':'riftstrata:block/ward_candle','wick':'riftstrata:block/ward_wick','particle':'riftstrata:block/ward_candle'},
         'elements':entries}
def content():
 for item in ('ward_candle','frost_bottle'):
  yield 'assets/riftstrata/textures/item/'+item+'.png',sprite(item)
  yield 'assets/riftstrata/models/item/'+item+'.json',{'parent':'minecraft:item/generated','textures':{'layer0':'riftstrata:item/'+item}}
 for id in COLOURS:yield 'assets/riftstrata/textures/mob_effect/'+id+'.png',effect(id)
 yield 'assets/riftstrata/textures/block/ward_candle.png',png(wax,16)
 yield 'assets/riftstrata/textures/block/ward_wick.png',png(lambda _x,_y:(51,27,49,255),16)
 coords=(((8,8),),((5,7),(10,9)),((8,5),(5,10),(11,11)),((5,5),(11,5),(5,11),(11,11)))
 for i,coords_n in enumerate(coords,1):
  yield f'assets/riftstrata/models/block/ward_candle_{i}.json',model(coords_n)
 yield 'assets/riftstrata/blockstates/ward_candle.json',{'variants':{f'candles={i},lit={lit}':{'model':f'riftstrata:block/ward_candle_{i}'} for i in range(1,5) for lit in ('true','false')}}
 yield 'data/minecraft/tags/blocks/candles.json',{'replace':False,'values':['riftstrata:ward_candle']}
 yield 'data/riftstrata/loot_tables/blocks/ward_candle.json',{
     'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':'riftstrata:ward_candle','functions':[
        {'function':'minecraft:set_count','count':i,'conditions':[{'condition':'minecraft:block_state_property','block':'riftstrata:ward_candle','properties':{'candles':str(i)}}]}
        for i in range(2,5)]}],'conditions':[{'condition':'minecraft:survives_explosion'}]}]}
if __name__=='__main__':
 ap=argparse.ArgumentParser();ap.add_argument('--verify',action='store_true');verify=ap.parse_args().verify
 for path,data in content():
  target=PACK/path
  if not isinstance(data,bytes):data=(json.dumps(data,indent=2)+'\n').encode()
  if verify:assert target.read_bytes()==data,target
  else:target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(data)
 print('Crafts #287 asset OK')
