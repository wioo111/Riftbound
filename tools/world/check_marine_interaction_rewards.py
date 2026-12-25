"""Read actual production raw NBT/loot/registries; source-only #335 regression guard."""
from pathlib import Path
from collections import Counter
import argparse,gzip,json
from check_abyss import nbt_lite

p=argparse.ArgumentParser();p.add_argument('--checkout',type=Path,default=Path(__file__).resolve().parents[2]);ROOT=p.parse_args().checkout.resolve()
DATA=ROOT/'src/main/resources/data/riftstrata'
ASSETS=ROOT/'src/main/resources/assets/riftstrata'
JAVA=ROOT/'src/main/java/dev/riftstrata/world'
WET={'water','bubble_column'}
def raw(name):
    t=nbt_lite(gzip.decompress((DATA/'structures'/f'{name}.nbt').read_bytes()))
    result={}
    for b in t['blocks']:
        p=tuple(b['pos']);assert p not in result
        s=t['palette'][b['state']]
        result[p]=(s['Name'].split(':')[-1],s.get('Properties',{}),b.get('nbt',{}))
    return result
def block(g,p):return g[p][0]
def item_counts(name):
    t=json.loads((DATA/'loot_tables'/f'{name}.json').read_text())
    out=Counter()
    for p in t['pools']:
        # Only single deterministic item rolls, never treat a weighted pool as guaranteed.
        e=p.get('entries',[])
        if p['rolls']!=1 or len(e)!=1 or e[0]['type']!='minecraft:item':continue
        n=1
        for f in e[0].get('functions',[]):
            if f['function']=='minecraft:set_count':
                n=f['count'];n=n if isinstance(n,int) else n['min']
        out[e[0]['name']]+=n
    return out
def brush(g,p,support):
    s,props,be=g[p]
    assert s=='suspicious_sand' and not props and be=={'id':'minecraft:brushable_block','LootTable':'riftstrata:archaeology/wreck'}
    x,y,z=p
    assert block(g,(x,y-1,z))==support
    assert block(g,(x,y+1,z)) in WET
def sign(g,p):return tuple(json.loads(s) for s in g[p][2]['front_text']['messages'])
def assert_bubble(g,x,z,first,last,up):
    assert block(g,(x,first-1,z))==('soul_sand' if up else 'magma_block')
    for y in range(first,last+1):
        assert g[x,y,z][:2]==('bubble_column',{'drag':str(not up).lower()})
def main():
    # Historical three root alternatives and their actual route aliases.
    for source in ('trench_living','trench_living_wreck_pocket','thermal_living'):
        old=raw('abyss/'+source);g=raw('abyss/'+source+'_route')
        preserved={p:r for p,r in old.items() if r[2]}
        assert all(g[p]==r for p,r in preserved.items()),source
        brush(g,(15,23,7),'cobbled_deepslate')
        assert_bubble(g,4,8,37,47,True)
        assert all(block(g,(4,y,9))=='water' for y in range(37,48))
        assert_bubble(g,14,21,17,25,True)
        assert_bubble(g,16,21,17,25,False)
        assert all(block(g,(16,y,20))=='water' and block(g,(14,y,20))=='water' for y in range(17,20))
        assert g[25,13,6][:2]==('conduit',{'waterlogged':'true'})
        frame={(25+x,13,6+z) for x in range(-2,3) for z in range(-2,3) if max(abs(x),abs(z))==2}
        assert {p for p in frame if block(g,p)=='prismarine'}==frame-{(25,13,8)}
        assert block(g,(25,13,8))=='water'
        assert block(g,(23,13,16))=='lever' and g[23,13,16][1]['powered']=='false'
        assert all(block(g,p)=='redstone_wire' for p in ((23,13,17),(24,13,17)))
        assert block(g,(25,13,17))=='air' and block(g,(26,13,17))=='redstone_lamp'
        assert g[26,13,17][1]['lit']=='false'
        table=g[24,13,16][2]['LootTable'].removeprefix('riftstrata:')
        assert item_counts(table)['minecraft:redstone']>=3
        assert sign(g,(25,13,16))[1]['translate']=='riftstrata.abyss.sign.repair_ring'
    wreck=raw('abyss/large_wreck_hull')
    brush(wreck,(31,8,11),'dark_oak_planks')
    assert sign(wreck,(30,8,11))[2]['text']=='轻刷寻找线索'
    for x in (36,69):
        assert_bubble(wreck,x,16,4,26,False);assert_bubble(wreck,x+2,16,4,26,True)
        assert all(block(wreck,(x+1,y,16))=='water' for y in range(4,27))
    loot=Counter(r[2].get('LootTable') for r in wreck.values() if 'LootTable'in r[2])
    assert loot['riftstrata:chests/abyss/large_wreck_captain']==1
    reward=item_counts('chests/abyss/large_wreck_captain')
    recipe=json.loads((DATA/'recipes/abyssal_conch.json').read_text())
    req=Counter(recipe['key'][c]['item'] for line in recipe['pattern'] for c in line if c!=' ')
    assert all(reward[k]>=n for k,n in req.items()) and reward['riftstrata:record_sunken_ship']==1
    archaeology=json.loads((DATA/'loot_tables/archaeology/wreck.json').read_text())
    assert 'riftstrata:archaeology_reward' in json.dumps(archaeology) and '"wreck"' in json.dumps(archaeology)
    craft=(JAVA/'crafts/CraftCollections.java').read_text();client=(JAVA.parent/'client/CraftRecordClient.java').read_text()
    assert 'record("record_sunken_ship",9,76)' in craft and '"record_sunken_ship"' in client
    sounds=json.loads((ASSETS/'sounds.json').read_text())
    assert any(s['name']=='riftstrata:records/record_sunken_ship' for s in sounds['record_sunken_ship']['sounds'])
    assert (ASSETS/'sounds/records/record_sunken_ship.ogg').stat().st_size>0
    assert 'Map.entry("riftstrata:chests/abyss/large_wreck_captain","deep_sea_trench")' in (JAVA/'longnight/FieldRouteLoot.java').read_text()
    # Old facilities: exact repair mechanisms, no resource substitution.
    supply=raw('ancient/facility/shallow_supply')
    assert block(supply,(3,4,7))=='air' and block(supply,(4,4,7))=='cut_copper'
    assert all(block(supply,(x,4,z))=='air' for x in (4,5) for z in range(4,7))
    assert item_counts(supply[7,5,6][2]['LootTable'].removeprefix('riftstrata:'))['riftstrata:abyss_fish_soup']==1
    lift=raw('ancient/facility/water_lift_station')
    assert lift[6,1,10][2]['Items']==[{'Slot':0,'id':'minecraft:soul_sand','Count':1}]
    assert block(lift,(8,1,15))=='cracked_deepslate_bricks'
    assert all(block(lift,(8,y,15))=='water' for y in range(2,10))
    assert all(block(lift,(5,y,16))=='ladder' and block(lift,(4,y,16))=='deepslate_bricks' for y in range(1,11))
    light=raw('facility/coastal_lighthouse_narrow')
    assert (3,16,3) not in light and block(light,(3,15,3))=='chiseled_deepslate'
    for q in ((2,16,3),(3,16,2),(4,16,3)):assert light[q][:2]==('redstone_lamp',{'lit':'false'})
    assert sign(light,(5,15,4))[0]['text']=='空座放红石块'
    writer=(JAVA/'abyss/MarineAdaptivePiece.java').read_text()
    assert 'source.getString("LootTable").equals(real.getString("LootTable"))' in writer
    assert 'source.getList("Items",Tag.TAG_COMPOUND).equals(real.getList("Items",Tag.TAG_COMPOUND))' in writer
    # The old lighthouse socket is omitted intentionally, adaptive fresh writer makes it actual AIR.
    assert 'y>=15&&x>=1&&x<=5&&z>=1&&z<=5' in writer and 'out.put(local(x,y,z),Blocks.AIR.defaultBlockState())' in writer
    print('PASS source-only: 3 exact root aliases, supported archaeology, 3 bubble lanes/root, conduit and lamp repair, wreck 4 returns + guaranteed conch/disc, 3 original facility mechanisms. Native interaction and oxygen pending.')
if __name__=='__main__':main()
