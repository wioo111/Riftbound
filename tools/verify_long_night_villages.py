"""Prove the authored routes stay connected after rebuilding the three village pieces."""
import gzip
import json
from generate_long_night_villages import author, products, CAPS, VARIANTS, VIEW, ROOT

def contents(blocks,p):
    return blocks.get(p,("unwritten",))[0]
def clear(blocks,x,y,z):
    for dy in (1,2): assert contents(blocks,(x,y+dy,z))=="air", (x,y,z,dy)
def main():
    for kind in VARIANTS:
        b,e=author(kind)
        for x in range(34):
            y=min(5,x,33-x)
            assert contents(b.blocks,(x,y,1)) in {"coarse_dirt","stone_brick_stairs",VARIANTS[kind][1]}
            clear(b.blocks,x,y,1)
        for z in range(10,16):
            y=max(2,5-(z-10)) if z<15 else 1
            assert contents(b.blocks,(6,y,z))!="air"
            clear(b.blocks,6,y,z)
        for x in (5,12,21,26):
            for z in range(4,11):
                assert contents(b.blocks,(x,5,z))!="air"
                assert contents(b.blocks,(x,6,z))=="air"
                assert contents(b.blocks,(x,7,z))=="air"
        for x,inner,other in ((0,1,6),(33,32,27)):
            for y in range(1,6):
                assert contents(b.blocks,(x,y,3))=="ladder"
                assert contents(b.blocks,(inner,y,3)) not in {"unwritten","air"}
            for step in range(min(inner,other),max(inner,other)+1):
                assert contents(b.blocks,(step,5,3)).endswith("_planks")
                clear(b.blocks,step,5,3)
        for y in range(1,4):
            for z in range(15,21):
                assert contents(b.blocks,(4,y,z))==VARIANTS[kind][1]
                assert contents(b.blocks,(10,y,z))==VARIANTS[kind][1]
            for x in range(4,11):
                assert contents(b.blocks,(x,y,21))==VARIANTS[kind][1]
        assert contents(b.blocks,VIEW["road"])=="air"
        assert contents(b.blocks,(4,6,12))=="bell"
        assert contents(b.blocks,(4,5,12)).endswith("_planks") or contents(b.blocks,(4,5,12))==VARIANTS[kind][1]
        assert contents(b.blocks,(4,6,11))=="air"
        assert contents(b.blocks,(4,7,11))=="air"
        assert contents(b.blocks,VIEW["grave_door"])=="iron_door"
        assert contents(b.blocks,(7,3,17))=="iron_door"
        assert contents(b.blocks,(7,1,17))=="chiseled_stone_bricks"
        assert contents(b.blocks,(8,2,17))=="barrel"
        assert contents(b.blocks,(6,1,17))==VARIANTS[kind][1]
        assert contents(b.blocks,(6,2,17))=="air"
        assert contents(b.blocks,(6,3,17))=="air"
        assert contents(b.blocks,CAPS["crypt"])=="barrel"
        assert contents(b.blocks,(5,1,18))=="sea_lantern"
        assert contents(b.blocks,(5,2,18))=="air"
        assert all(b.blocks.get((x,y,z),("",(),None))[0] not in {"lantern","soul_lantern","ladder","stone_brick_stairs"}
                   for x in range(5,10) for y in range(1,4) for z in range(15,21))

        assert all(contents(b.blocks,(6,max(2,5-(z-10)),z))==VARIANTS[kind][1] for z in range(11,15))
        for key,p in CAPS.items():
            if key=="crypt": continue
            assert contents(b.blocks,p)=="barrel", (kind,key)
        cages=[pos for pos,cell in b.blocks.items() if cell[0]=="spawner"]
        if kind=="lost_village":
            assert cages==[(13,6,15)], cages
            cage=b.blocks[cages[0]][2]
            assert cage["ForgeData"]==(10,{"RiftstrataLostForgeCage":(1,1)})
            assert cage["SpawnData"]==(10,{"entity":(10,{"id":(8,"riftstrata:coffin_revenant")})})
            for field,value in {"Delay":60,"MinSpawnDelay":100,"MaxSpawnDelay":160,"SpawnCount":1,
                    "MaxNearbyEntities":1,"RequiredPlayerRange":4,"SpawnRange":2}.items():
                assert cage[field]==(3,value),(field,cage[field])
            for x in (12,15):
                for z in (9,10,11):
                    assert contents(b.blocks,(x,5,z))=="mossy_cobblestone"
                    clear(b.blocks,x,5,z)
            assert contents(b.blocks,(15,6,14))=="anvil"
            assert contents(b.blocks,CAPS["blacksmith"])=="barrel"
        else:
            assert not cages, (kind,cages)
        assert [sum(item["nbt"][1]["id"][1]=="minecraft:villager" for item in e)]==[{"declining_village":2,"lost_village":0,"cursed_village":3}[kind]]
    for path,payload in products().items():
        old=(ROOT/path).read_bytes()
        if path.endswith(".nbt"): assert gzip.decompress(old)==gzip.decompress(payload)
        else: assert json.loads(old)==json.loads(payload)
    print("PASS: all variants; 102 dry road stations, 18 two-height crypt stations, 84 spur stations, template/table determinism")
if __name__=="__main__": main()
