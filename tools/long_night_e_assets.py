"""Original 16px item icons; transparent, deterministic, no external material."""
from pathlib import Path
import json, struct, zlib
root=Path(__file__).resolve().parents[1]/'src/main/resources/assets/riftstrata'
art={"rooster_head":[[[115,39,45],[180,62,50],[212,143,99],[248,209,135]],["     # #   ","    #2#2#  ","     #223# ","   ##3333# ","  #433#33##","  #3333334#","  #33332## ","  #3322#   ","   #11#    ","    ##     "]]}
def chunk(key,data):
 return struct.pack(">I",len(data))+key+data+struct.pack(">I",zlib.crc32(key+data))
for id,(color,rows) in art.items():
 pal={' ':(0,0,0,0),'#':(34,27,32,255)}
 pal.update({str(i+1):(*rgba,255) for i,rgba in enumerate(color)})
 raster=[[(0,0,0,0)]*16 for _ in range(16)]
 for y,row in enumerate(rows,(16-len(rows))//2):
  for x,t in enumerate(row,(16-len(row))//2):raster[y][x]=pal[t]
 raw=b"".join(b"\0"+bytes(v for p in row for v in p) for row in raster)
 png=b"\x89PNG\r\n\x1a\n"+chunk(b'IHDR',struct.pack('>IIBBBBB',16,16,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b'')
 path=root/f'textures/item/{id}.png';path.parent.mkdir(exist_ok=True,parents=True);path.write_bytes(png)
 path=root/f'models/item/{id}.json';path.parent.mkdir(exist_ok=True,parents=True);path.write_text(json.dumps(dict(parent='minecraft:item/generated',textures=dict(layer0='riftstrata:item/'+id)),indent=2)+'\n')

if __name__=='__main__' and '--sound' in __import__('sys').argv:
 import math,random,wave,tempfile,subprocess,shutil
 rng=random.Random(276)
 target=root/'sounds/rooster_return.ogg';target.parent.mkdir(exist_ok=True,parents=True)
 with tempfile.TemporaryDirectory(dir=root.parents[4]) as d:
  source=Path(d)/'rooster.wav'
  with wave.open(str(source),'wb') as out:
   rate=22050;out.setparams((1,2,rate,0,'NONE','not compressed'))
   phase=0; buf=bytearray()
   for i in range(int(rate*.51)):
    t=i/rate
    pitch=320+90*math.sin(math.pi*min(t/.39,1))+38*math.sin(55*t)
    phase+=2*math.pi*pitch/rate
    envelope=min(1,t/.015)*max(0,1-t/.51)**.7*(.27 if .16<t<.20 else 1)
    sample=envelope*(.45*math.sin(phase)+.19*math.sin(2*phase+.2)+.08*math.sin(4*phase)+.045*rng.uniform(-1,1))
    buf+=struct.pack('<h',int(26000*sample))
   out.writeframes(buf)
  subprocess.run(['ffmpeg','-nostdin','-loglevel','error','-y','-i',str(source),'-c:a','libvorbis',str(target)],check=True)
