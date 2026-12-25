"""Relocate the two actually failed vanilla dead bushes to nearby red sand.

The author grid is otherwise identical, with the original palette, route,
structure, reward and terrain records unchanged. This applies only to the
explicit historical authored revision or verifies its exact successor.
"""
from pathlib import Path
import sys,hashlib,struct
ROOT=Path(__file__).resolve().parent
OLD='fcbfb8ed7e73de6d64ec36f89d047842a991f4d80c9773bb3fbfc2c233deb224'
MOVES=(((74,46,58),(73,46,60),'red_sandstone'),((105,35,194),(105,35,193),'stripped_spruce_log:axis=x'))
def at(p):x,y,z=p;return ((x*224+z)*112+y)*2
def digest(b):return hashlib.sha256(b).hexdigest()
def main():
 p=ROOT/'grid.bin';raw=bytearray(p.read_bytes());palette=(ROOT/'palette.txt').read_text().splitlines()
 def name(pos):return palette[struct.unpack_from('<H',raw,at(pos))[0]]
 def put(pos,block):struct.pack_into('<H',raw,at(pos),palette.index(block))
 if digest(raw)==OLD:
  for old,new,old_support in MOVES:
   x,y,z=old;u,v,w=new
   assert name(old)=='dead_bush' and name((x,y-1,z))==old_support
   assert name(new)=='air' and name((u,v-1,w))=='red_sand'
   put(old,'air');put(new,'dead_bush')
  if '--apply' not in sys.argv:raise SystemExit('Original authored grid requires explicit --apply')
  p.write_bytes(raw)
 else:
  for old,new,_ in MOVES:
   assert name(old)=='air' and name(new)=='dead_bush' and name((new[0],new[1]-1,new[2]))=='red_sand'
 print('native plant support',digest(raw),MOVES)
if __name__=='__main__':main()
