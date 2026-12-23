"""Derive the saved-route continuation and verify the natural access corridor."""
from hashlib import sha256
from pathlib import Path
import re,sys
D=Path(__file__).resolve().parent; R=D.parent
sys.path.insert(0,str(R/'qa-repo/tools/world'))
from probe_abyss_v013 import Regions
M=Path('/tmp/rift33-relic/ordinary-native/Abyss33Synthetic')
UUID='33000000-0000-4000-8000-000000000001'
PLAYER_SHA='6813c75126745bc1c0b40e0ca74711427880c374c449914fcc71f943d9a5842c'
SOURCE=R/'qa-repo/docs/world/evidence/0.19.1/abyss-ordinary-full-native/Abyss33RouteQA.java'
DETOUR=[(371,28,-535),(370,28,-535),(370,28,-536),(370,27,-536),(370,26,-536),(370,25,-536),(370,24,-536)]
DETOUR += [(370,24,z) for z in range(-535,-530)]+[(370,y,-531) for y in range(25,33)]
DETOUR += [(370,32,z) for z in range(-532,-542,-1)]+[(370,y,-541) for y in range(31,27,-1)]
PASS={'minecraft:water','minecraft:bubble_column','minecraft:cave_air','minecraft:air',
      'minecraft:kelp','minecraft:kelp_plant','minecraft:seagrass','minecraft:tall_seagrass'}

def routes():
 old=[]
 for line in SOURCE.read_text().splitlines():
    if 'new int[][]{{' not in line:continue
    old.append([tuple(map(int,v)) for v in re.findall(r'\{(-?\d+),(-?\d+),(-?\d+)\}',line)])
 assert len(old)==12 and all(old)
 assert sha256((M/'playerdata'/f'{UUID}.dat').read_bytes()).hexdigest()==PLAYER_SHA
 r=Regions(M/'region')
 assert r.block(370,28,-542)=='minecraft:water' and r.block(370,27,-542)=='minecraft:shroomlight'
 assert r.block(370,28,-544)=='minecraft:conduit' and r.block(370,28,-541)=='minecraft:water'
 out=[old[i] for i in (0,1,4,5)]+[DETOUR,list(reversed(DETOUR))]+[old[i] for i in (8,9,10,11)]
 assert len(DETOUR)==34 and out[0][0]==out[-1][-1]==(349,63,-536)
 assert all(a[-1]==b[0] for a,b in zip(out,out[1:]))
 assert all(sum(abs(x-y) for x,y in zip(a,b))==1 for p in out for a,b in zip(p,p[1:]))
 assert all(r.block(x,y+h,z) in PASS for p in out for x,y,z in p for h in (0,1))
 return out

if __name__=='__main__':
 out=routes()
 if sys.argv[1:]==['--write-private']:
    t='package privateqa.abyssrevisit;\nfinal class Path33 {\n static final int[][][] ROUTES={\n'
    for p in out:t+='  {'+','.join('{'+','.join(map(str,v))+'}' for v in p)+'},\n'
    t+=' };\n}\n'
    (D/'src/privateqa/abyssrevisit/Path33.java').write_text(t)
 else:assert not sys.argv[1:]
 print('ABYSS_REVISIT33_COLD_PREFLIGHT',PLAYER_SHA,'legs',len(out),'natural_boxes',sum(len(p)-1 for p in out),'detour_each_way',len(DETOUR)-1)
