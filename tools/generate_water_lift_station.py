"""Optional natural host for the exact #93 module. Never rebuild or edit its raw NBT."""
import generate_ancient as n
from generate_facility_water_lift import lift
KEY="riftstrata:facility/water_lift_station"
SHIFT=(4,0,11)
SIZE=(20,13,22)

def station():
    a=n.Build(SIZE)
    for (x,y,z),state in lift(live_signs=True).blocks.items():
        aa,bb,cc=x+SHIFT[0],y+SHIFT[1],z+SHIFT[2]
        a.blocks[aa,bb,cc]=state
    # North lower vestibule: structurally outside the module. Rise to grade by vanilla stone stairs.
    a.box((7,0,10),(9,0,10),"deepslate_tiles")
    a.box((7,1,10),(9,3,10),"air")
    for i in range(8):
        y,z=1+i,9-i
        for x in (7,8,9):
            a.box((x,0,z),(x,y-1,z),"deepslate_tiles")
            a.put(x,y,z,"deepslate_tile_stairs",{"facing":"north","half":"bottom","shape":"straight","waterlogged":"false"})
            a.box((x,y+1,z),(x,y+3,z),"air")
        for x in (6,10):
            a.box((x,max(0,y-1),z),(x,y+2,z),"deepslate_bricks")
        if i in (2,5):
            a.put(6,y+2,z,"ochre_froglight")
    a.box((7,8,0),(9,8,1),"deepslate_tiles")
    a.box((7,9,0),(9,11,1),"air")
    a.put(6,9,1,"deepslate_bricks")
    a.sign(6,10,1,["旧水梯 / LIFT","向下到维修口","Lower repair bay","Dry bypass inside"])
    # One usable material in a normal barrel, not a recurring reward.
    a.put(6,0,10,"deepslate_tiles")
    a.put(6,1,10,"barrel",{"facing":"up","open":"false"},{
        "id":n.T("minecraft:barrel"),
        "Items":n.L(10,[{"Slot":n.B(0),"id":n.T("minecraft:soul_sand"),"Count":n.B(1)}])})
    # Upper original east threshold x12,y9,z12..13 connects to an independently dry surface path.
    a.box((13,8,12),(19,8,14),"deepslate_tiles")
    a.box((13,9,12),(19,11,14),"air")
    for x in range(13,20):
        for z in (11,15): a.put(x,9,z,"deepslate_bricks")
    a.put(16,9,15,"ochre_froglight")
    a.sign(18,10,15,["上口 / UPPER","水梯或干梯下行","Water or ladder","No key needed"])
    return a

def write():
    station().write("facility/water_lift_station")
    n.j("worldgen/structure/facility/water_lift_station.json",{"type":"riftstrata:water_lift_station",
        "start_pool":KEY,"biomes":"#riftstrata:has_structure/facility/water_lift_station",
        "step":"surface_structures","terrain_adaptation":"none","spawn_overrides":{}})
    n.j("worldgen/template_pool/facility/water_lift_station.json",{"name":KEY,"fallback":"minecraft:empty",
        "elements":[{"weight":1,"element":{"element_type":"minecraft:single_pool_element",
            "location":"riftstrata:ancient/facility/water_lift_station","processors":"minecraft:empty","projection":"rigid"}}]})
    n.j("worldgen/structure_set/water_lift_station.json",{"structures":[{"structure":KEY,"weight":1}],
        "placement":{"type":"minecraft:random_spread","salt":116660177,"spacing":39,"separation":19,
            "exclusion_zone":{"other_set":"riftstrata:ancient_waystations","chunk_count":8}}})
    n.j("tags/worldgen/biome/has_structure/facility/water_lift_station.json",{"replace":False,
        "values":["minecraft:stony_peaks","minecraft:windswept_hills","minecraft:windswept_forest"]})
if __name__=="__main__":write()
