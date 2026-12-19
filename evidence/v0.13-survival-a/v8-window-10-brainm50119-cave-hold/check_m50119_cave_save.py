from pathlib import Path
from collections import Counter
from hashlib import sha256
import io,struct,gzip,zlib,json
r=Path(__file__).resolve().parent
src=(r.parents[1]/'tools/world/check_abyss.py').read_text('utf8')
exec(src[src.index('def nbt_lite'):src.index('\ndef static')])
def load(secroot,cx,cz):
    p=secroot/'region'/f'r.{cx//32}.{cz//32}.mca'
    if not p.is_file():return None
    with p.open('rb') as f:
        f.seek((cx%32+32*(cz%32))*4);offset=int.from_bytes(f.read(3),'big')
        if not offset:return None
        f.seek(offset*4096);length,kind=struct.unpack('>IB',f.read(5)); b=f.read(length-1)
    if kind==2:b=zlib.decompress(b)
    elif kind==1:b=gzip.decompress(b)
    elif kind!=3:raise RuntimeError((p,kind))
    return {s['Y']:s.get('block_states') for s in nbt_lite(b)['sections'] if s.get('block_states')}
def inspect(world):
    cc={(cx,cz):load(world,cx,cz) for cx in range(2,6) for cz in range(-2,2)}
    def at(x,y,z):
        c=cc[x//16,z//16]
        if c is None:return 'NO_SAVED_CHUNK'
        s=c.get(y//16)
        if not s:return 'minecraft:air'
        palette=s['palette'];arr=s.get('data',[])
        i=((y&15)*16+(z&15))*16+(x&15)
        bits=max(4,(len(palette)-1).bit_length()); per=64//bits
        v=palette[((arr[i//per]&((1<<64)-1)) >> ((i%per)*bits))&((1<<bits)-1)] if arr else palette[0]
        prop=v.get('Properties',{})
        return v['Name']+('['+','.join(k+'='+prop[k] for k in ('level','waterlogged') if k in prop)+']' if 'level' in prop or prop.get('waterlogged')=='true' else '')
    def cluster(name,ys,bounds):
        results={}
        for y in ys:
            cells=[(x,y,z,at(x,y,z)) for x in range(bounds[0],bounds[1]+1) for z in range(bounds[2],bounds[3]+1)]
            matches=[t for t in cells if t[3].startswith('minecraft:water') or 'waterlogged=true' in t[3]]
            n=Counter(x[3] for x in cells)
            edge=[t for t in matches if t[0] in bounds[:2] or t[2] in bounds[2:]]
            closest=sorted(matches,key=lambda c:abs(c[0]-64)+abs(c[2]))[:8]
            results[y]=dict(wet=len(matches),edge=len(edge),unknown=n['NO_SAVED_CHUNK'],closest=closest,source_water=n['minecraft:water[level=0]'])
        return results
    # A frozen saved wet-connected path is evidence of possible ingress, not tick order.
    from collections import deque
    start=(64,33,0)
    q=deque([start]); visited={start:None}; path=[]
    while q and at(*start).startswith('minecraft:water'):
        x,y,z=q.popleft()
        if x in (48,80) or z in (-16,16):
            c=(x,y,z)
            while c is not None: path.append(c);c=visited[c]
            break
        for a,b,c in ((-1,0,0),(1,0,0),(0,-1,0),(0,1,0),(0,0,-1),(0,0,1)):
            n=(x+a,y+b,z+c)
            if 48<=n[0]<=80 and 31<=n[1]<=47 and -16<=n[2]<=16 and n not in visited and at(*n).startswith('minecraft:water'):
                visited[n]=(x,y,z);q.append(n)
    print('saved continuous wet adjacency toward perimeter', len(path),path[:6],path[-4:])
    files={}
    for a in (world/'region').glob('r.*.mca'):
        if a.name in ('r.0.0.mca','r.0.-1.mca'):
            files[a.name]=sha256(a.read_bytes()).hexdigest()
    return dict(saved_region_hashes=files,saved_wet_path=path,center={y:at(64,y,0) for y in range(31,45)},corner_samples={f'{x},{y},{z}':at(x,y,z) for x,y,z in [(49,34,0),(48,34,0),(49,35,0),(49,36,0),(79,34,0),(80,34,0),(79,35,0),(64,34,-15),(64,35,-15),(64,35,15)]},
        interior=cluster('interior', range(32,41),(50,78,-14,14)), perimeter=cluster('perimeter',range(32,41),(48,80,-16,16)))
p=r.parent/'v8-window10-brainm50119-fixture-gates/open/combat--50119/saves/CombatLab'
t=r.parent/'v7-ledger-template-seedm50119/CombatLab'
base=r.parent/'v8-geometry-next-neg50119-fixture-gates/geometry/combat--50119/saves/CombatLab'
result={k:inspect(v) for k,v in [('native_source',t),('independent_geometry_saved',base),('after_failed_brain',p)]}
out=r/'cave-m50119-inspection.json';out.write_text(json.dumps(result,sort_keys=True,indent=2)+'\n')
for k,v in result.items():
    print(k,'center',v['center'],'wet/unknown footprint by y',[(y,a['wet'],a['unknown']) for y,a in v['interior'].items()])
    print('sample',v['corner_samples'])
