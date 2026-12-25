"""Synthetic decoder/guard regressions, not an execution of Forge or combat."""
import array, contextlib, copy, gzip, io, json, struct, tempfile, unittest, uuid, zlib
from pathlib import Path
from types import SimpleNamespace as Ns
import cold

def encode(root):
    def text(s):
        b=s.encode();return struct.pack(">H",len(b))+b
    def tag(v):
        if isinstance(v,dict):return 10,b"".join(bytes([t])+text(k)+b for k,w in v.items() for t,b in [tag(w)])+b"\0"
        if isinstance(v,array.array):
            u=list(v);return 11,struct.pack(">i",len(u))+b"".join(struct.pack(">i",x) for x in u)
        if isinstance(v,list):
            entries=[tag(u) for u in v];t=entries[0][0] if entries else 0
            if any(k!=t for k,b in entries):raise AssertionError(v)
            return 9,bytes([t])+struct.pack(">i",len(entries))+b"".join(b for k,b in entries)
        if isinstance(v,bool):return 1,bytes([int(v)])
        if isinstance(v,str):return 8,text(v)
        if isinstance(v,float):return 6,struct.pack(">d",v)
        if isinstance(v,int):
            return (3,struct.pack(">i",v)) if -(1<<31)<=v<1<<31 else (4,struct.pack(">q",v))
        raise AssertionError(v)
    return bytes([10,0,0])+tag(root)[1]
def region(p,e):
    b=b"\x02"+zlib.compress(encode(e));n=(len(b)+4+4095)//4096
    p.parent.mkdir(exist_ok=True)
    p.write_bytes(((2<<8)+n).to_bytes(4,"big")+bytes(8192-4)+(len(b).to_bytes(4,"big")+b).ljust(n*4096,b"\0"))
def uid(s):return array.array("i",struct.unpack(">iiii",uuid.UUID(s).bytes))
class DirectoryChecks(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.addCleanup(self.temp.cleanup)
        self.base=Path(self.temp.name);self.d=self.base/"source";self.d.mkdir();self.copy=self.base/"RiftResidentQA-hermit";self.r=self.base/"proof.json";self.h=self.base/"warm.json"
        self.seed=948123;self.root=[0,0];self.es=[];parts=[]
        seq=[("ROOT","abyss/trench_living_route")]+[("BODY","abyss/district/body_"+k) for k in cold.SPEC]+[("SHAFT","abyss/district/shaft_up")]*20+[("GALLERY","abyss/district/gallery")]*8+[("TURN","abyss/district/turn_ws")]*4+[("MARKER","abyss/district/marker")]*24
        for i,(role,p) in enumerate(seq):
            key="riftstrata:"+p;parts.append({"MarineRole":role,"MarineAsset":key,"MarineFormat":1,"id":"riftstrata:marine_adaptive","MarineRoot":0,"PosX":i,"PosY":0,"PosZ":0,"BB":[0,0,0,24,26,24],"pool_element":{"location":key,"element_type":"minecraft:single_pool_element","processors":"minecraft:empty","projection":"rigid"}})
        self.rootnbt={"Status":"minecraft:full","xPos":0,"zPos":0,"structures":{"starts":{"riftstrata:abyss_trench":{"id":"riftstrata:abyss_trench","ChunkX":0,"ChunkZ":0,"Children":parts}}}}
        (self.d/"session.lock").write_bytes(b"test-only")
        (self.d/"level.dat").write_bytes(gzip.compress(encode({"Data":{"WorldGenSettings":{"seed":self.seed}}})))
        region(self.d/"region/r.0.0.mca",self.rootnbt)
        for name,sites in cold.SPEC.items():
            for i,(kind,x,y,z) in enumerate(sites):
                self.es.append({"UUID":uid(cold.expected(self.seed,self.root,name,i)),"id":cold.IDS[kind],"Health":10.0,"DeathTime":0,"PersistenceRequired":True,"Pos":[x+.5,y+0.,z+.5]})
        region(self.d/"entities/r.0.0.mca",{"Entities":self.es})
    def prepare(self):
        args=Ns(donor=self.d,copy=self.copy,receipt=self.r,rx=0,rz=0,seed=self.seed,case="hermit")
        with contextlib.redirect_stdout(io.StringIO()):cold.prep(args)
        (self.copy/"session.lock").write_bytes(b"copy");return json.loads(self.r.read_text())
    def warm(self,d):
        v=d["victim"];others=[e for e in self.es if cold.uid(list(e["UUID"]))!=v]
        region(self.copy/"entities/r.0.0.mca",{"Entities":others})
        k={100:"boots",101:"leggings",102:"chestplate",103:"helmet",0:"sword"}
        inv=[{"id":"minecraft:iron_"+t,"Slot":s,"Count":1,"tag":{"Damage":1}} for s,t in k.items()]
        inv.append({"id":"riftstrata:raw_crab","Slot":1,"Count":1})
        p={"UUID":uid(str(cold.ACTOR)),"Health":17.5,"playerGameType":0,"Inventory":inv}
        directory=self.copy/"playerdata";directory.mkdir();(directory/f"{cold.ACTOR}.dat").write_bytes(gzip.compress(encode(p)))
        h={"case":"hermit","actor":str(cold.ACTOR),"victim":v,"food":"riftstrata:raw_crab","picked":1,"removed":"KILLED","seenRemoved":True,"creditedDeath":True,"naturalPickup":True,"attackPackets":2,"authoredWarning":True,"contactHpLoss":2.5,"dropUuids":[str(uuid.uuid4())]}
        self.h.write_text(json.dumps(h));return others
    def verify(self):
        with contextlib.redirect_stdout(io.StringIO()):cold.verify(Ns(receipt=self.r,hot=self.h))
    def test_pair_and_corpse_and_donor_drift(self):
        d=self.prepare();others=self.warm(d);self.verify()
        dead=copy.deepcopy(next(e for e in self.es if cold.uid(list(e["UUID"]))==d["victim"]));dead.update(Health=0.,DeathTime=11)
        region(self.copy/"entities/r.0.0.mca",{"Entities":others+[dead]})
        with self.assertRaisesRegex(ValueError,"corpse persisted"):self.verify()
        region(self.copy/"entities/r.0.0.mca",{"Entities":others})
        (self.d/"extra").write_text("different");self.assertRaisesRegex(ValueError,"source changed",self.verify)
    def test_full_uuid_contract_and_mixed_layout(self):
        pieces=self.rootnbt["structures"]["starts"]["riftstrata:abyss_trench"]["Children"]
        for piece in pieces:
            if piece["MarineRole"]=="BODY":
                piece["MarineAsset"]+="_full";piece["pool_element"]["location"]=piece["MarineAsset"];piece["BB"]=[0,0,0,30,26,30]
        region(self.d/"region/r.0.0.mca",self.rootnbt)
        self.assertRaisesRegex(ValueError,"source lacks full exact",self.prepare) # original UUIDs cannot prove new native body IDs
        for name,sites in cold.SPEC.items():
            for i,_ in enumerate(sites):
                for e in self.es:
                    if cold.uid(list(e["UUID"]))==cold.expected(self.seed,self.root,name,i):e["UUID"]=uid(cold.expected(self.seed,self.root,name,i,True))
        region(self.d/"entities/r.0.0.mca",{"Entities":self.es});d=self.prepare();self.assertEqual(d["layout"],"full");self.assertEqual(d["victim"],cold.expected(self.seed,self.root,"market",0,True));self.warm(d);self.verify()
        body=next(p for p in pieces if p["MarineRole"]=="BODY");body["MarineAsset"]=body["MarineAsset"].removesuffix("_full");body["pool_element"]["location"]=body["MarineAsset"]
        region(self.d/"region/r.0.0.mca",self.rootnbt);self.assertRaisesRegex(ValueError,"not all five bodies",cold.start_ref,self.d,self.seed,self.root)
    def test_duplicate(self):
        region(self.d/"entities/r.0.0.mca",{"Entities":self.es+[self.es[0]]})
        self.assertRaisesRegex(ValueError,"duplicate target",self.prepare)
    def test_legacy_piece(self):
        self.rootnbt["structures"]["starts"]["riftstrata:abyss_trench"]["Children"][10]["MarineFormat"]=0
        region(self.d/"region/r.0.0.mca",self.rootnbt);self.assertRaisesRegex(ValueError,"foreign/legacy",self.prepare)
    def test_foreign_template(self):
        self.rootnbt["structures"]["starts"]["riftstrata:abyss_trench"]["Children"][5]["pool_element"]["location"]="minecraft:village/test"
        region(self.d/"region/r.0.0.mca",self.rootnbt);self.assertRaisesRegex(ValueError,"incorrect native source",self.prepare)
    def test_wrong_source_target(self):
        d=self.prepare();self.warm(d);h=json.loads(self.h.read_text());h["victim"]=str(uuid.uuid4());self.h.write_text(json.dumps(h))
        self.assertRaisesRegex(ValueError,"mismatched identity",self.verify)
if __name__=="__main__":unittest.main()
