"""Generate sparse vanilla allium roost patches in fresh Starlit Woods only (#304).
Uses a separate late decoration stage so the existing airstone step-9 index is untouched.
"""
from pathlib import Path
import json
ROOT=Path(__file__).resolve().parents[1]/'src/main/resources/data/riftstrata'
NAME='riftstrata:starlit_butterfly_bloom'
def typ(kind,**data):return {'type':'minecraft:'+kind,**data}
def write(path,obj):
    p=ROOT/(path+'.json');p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes((json.dumps(obj,indent=2,ensure_ascii=False)+'\n').encode())
def generate():
    allium={'Name':'minecraft:allium'}
    gate=typ('all_of',predicates=[
        typ('matching_blocks',offset=[0,0,0],blocks=['minecraft:air','minecraft:cave_air']),
        typ('matching_blocks',offset=[0,-1,0],blocks=['minecraft:moss_block']),
        typ('would_survive',offset=[0,0,0],state=allium)])
    flower={'feature':typ('simple_block',config={'to_place':typ('simple_state_provider',state=allium)}),
            'placement':[typ('block_predicate_filter',predicate=gate)]}
    write('worldgen/configured_feature/starlit_butterfly_bloom',typ('random_patch',
          config={'tries':6,'xz_spread':2,'y_spread':1,'feature':flower}))
    write('worldgen/placed_feature/starlit_butterfly_bloom',{
          'feature':NAME,'placement':[typ('rarity_filter',chance=12),typ('in_square'),
            typ('heightmap',heightmap='MOTION_BLOCKING_NO_LEAVES'),typ('biome')]})
    write('forge/biome_modifier/starlit_butterfly_bloom',{
        'type':'forge:add_features','biomes':['riftstrata:far_rift_starlit_woods'],
        'features':[NAME],'step':'top_layer_modification'})
if __name__=='__main__':generate()
