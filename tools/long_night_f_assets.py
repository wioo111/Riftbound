"""Original 16px item icons; transparent, deterministic, no external material."""
from pathlib import Path
import json, struct, zlib
root=Path(__file__).resolve().parents[1]/'src/main/resources/assets/riftstrata'
art={"dead_copper":[[[106,54,44],[168,97,59],[124,147,118],[226,161,94]],["   #####   ","  #44221#  "," #4422211# "," #424#211# "," #223#311# "," #2333311# "," #2332211# ","  #22211#  ","   #####   "]],"grave_key":[[[63,61,77],[109,111,130],[170,174,176],[215,194,159]],["       ### ","      #3 # ","      #33# ","     #32#  ","    #321#  ","   #321#   ","  #322#    "," #3212#    ","  ####     "]],"home_bone_flute":[[[104,83,56],[151,126,88],[210,182,130],[239,217,161]],["        ## ","       #44#","      #442#","     #432# ","    #4#2#  ","   #431#   ","  #4#1#    "," #432#     ","#332#      "," ##        "]]}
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
