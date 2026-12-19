"""Synthetic method-level fixtures for native receipt strictness; no runtime claim."""
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from uuid import UUID

import nbtlib as nbt
from read_echo_site import AIR, COURT, TIDE, PATH, Hold, structure, tide, court

ACTOR = UUID("11111111-2222-3333-4444-555555555555")
WRONG = UUID("11111111-2222-3333-4444-000000000000")
ORIGIN = (-32, 20, 32)


def pack(p):
    x,y,z=p
    value=((x&0x3ffffff)<<38)|((z&0x3ffffff)<<12)|(y&0xfff)
    return nbt.Long(value if value < (1<<63) else value-(1<<64))


def small_signed(n):
    n &= 0xffffffff
    return n if n < (1<<31) else n-(1<<32)


def id_tag(uid):
    return nbt.IntArray([small_signed(uid.int>>i) for i in (96,64,32,0)])


class SavedTerrain:
    def __init__(self, kind, template, rotation="CLOCKWISE_90"):
        chunk_coords = (-2,2)
        self.blocks = {}
        root = dict(PosX=ORIGIN[0],PosY=ORIGIN[1],PosZ=ORIGIN[2],rotation=rotation,
                    BB=(-70,20,-5,-2,80,70),pool_element=dict(location=template))
        self.data=dict(Status="minecraft:full",xPos=-2,zPos=2,structures=dict(starts={
            kind:dict(id=kind,ChunkX=-2,ChunkZ=2,Children=[root])}))
        self.info,self.world,self.inside=structure(self,chunk_coords,kind)

    def chunk(self,x,z):
        return self.data if (x,z)==(-2,2) else None

    def block(self,*coords):
        return self.blocks.get(coords, "minecraft:air")

    def put(self, local, name):
        self.blocks[self.world(local)] = "minecraft:"+name


def write(path, key, rows):
    path.parent.mkdir(exist_ok=True)
    nbt.File({"data":nbt.Compound({key:nbt.List[nbt.Compound](rows)})},gzipped=True).save(path)


class SavedEvidenceTests(unittest.TestCase):
    def test_tide_true_and_wrong_saved_gap(self):
        with TemporaryDirectory() as temp:
            save=Path(temp)
            terrain=SavedTerrain(TIDE,"riftbound:abyss/trench_living")
            for q,state in [((25,13,6),"conduit"),((25,13,8),"prismarine"),((25,12,8),"shroomlight"),((25,13,4),"prismarine")]:
                terrain.put(q,state)
            core,gap=terrain.world((25,13,6)),terrain.world((25,13,8))
            self.assertEqual(core,(-38,33,57))
            record=nbt.Compound(dict(Pos=pack(core),Gap=pack(gap),Expiry=nbt.Long(900),Active=nbt.Byte(1)))
            path=save/"data/riftbound_tidal_echo.dat"
            write(path,"Cores",[record])
            self.assertTrue(tide(terrain,terrain.world,terrain.inside,save,400,"active","current")["site_record"]["active"])
            record["Gap"]=pack(terrain.world((24,13,8)))
            write(path,"Cores",[record])
            with self.assertRaisesRegex(Hold,"wrong"):
                tide(terrain,terrain.world,terrain.inside,save,400,"active","current")
            write(path,"Cores",[record,record])
            with self.assertRaisesRegex(Hold,"Duplicate"):
                tide(terrain,terrain.world,terrain.inside,save,400,"active","current")

    def test_legacy_and_real_wrong_gap_controls(self):
        with TemporaryDirectory() as temp:
            save=Path(temp)
            terrain=SavedTerrain(TIDE,"riftbound:abyss/trench")
            terrain.put((25,12,8),"tuff")
            self.assertIsNone(tide(terrain,terrain.world,terrain.inside,save,400,"absent","legacy")["site_record"])
            with self.assertRaisesRegex(Hold,"fingerprints"):
                tide(terrain,terrain.world,terrain.inside,save,400,"absent","current")
            for q,state in [((25,13,6),"conduit"),((25,13,8),"water"),((25,12,8),"shroomlight"),
                            ((25,13,4),"prismarine"),((24,13,6),"conduit"),((24,13,8),"prismarine")]:
                terrain.put(q,state)
            wrong,wrong_gap=terrain.world((24,13,6)),terrain.world((24,13,8))
            self.assertIsNone(tide(terrain,terrain.world,terrain.inside,save,400,"absent","decoy",wrong,wrong_gap)["site_record"])
            record=nbt.Compound(dict(Pos=pack(wrong),Gap=pack(wrong_gap),Expiry=nbt.Long(900),Active=nbt.Byte(1)))
            write(save/"data/riftbound_tidal_echo.dat","Cores",[record])
            with self.assertRaisesRegex(Hold,"Wrong"):
                tide(terrain,terrain.world,terrain.inside,save,400,"absent","decoy",wrong,wrong_gap)

    def test_court_stored_victory_route_and_duplicate_uuid(self):
        with TemporaryDirectory() as temp:
            save=Path(temp)
            terrain=SavedTerrain(COURT,COURT,"COUNTERCLOCKWISE_90")
            for x,y,z in PATH:
                terrain.put((x,y-1,z),"polished_blackstone_bricks")
            terrain.put((6,1,8),"sea_lantern")
            home=terrain.world((8,1,9))
            good=nbt.Compound(dict(Home=pack(home),Victory=id_tag(ACTOR)))
            path=save/"data/riftbound_court_bypass_echo.dat"
            write(path,"Courts",[good])
            self.assertEqual(court(terrain,terrain.world,save,"victory",ACTOR,"clear")["path_tiles"],25)
            with self.assertRaisesRegex(Hold,"exact"):
                court(terrain,terrain.world,save,"victory",WRONG,"clear")
            terrain.put(PATH[5],"stone")
            self.assertEqual(court(terrain,terrain.world,save,"victory",ACTOR,"blocked")["route"],"blocked")
            with self.assertRaisesRegex(Hold,"clearance"):
                court(terrain,terrain.world,save,"victory",ACTOR,"clear")
            write(path,"Courts",[good,nbt.Compound(dict(Home=pack((0,20,0)),Victory=id_tag(ACTOR)))])
            with self.assertRaisesRegex(Hold,"Duplicate"):
                court(terrain,terrain.world,save,"victory",ACTOR,"blocked")


if __name__=="__main__":
    unittest.main()
