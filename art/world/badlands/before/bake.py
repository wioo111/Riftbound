from world import *
with open('palette.txt','w') as f1:f1.write('\n'.join(pal)+'\n')
V.tofile('grid.bin')
print(V.shape, len(pal),len(loot))
