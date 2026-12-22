"""Rebuild #281 unique item assets, four native blast recipes, and additive cache modifiers."""
from pathlib import Path
import argparse
import json
import struct
import zlib

ROOT=Path(__file__).resolve().parents[1]
PACK=ROOT/'src/main/resources'
NAMES={
 'raw_venison':('4b2325','943535','bf5149','e47c69','ecc1a1'),
 'raw_shark':('344a63','677e91','b9a3a3','dbc7be','ebe2d2'),
 'raw_eel':('292d4b','493852','8d5972','cb8696','ebbbaf'),
 'raw_crab':('552b33','913e41','d36555','ef9b72','eed0af'),
 'rock_shell_fragment':('383337','57565d','8b898b','a3b3af','d3c18f'),
 'rusted_iron_parts':('3f3236','705450','93725c','a98e7b','c5ad93'),
 'scrap_copper_parts':('3b3537','525949','a06345','c5895f','a6a687'),
}
# Distinct outer contours on their own 16x16 native item model.
MASK={
 'raw_venison':("..............",".......###....",".....######...","...#########..","..##########..",".############.",".##########...","..########....","...######.....","....###.......",".............."),
 'raw_shark':("..............","...........##.",".......######.","....########..","..#########...",".#########....","..#########...","...##########.","......#####...","..............",".............."),
 'raw_eel':(".........###..","........#####.","........###.#.","...###..###...",".##########...",".#######.###..","..##.....####.","..........###.","....#....###..","...########...",".....###......"),
 'raw_crab':("..##.....##...","..###...###...",".####...#####.",".#####.######.","..###########.","...#########..","...########...","....#######...",".....#####....","..............",".............."),
 'rock_shell_fragment':(".....##.......","....####......","....######....","...########...","..###########.",".############.",".############.","..###########.","...#########..","......#####...",".............."),
 'rusted_iron_parts':("...#####......","..######......","..####.##.....","...######.##..","...#####.####.","....###.######","....##########","...#########..","..#########...","..#####.##....",".............."),
 'scrap_copper_parts':("..####........",".######.###...",".###########..","...#########..","...######..##.","....####.####.","...##########.","..#####.####..","...########...",".....####.....",".............."),
}
RECIPES=(
 ('54','rusted_iron_parts','minecraft:iron_nugget',2),
 ('55','scrap_copper_parts','minecraft:copper_ingot',1),
 ('56','armor_piercing_arrow','minecraft:iron_nugget',1),
 ('57','ringing_arrow','minecraft:copper_ingot',1),
)
CACHE=(
 ('hunter_badlands','riftstrata:chests/wild_badlands/hunter','raw_venison',.58,2),
 ('hunter_wilderness','riftstrata:chests/wilderness/hunter','raw_venison',.58,2),
 ('mine_badlands','riftstrata:chests/wild_badlands/mine','scrap_copper_parts',.54,3),
 ('mine_wilderness','riftstrata:chests/wilderness/mine','scrap_copper_parts',.54,3),
)
def chunk(tag,data):
 return struct.pack('!I',len(data))+tag+data+struct.pack('!I',zlib.crc32(tag+data)&0xffffffff)
def graphic(key):
 rows=MASK[key];palette=[bytes.fromhex(c+'ff') for c in NAMES[key]]
 def solid(x,y): return 0<=y<11 and 0<=x<14 and rows[y][x]=='#'
 def pixel(x,y):
  x-=1;y-=2
  if not solid(x,y):return bytes(4)
  if not all(solid(x+dx,y+dy) for dx,dy in ((0,1),(1,0),(-1,0),(0,-1))):return palette[0]
  if (x*3+y*4)%13 in (0,1):return palette[4]
  if y<3 or (x+y)%6==0:return palette[3]
  if y>7 or (x+y*2)%7<2:return palette[1]
  return palette[2]
 data=b''.join(b'\0'+b''.join(pixel(x,y) for x in range(16)) for y in range(16))
 return b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('!IIBBBBB',16,16,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(data,9))+chunk(b'IEND',b'')
def content():
 for key in NAMES:
  yield 'assets/riftstrata/textures/item/'+key+'.png', graphic(key)
  yield 'assets/riftstrata/models/item/'+key+'.json', {'parent':'minecraft:item/generated','textures':{'layer0':'riftstrata:item/'+key}}
 for number,ingredient,result,count in RECIPES:
  key='crafts_1/blast_'+number
  recipe='riftstrata:'+key
  yield 'data/riftstrata/recipes/'+key+'.json',{
    'type':'riftstrata:blast_stack' if count!=1 else 'minecraft:blasting',
    'category':'misc','ingredient':{'item':'riftstrata:'+ingredient},
    'result':{'item':result,'count':count} if count!=1 else result,'experience':0,'cookingtime':100}
  yield 'data/riftstrata/advancements/recipes/'+key+'.json',{
    'parent':'minecraft:recipes/root',
    'criteria':{'input':{'trigger':'minecraft:inventory_changed','conditions':{'items':[{'items':['riftstrata:'+ingredient]}]}},
                'known':{'trigger':'minecraft:recipe_unlocked','conditions':{'recipe':recipe}}},
    'requirements':[['input','known']],'rewards':{'recipes':[recipe]}}
 for key,table,item,chance,max_count in CACHE:
  yield 'data/riftstrata/loot_modifiers/crafts_1/'+key+'.json',{
    'type':'riftstrata:crafts_cache_roll','conditions':[{'condition':'forge:loot_table_id','loot_table_id':table}],
    'item':'riftstrata:'+item,'chance':chance,'max_count':max_count}
if __name__=='__main__':
 a=argparse.ArgumentParser();a.add_argument('--verify',action='store_true');check=a.parse_args().verify
 for path,data in content():
  path=PACK/path
  if not isinstance(data,bytes):data=(json.dumps(data,indent=2)+'\n').encode()
  if check:
   assert path.read_bytes()==data,path
  else:
   path.parent.mkdir(parents=True,exist_ok=True);path.write_bytes(data)
 print('Crafts #281 deterministic assets verified' if check else 'Crafts #281 deterministic assets generated')
