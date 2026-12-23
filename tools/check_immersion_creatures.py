"""Check real authored resource files for #293–327; no claim about runtime."""
from pathlib import Path
from hashlib import sha256
import json, math
from PIL import Image
ROOT=Path(__file__).resolve().parents[1]
A=ROOT/'src/main/resources/assets/riftstrata'
IDS='wendigo wraith coffin_revenant werewolf mimic night_hag drowner shriek_wraith red_clad_ghost star_deer floating_whale crystal_butterfly rock_shell rift_hound void_eel lost_sentinel court_guard copper_sentinel ruin_scavenger silent_miner bell_keeper stele_bearer lampless_watchman ash_feather_hunter iron_mask_prisoner crag_burrower corrosion_wing blood_sac_crawler crimson_hunter corpse_dog bone_stitcher acid_beetle lantern_jelly abyss_stalker wreck_hermit'.split()
def load(path):return json.loads(path.read_text(encoding='utf-8'))
def h(path):return sha256(path.read_bytes()).hexdigest()
def finite(values):return all(isinstance(x,(int,float)) and math.isfinite(x) for x in values)
def bones_and_uv(path):
    g=load(path)['minecraft:geometry'][0]
    desc=g['description'];size=(desc['texture_width'],desc['texture_height'])
    bones=g['bones'];names=[b['name'] for b in bones]
    assert len(set(names))==len(names),path
    seen=set();ncubes=0
    for b in bones:
        assert 'parent' not in b or b['parent'] in seen,(path,b['name'])
        assert finite(b['pivot']),path
        seen.add(b['name'])
        for c in b.get('cubes',[]):
            w,y,d=c['size'];u,v=c['uv']
            assert min(w,y,d)>0 and min(u,v)>=0 and u+2*(w+d)<=size[0] and v+y+d<=size[1],(path,b['name'],c)
            assert finite(c['origin']) and finite(c['size']) and finite(c['uv']),path
            ncubes+=1
    assert ncubes>0
    return set(names),size,ncubes
locales=[load(A/f'lang/{lang}.json') for lang in ('en_us','zh_cn')]
rows=[]
for i,id in enumerate(IDS,293):
    base=A/f'geo/{id}.geo.json'
    geos=sorted([base]+list((A/'geo').glob(f'{id}_*.geo.json')))
    anim=A/f'animations/{id}.animation.json';clips=load(anim)['animations']
    assert len(clips)>=3 and all(v['bones'] for v in clips.values()),id
    clip_targets=set().union(*(set(a['bones']) for a in clips.values()))
    sizes=set();counts=[];models=[]
    for path in geos:
        names,dims,ncubes=bones_and_uv(path)
        assert clip_targets<=names,(id,path,clip_targets-names)
        sizes.add(dims);counts.append(ncubes);models.append(h(path))
    assert len(sizes)==1 and len(set(models))==len(models),id
    dims=sizes.pop()
    tex=sorted([A/f'textures/entity/{id}.png']+list((A/'textures/entity').glob(f'{id}_*.png')))
    for path in tex:
        with Image.open(path) as im:
            assert im.size==dims and im.getbbox(),path
    assert all(str(l.get(f'entity.riftstrata.{id}','')).strip() for l in locales),id
    rows.append((i,id,len(geos),sum(counts),len(clips),len(tex)))
assert len(rows)==35 and len({h(A/f'geo/{id}.geo.json') for id in IDS})==35
print('issue creature models cubes clips textures')
for row in rows:print(*row)
print('PASS',len(rows),'species',sum(r[2] for r in rows),'geometries',sum(r[3] for r in rows),'cubes',sum(r[4] for r in rows),'clips',sum(r[5] for r in rows),'textures; model/UV/clip targets/variants/bilingual identities only')
