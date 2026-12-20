"""Standalone synthetic serialization and counting test; not gameplay evidence."""
import gzip
from pathlib import Path
import struct
from tempfile import TemporaryDirectory
import unittest
import zlib
import collect_saved_population as C
BYTE, INT, LONG, DOUBLE, STR, LIST, COMPOUND, INTS, LONGS = (1,3,4,6,8,9,10,11,12)

def plain(value):
    return struct.pack(">H",len(value.encode()))+value.encode()

def tag(name,t,v):
    return bytes((t,))+plain(name)+payload(t,v)

def payload(t,v):
    if t in (BYTE,INT,LONG,DOUBLE):
        return struct.pack({BYTE:">b",INT:">i",LONG:">q",DOUBLE:">d"}[t],v)
    if t==STR:
        return plain(v)
    if t==LIST:
        subtype,atoms=v
        return struct.pack(">Bi",subtype,len(atoms))+b"".join(payload(subtype,item) for item in atoms)
    if t==COMPOUND:
        return b"".join(tag(name,kind,x) for name,(kind,x) in v.items())+b"\0"
    if t in (INTS,LONGS):
        return struct.pack(">i",len(v))+struct.pack(">"+("i" if t==INTS else "q")*len(v),*v)
    raise ValueError(t)

def write_region(path,cx,cz,doc):
    path.mkdir(parents=True,exist_ok=True)
    content=zlib.compress(tag("",COMPOUND,doc))
    frame=struct.pack(">IB",len(content)+1,2)+content
    assert len(frame)<4096
    header=bytearray(8192)
    i=(cx % 32+32*(cz % 32))*4
    header[i:i+4]=b"\0\0\2\1"
    (path/f"r.{cx//32}.{cz//32}.mca").write_bytes(header+frame.ljust(4096,b"\0"))

class CollectorTest(unittest.TestCase):
    def test_join_biome_species_boundary_and_duplicate(self):
        with TemporaryDirectory() as tmp:
            root=Path(tmp)
            data=C.DIMENSION
            (root/"level.dat").write_bytes(gzip.compress(tag("",COMPOUND,{"Data":(COMPOUND,{
                "Time":(LONG,200),"Difficulty":(BYTE,2),"WorldGenSettings":(COMPOUND,{"seed":(LONG,-50119)})})})))
            section={"Y":(BYTE,4),"biomes":(COMPOUND,{"palette":(LIST,(STR,["riftstrata:far_rift_starlit_woods",
                    "riftstrata:far_rift_shattered_court"])),"data":(LONGS,[-1])})}
            write_region(root/data/"region",-1,0,{"xPos":(INT,-1),"zPos":(INT,0),"Status":(STR,"minecraft:full"),
                                                    "sections":(LIST,(COMPOUND,[section]))})
            who={"id":(STR,"riftstrata:lost_sentinel"),"UUID":(INTS,[3,4,5,6]),
                 "Pos":(LIST,(DOUBLE,[-.1,64,1.5])),"PatrolPost":(LONG,17),"PatrolPhase":(INT,1)}
            write_region(root/data/"entities",-1,0,{"Position":(INTS,[-1,0]),"Entities":(LIST,(COMPOUND,[who]))})
            obs=C.collect(root,[(-1,0)],0,0,128)
            self.assertEqual(obs["seed"],-50119)
            self.assertEqual(obs["counts"],{"full":1,"saved_entity_chunks":1})
            self.assertEqual(obs["observed_counts_by_species"]["lost_sentinel"],1)
            sample,=obs["entities"]
            self.assertEqual(sample["exact_saved_biome"],"riftstrata:far_rift_shattered_court")
            self.assertTrue(sample["current_position_in_spawn_biome"])
            self.assertEqual(sample["PatrolPost"],17)
            self.assertEqual(sample["uuid"],"00000003-0000-0004-0000-000500000006")
            self.assertEqual(C.collect(root,[(0,0)],0,0,128)["counts"],{"unsaved_or_partial":1})
            write_region(root/data/"entities",-1,0,{"Position":(INTS,[-1,0]),"Entities":(LIST,(COMPOUND,[who,who]))})
            with self.assertRaisesRegex(ValueError,"Duplicate saved entity UUID"):
                C.collect(root,[(-1,0)],0,0,128)

    def test_log_marks_population_commands(self):
        with TemporaryDirectory() as tmp:
            f=Path(tmp)/"commands.txt"
            f.write_text("save-all flush\nexecute in riftstrata:far_rift run summon riftstrata:star_deer ~ ~ ~\nforceload add 0 0\n")
            self.assertEqual(C.command_receipt(f)["setup_or_population_mutation_lines"],[2,3])

if __name__=="__main__":
    unittest.main(verbosity=2)
