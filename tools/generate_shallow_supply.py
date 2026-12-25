"""Reproduce the native underwater supply bell and its tiny vanilla starter provision."""
import generate_ancient as n
from exploration_reward_loot import with_bonus

KEY="riftstrata:facility/shallow_supply"

def station():
    s=n.Build((11,9,11))
    s.box((0,0,0),(10,0,10),'prismarine_bricks')
    # A pass-through swim tunnel. The bell above is not required to cross from port to port.
    for x in (2,8):
        s.box((x,1,0),(x,3,10),'prismarine')
    s.box((3,1,0),(7,3,10),'water')
    s.box((2,4,2),(8,7,8),'prismarine_bricks')
    s.box((3,5,3),(7,6,7),'air')
    # Vertical source seal to a dry shelf. The wet tunnel never opens into a dry side wall.
    s.box((4,4,4),(5,4,6),'air')
    s.put(3,4,7,'air')  # optional missing standing tile; the main hatch stays independently available.
    s.put(3,3,7,'dark_prismarine')
    s.put(4,4,7,'cut_copper')
    for x in (2,8): s.put(x,5,5,'glass')
    for p in ((3,3,3),(7,3,7),(5,7,5),(3,2,0),(7,2,0),(3,2,10),(7,2,10)):
        s.put(*p,'sea_lantern')
    s.put(5,8,5,'orange_stained_glass')
    s.put(6,6,4,'sea_lantern')
    s.put(7,5,6,'barrel',{'facing':'up','open':'false'},
          {'id':n.T('minecraft:barrel'),'LootTable':n.T('riftstrata:chests/facility/shallow_supply')})
    s.sign(7,5,4,['空气 / AIR','补给后从原孔下潜','Dive down hatch','Either port exits'],'12')
    s.sign(3,5,6,['补台 / REPAIR','铜边缺一块踏板','Fill side gap','Keep hatch open'],'0')
    return s

def write():
    station().write("facility/shallow_supply")
    n.j("worldgen/structure/facility/shallow_supply.json",{"type":"riftstrata:shallow_supply","start_pool":KEY,
         "biomes":"#riftstrata:has_structure/facility/shallow_supply","step":"surface_structures",
         "terrain_adaptation":"none","spawn_overrides":{}})
    n.j("worldgen/template_pool/facility/shallow_supply.json",{"name":KEY,"fallback":"minecraft:empty",
         "elements":[{"weight":1,"element":{"element_type":"minecraft:single_pool_element",
             "location":"riftstrata:ancient/facility/shallow_supply","processors":"minecraft:empty","projection":"rigid"}}]})
    n.j("worldgen/structure_set/shallow_supply.json",{"structures":[{"structure":KEY,"weight":1}],
         "placement":{"type":"minecraft:random_spread","spacing":40,"separation":18,"salt":116660173,
             "exclusion_zone":{"other_set":"minecraft:ocean_monuments","chunk_count":7}}})
    n.j("tags/worldgen/biome/has_structure/facility/shallow_supply.json",{"replace":False,
         "values":["minecraft:ocean","minecraft:cold_ocean","minecraft:lukewarm_ocean"]})
    n.j("loot_tables/chests/facility/shallow_supply.json",with_bonus("facility/shallow_supply",{"type":"minecraft:chest","pools":[{
         "rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:dried_kelp",
                              "functions":[{"function":"minecraft:set_count","count":4}]}]},
         {"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:glass_bottle"}]}]}))
if __name__=="__main__": write()
