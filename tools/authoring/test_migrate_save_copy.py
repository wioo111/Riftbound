import gzip
import json
from pathlib import Path
import struct
import tempfile
import unittest
import zlib

from migrate_save_copy import SECTOR, conversion, migrate, region, payload

OLD="examplelegacy"
def string(s):
    data=s.encode();return struct.pack(">H",len(data))+data

def nbt(name, value):
    return b"\x0a\x00\x00\x08"+string(name)+string(value)+b"\x00"

def fixture(data):
    c=zlib.compress(data);packet=struct.pack(">I",len(c)+1)+b"\x02"+c
    out=bytearray(2*SECTOR)
    out[:4]=b"\x00\x00\x02\x01";out[SECTOR:SECTOR+4]=b"\x00\x00\x00\x2a"
    return bytes(out)+packet+b"\x00"*(SECTOR-len(packet))

class SaveTest(unittest.TestCase):
    def test_native_region_roundtrip(self):
        src=fixture(nbt("id",OLD+":far_rift"))
        new=region(src,conversion(OLD))
        n=struct.unpack_from(">I",new,2*SECTOR)[0]
        self.assertEqual(zlib.decompress(new[2*SECTOR+5:2*SECTOR+4+n]),nbt("id","riftstrata:far_rift"))
        self.assertEqual(src[SECTOR:2*SECTOR],new[SECTOR:2*SECTOR])
        self.assertEqual(region(new,conversion(OLD)),new)
    def test_disjoint_save_copy(self):
        with tempfile.TemporaryDirectory() as temp:
            p=Path(temp); src=p/"original"; dst=p/"converted";src.mkdir()
            a=gzip.compress(nbt("Dimension",OLD+":far_rift"))
            (src/"level.dat").write_bytes(a)
            d=src/"dimensions"/OLD/"far_rift"/"region";d.mkdir(parents=True)
            (d/"r.0.0.mca").write_bytes(fixture(nbt("id",OLD+":boss")))
            (src/"advancements").mkdir()
            (src/"advancements"/"player.json").write_text(json.dumps({OLD+":journey":{"done":True}}))
            result=migrate(src,dst,OLD)
            self.assertEqual(result["files"],3)
            self.assertEqual((src/"level.dat").read_bytes(),a)
            self.assertIn(b"riftstrata:far_rift",gzip.decompress((dst/"level.dat").read_bytes()))
            self.assertTrue((dst/"dimensions/riftstrata/far_rift/region/r.0.0.mca").exists())
            self.assertIn("riftstrata:journey",json.loads((dst/"advancements"/"player.json").read_text()))
            with self.assertRaises(ValueError):migrate(src,dst,OLD)
    def test_collision_and_malformed_are_atomic(self):
        with tempfile.TemporaryDirectory() as temp:
            p=Path(temp);src=p/"original";src.mkdir()
            a=gzip.compress(nbt("Dimension",OLD+":far_rift"))
            (src/"level.dat").write_bytes(a)
            (src/"advance.json").write_text(json.dumps({OLD+":a":1,"riftstrata:a":2}))
            with self.assertRaises(ValueError):migrate(src,p/"target",OLD)
            self.assertFalse((p/"target").exists())
            self.assertEqual(list(p.iterdir()),[src])
            (src/"advance.json").unlink()
            raw=bytearray(fixture(nbt("id",OLD+":boss")));raw[2*SECTOR+4]=0x82
            (src/"r.0.0.mca").write_bytes(raw)
            with self.assertRaises(ValueError):migrate(src,p/"target",OLD)
            self.assertFalse((p/"target").exists())
    def test_external_region_and_repeat_detection(self):
        with tempfile.TemporaryDirectory() as temp:
            p=Path(temp);src=p/"original";src.mkdir()
            (src/"level.dat").write_bytes(gzip.compress(nbt("Dimension",OLD+":far_rift")))
            regiondir=src/"region";regiondir.mkdir()
            stub=bytearray(3*SECTOR)
            stub[0:4]=b"\x00\x00\x02\x01"
            stub[2*SECTOR:2*SECTOR+5]=struct.pack(">I",1)+b"\x82"
            (regiondir/"r.-1.2.mca").write_bytes(stub)
            (regiondir/"c.-32.64.mcc").write_bytes(zlib.compress(nbt("id",OLD+":mob")))
            dst=p/"converted"
            migrate(src,dst,OLD)
            self.assertEqual(zlib.decompress((dst/"region/c.-32.64.mcc").read_bytes()),nbt("id","riftstrata:mob"))
            self.assertEqual((dst/"region/r.-1.2.mca").read_bytes(),bytes(stub))
            with self.assertRaises(ValueError):migrate(dst,p/"repeat",OLD)
            (regiondir/"c.0.0.mcc").write_bytes(zlib.compress(nbt("id",OLD+":orphan")))
            with self.assertRaises(ValueError):migrate(src,p/"orphan",OLD)
            self.assertFalse((p/"orphan").exists())
    def test_token_boundaries(self):
        f=conversion(OLD)
        self.assertEqual(f(b"notexamplelegacy:thing"),b"notexamplelegacy:thing")
        self.assertEqual(f(b"examplelegacyish"),b"examplelegacyish")
        self.assertEqual(f(b"ExamplelegacyBloodNightSeenDay"),b"RiftstrataBloodNightSeenDay")
        self.assertEqual(f(b"RiftstrataSmithing"),b"RiftstrataSmithing")
        self.assertEqual(f(b'execute in examplelegacy:far_rift'),b'execute in riftstrata:far_rift')
        self.assertEqual(f(b'examplelegacy_encounter'),b'riftstrata_encounter')

if __name__=="__main__":unittest.main()
