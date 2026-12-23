"""Private K1. No Minecraft launch without an exclusive test slot.

Usage: python -B run_k1.py SEED PORT TAG BUILT_COMPLETE_JAR EXPECTED_SHA256
Use --archived-negative to exercise the cold reader without starting Java.
"""
import hashlib, json, sys, zipfile
from pathlib import Path

D = Path(__file__).resolve().parent
sys.path.insert(0, str(D.parent / 'qa-landform61-guard-worker'))
import batch

M = json.loads((D / 'manifest.json').read_text())
CASES = {
    12001: ('trench', (22, -34), (345, 15, -550), '184606'),
    -50119: ('thermal', (55, -115), (873, 15, -1846), '170333'),
}
SOURCE = {'Name': 'minecraft:water', 'Properties': {'level': '0'}}
STALK = {'Name': 'minecraft:kelp_plant'}
CAP = {'Name': 'minecraft:kelp', 'Properties': {'age': '25'}}
BASE = {'minecraft:deepslate_tiles', 'minecraft:cobbled_deepslate'}
KEY = 'riftstrata:abyss_trench'

def anchor(raw, name, start, origin):
    s = raw['structures']['starts'][KEY]
    assert (s['ChunkX'], s['ChunkZ']) == start and s['id'] == KEY
    assert len(s['Children']) == 1, s
    p = s['Children'][0]
    assert tuple(p[k] for k in ('PosX','PosY','PosZ')) == origin
    assert p['rotation'] == 'NONE' and p['pool_element']['location'] == f'riftstrata:abyss/{name}_living'
    return p

def inspect(site, world):
    name, gs, cx, cz, x, y, z, _ = site
    kind, start, origin, _ = CASES[gs]
    assert (name, (x,y,z)) == (kind, origin) and batch.seed(world) == gs
    chunks = {k: batch.Terrain(batch.read_chunk(world/'region', *k)) for k in batch.area(cx, cz)}
    assert len(chunks) == 9 and all(t.full for t in chunks.values())
    live = anchor(chunks[start].raw, name, start, origin)
    typed = {}
    checks = []
    def get(dx, dy, dz):
        a, h, c = x + dx, y + dy, z + dz
        val = batch.state(chunks[a>>4,c>>4], a,h,c)
        typed[f'{a},{h},{c}'] = val
        return val
    for dx, dy, dz, count in M[name]['stems']:
        vals = [get(dx, dy+i, dz) for i in range(count)]
        caps = vals[-1] == CAP
        bodies = sum(v == STALK for v in vals[:-1])
        root = get(dx,dy-1,dz)
        top = get(dx,dy+count,dz)
        # Vanilla water plants can arrive above the mature stalk in decoration.
        # Their two/one-block legacy forms have a source water fluid state.
        wet = top == SOURCE or top['Name'] in {'minecraft:seagrass','minecraft:tall_seagrass','minecraft:kelp','minecraft:kelp_plant'}
        checks.append(dict(local=[dx,dy,dz],height=count,caps=caps,bodies=bodies,root=root,clearance=top,wet=wet,
                           intact=caps and bodies==count-1 and root['Name'] in BASE and wet))
    archaeology = get(15,23,7)
    expected = M[name]['changed_water_to_native_kelp']
    exact = sum(c['caps'] + c['bodies'] for c in checks)
    qualified = exact == expected and all(c['intact'] for c in checks) and archaeology['Name'] == 'minecraft:suspicious_sand'
    return dict(qualified=qualified,seed=gs,start=list(start),origin=list(origin),piece=live,full_chunks=len(chunks),
                saved_native_kelp_cells=exact, expected_cells=expected, expected_stems=len(checks),
                archaeology=archaeology,stems=checks,typed=typed)

def setup(gs):
    name, (sx,sz), (x,y,z), h = CASES[gs]
    site = (name,gs,sx,sz,x,y,z,0)
    batch.S = {'k1':site}
    batch.D = D
    batch.inspect = inspect
    batch.DONOR[gs] = (f'qa-wildlife-20261223/runtime-20261222-{h}', 'Wild275Synthetic', 'native.log')
    return site, h

def main():
    if sys.argv[1:] == ['--archived-negative']:
        for gs in CASES:
            site,h = setup(gs)
            out = inspect(site,D.parent/f'qa-wildlife-20261223/runtime-20261222-{h}/Wild275Synthetic')
            assert not out['qualified'] and out['saved_native_kelp_cells'] == 0 and out['full_chunks'] == 9, out
            print(f'ARCHIVED_NATIVE_NEGATIVE seed={gs} variant={site[0]} matching=0/{out["expected_cells"]} full=9')
        return
    seed,port,tag,jar,hash0 = sys.argv[1:]
    gs = int(seed)
    site,_ = setup(gs)
    jar = Path(jar).resolve()
    assert batch.sha(jar) == hash0
    with zipfile.ZipFile(jar) as zf:
        for n,row in M.items():
            data = zf.read(f'data/riftstrata/structures/abyss/{n}_living.nbt')
            assert hashlib.sha256(data).hexdigest() == row['after']
    # Force fresh independent generation. The stock archive is only a control
    # and supplies proof the chosen chunks already exist: batch will not copy it.
    name,_,cx,cz,*_ = site
    path,sub,_ = batch.DONOR[gs]
    stock = D.parent/path/sub
    assert any(batch.read_chunk(stock/'region', *q) is not None for q in batch.area(cx,cz))
    batch.OBS = batch.OBS.resolve()
    batch.M = {'B':str(jar),'B_sha':hash0}
    sys.argv[1:] = ['B',seed,port,tag,'k1']
    batch.main()
    report = json.loads((D/f'B-{seed}-{tag}'/'receipt.json').read_text())
    c = report['cold']['k1']
    assert report['fresh_world_from_seed'] and report['warm_hits']=={'k1':True} and c['qualified'], report
    print(f'K1_NATIVE_COLD_PASS seed={gs} variant={name} cells={c["saved_native_kelp_cells"]}/{c["expected_cells"]} '
          f'stems={c["expected_stems"]} full={c["full_chunks"]} four_saved=true no_ticket_residue=true')

if __name__ == '__main__':
    main()
