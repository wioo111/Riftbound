from world import *
with open('palette.txt','w') as f1:f1.write('\n'.join(pal)+'\n')
V.tofile('grid.bin')
print(V.shape, len(pal),len(loot))
from atmosphere import CHANGES
with open('static.changes','w') as fh:
 for (k,t),patch in CHANGES.items():
  if k!='window':continue
  for (x,z,y),a,b in patch:
   assert g(x,z,y)==a
   print('darkwindow',x,z,y,pal.index(a),pal.index(b),file=fh)
with open('static.changes','a') as fh:
 for key in ['return_light','exit_lever']:
  for (k,t),patch in CHANGES.items():
   if k!='cache':continue
   for (x,z,y),a,b in patch:
    assert g(x,z,y)==a
    print(key,x,z,y,pal.index(a),pal.index(b),file=fh)
