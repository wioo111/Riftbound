"""Prepare an isolated source-verified combat copy; re-open real saved Level/Player/Entity NBT. Never opens a running world for write."""
import argparse, contextlib, fcntl, gzip, hashlib, json, math, shutil, struct, sys, uuid, zlib
from collections import Counter
from pathlib import Path
ROOT=Path(__file__).resolve().parents[4]
sys.path[:0]=[str(ROOT/'tools/world'),str(ROOT/'tools')]
from check_abyss import nbt_lite
from check_district_residents import SPEC, need
ACTOR=uuid.UUID("337d0000-0000-4000-8000-000000000001")
IDS={"HERMIT":"riftstrata:wreck_hermit","STALKER":"riftstrata:abyss_stalker","JELLY":"riftstrata:lantern_jelly"}
CASES={"hermit":("market",0,"riftstrata:raw_crab",2),"stalker":("archive",0,"riftstrata:raw_shark",3)}
def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream,"sha256").hexdigest()
@contextlib.contextmanager
def stopped(world):
    # Java RegionServer's SessionLock is a POSIX byte-range lock. Do not create/edit a donor lock.
    with (world/"session.lock").open("rb") as f:
        try:fcntl.lockf(f,fcntl.LOCK_SH|fcntl.LOCK_NB)
        except OSError as ex:raise ValueError("world in use; take a gracefully stopped donor") from ex
        yield
def manifest(world):
    rows={}
    for p in sorted(world.rglob("*")):
        need(not p.is_symlink(),("symlink in private QA source",p))
        if p.is_file() and p.name!="session.lock":rows[p.relative_to(world).as_posix()]=digest(p)
    need("level.dat" in rows and any(s.startswith("entities/r.") for s in rows),"missing level/entities")
    return rows
def chunk(path, index):
    with path.open("rb") as f:
        f.seek(4*index);loc=int.from_bytes(f.read(4),"big")
        if not loc:return None
        offset,count=loc>>8,loc&255
        need(offset>=2 and count>0,("invalid sector",path,index,loc))
        f.seek(offset*4096);length=struct.unpack(">I",f.read(4))[0];codec=f.read(1)[0]
        need(1 < length <=count*4096-4,("invalid chunk length",length))
        need(codec in (1,2,3),("external/unknown region record requires explicit review",codec))
        data=f.read(length-1);need(len(data)==length-1,("incomplete record",path))
        return nbt_lite(gzip.decompress(data) if codec==1 else zlib.decompress(data) if codec==2 else data)
def uid(a):
    need(isinstance(a,list) and len(a)==4,("UUID int array",a))
    return str(uuid.UUID(bytes=b"".join((x&0xffffffff).to_bytes(4,"big") for x in a)))
def expected(seed,root,name,index,full=False):
    name=name+("_full" if full else "")
    msg=f"riftstrata:abyss/district:{seed}:{root[0]}:{root[1]}:riftstrata:abyss/district/body_{name}:{index}"
    return str(uuid.UUID(bytes=hashlib.md5(msg.encode(),usedforsecurity=False).digest(),version=3))
def population(world,ids):
    out={}
    for p in sorted(world.rglob("entities/r.*.*.mca")):
        with p.open("rb") as f:h=f.read(4096)
        need(len(h)==4096,("invalid header",p))
        for j in range(1024):
            if not int.from_bytes(h[4*j:4*j+4],"big"):continue
            row=chunk(p,j)
            def walk(e,passenger):
                i=uid(e["UUID"]) if "UUID" in e else None
                if i in ids:
                    need(i not in out,("duplicate target UUID",i))
                    out[i]={"id":e.get("id"),"pos":e.get("Pos"),"hp":e.get("Health"),"death":e.get("DeathTime"),
                            "persistent":bool(e.get("PersistenceRequired")),"passenger":passenger,"file":p.relative_to(world).as_posix()}
                for child in e.get("Passengers",[]):walk(child,True)
            for e in row.get("Entities",[]):walk(e,False)
    return out
def start_ref(world,seed,root):
    level=nbt_lite(gzip.decompress((world/"level.dat").read_bytes()))["Data"]
    need(level["WorldGenSettings"]["seed"]==seed,("native world seed",seed))
    x,z=root; start=chunk(world/f"region/r.{x//32}.{z//32}.mca",(x%32)+(z%32)*32)
    need(start["Status"] in ("full","minecraft:full") and (start["xPos"],start["zPos"])==(x,z),"native full root")
    st=start["structures"]["starts"]["riftstrata:abyss_trench"]
    need(st["id"]=="riftstrata:abyss_trench" and (st["ChunkX"],st["ChunkZ"])==(x,z) and len(st["Children"])==62,"natural serialized 62-piece start")
    bodies={};counts=Counter();origins=set()
    for piece in st["Children"]:
        role=piece["MarineRole"];key=piece["MarineAsset"]
        need(piece["id"]=="riftstrata:marine_adaptive" and piece["MarineFormat"]==1 and
             piece["MarineRoot"] & ((1<<64)-1)==((x&0xffffffff)|((z&0xffffffff)<<32)),"foreign/legacy native piece")
        el=piece["pool_element"]
        need(el.get("element_type")=="minecraft:single_pool_element" and el.get("location")==key and
             el.get("processors")=="minecraft:empty" and el.get("projection")=="rigid",("incorrect native source template",role,key))
        origin=tuple(piece[k] for k in ("PosX","PosY","PosZ"));need((role,origin) not in origins,("duplicate role and origin",role,origin))
        origins.add((role,origin));counts[role]+=1
        if role!="BODY":continue
        need(key.startswith("riftstrata:abyss/district/body_"),"invalid body source")
        asset=key.split("body_")[1];name=asset.removesuffix("_full");need(name not in bodies and name in SPEC and asset in (name,name+"_full"),("duplicate/alien body",name));bodies[name]={"box":piece["BB"],"full":asset.endswith("_full")}
    need(counts=={"ROOT":1,"BODY":5,"SHAFT":20,"GALLERY":8,"TURN":4,"MARKER":24},"incorrect component roster")
    need(bodies.keys()==SPEC.keys() and len({b["full"] for b in bodies.values()})==1,"not all five bodies of one version in one source")
    return bodies
def immutable_snap(world,seed,root):
    bodies=start_ref(world,seed,root)
    roster={expected(seed,root,name,i,bodies[name]["full"]):(name,IDS[s[0]]) for name,sites in SPEC.items() for i,s in enumerate(sites)}
    obs=population(world,roster)
    need(obs.keys()==roster.keys(),"source lacks full exact 15 native residents")
    for i,(name,kind) in roster.items():
        e=obs[i];box=bodies[name]["box"];point=e["pos"]
        need(e["file"].startswith("entities/") and e["id"]==kind and e["hp"]>0 and e["death"]==0 and e["persistent"] and not e["passenger"],("not in-situ living persistent source resident",i,e))
        need(all(box[j]-1<=math.floor(point[j])<=box[j+3]+1 for j in range(3)),("target no longer at original district",i,name,point,box))
    return obs
def separate(a,b):
    need(a!=b and a not in b.parents and b not in a.parents,("paths must be separate",a,b))
def prep(a):
    donor=a.donor.resolve(strict=True);dest=a.copy.resolve();separate(donor,dest)
    need(not dest.exists() and dest.name.startswith("RiftResidentQA-"),"new private copy required")
    receipt=a.receipt.resolve();separate(donor,receipt);separate(dest,receipt)
    need(not receipt.exists(),"do not overwrite evidence")
    root=[a.rx,a.rz];seed=a.seed;case=a.case
    name,index,food,maximum=CASES[case]
    with stopped(donor):
        before=manifest(donor);source=start_ref(donor,seed,root);full=source[name]["full"];victim=expected(seed,root,name,index,full);obs=immutable_snap(donor,seed,root)
        need(not(donor/"playerdata"/f"{ACTOR}.dat").exists(),"fixture player exists in donor")
        shutil.copytree(donor,dest,ignore=shutil.ignore_patterns("session.lock"))
        need(manifest(dest)==before and manifest(donor)==before,"donor/copy hash changed")
    record={"donor":str(donor),"copy":str(dest),"manifest":before,"residents":obs,"seed":seed,"root":root,
            "actor":str(ACTOR),"victim":victim,"case":case,"expectedFood":food,"maxFood":maximum,"layout":"full" if full else "compact"}
    with a.receipt.open("x") as f:json.dump(record,f,sort_keys=True,indent=2)
    print(json.dumps({k:v for k,v in record.items() if k not in ("manifest","residents")},indent=2))
    print("SOURCE_VERIFIED private copied cold donor; no combat pass")
def verify(a):
    d=json.loads(a.receipt.read_text());donor=Path(d["donor"]).resolve(strict=True);copy=Path(d["copy"]).resolve(strict=True)
    separate(donor,copy);need(copy.name.startswith("RiftResidentQA-"),"refuse ordinary save")
    with stopped(donor),stopped(copy):
        need(manifest(donor)==d["manifest"],"source changed after copy")
        hot=json.loads(a.hot.read_text());victim=d["victim"];n=hot["picked"]
        need(hot["case"]==d["case"] and hot["actor"]==d["actor"] and hot["victim"]==victim and hot["food"]==d["expectedFood"],"mismatched identity")
        need(hot["removed"]=="KILLED" and hot["seenRemoved"] and hot["creditedDeath"] and hot["naturalPickup"] and hot["attackPackets"]>0 and hot["authoredWarning"] and 2<=hot["contactHpLoss"]<=4,"missing warm provenance")
        need(1<=n<=d["maxFood"] and len(set(hot["dropUuids"]))==len(hot["dropUuids"])>0,"bad reward")
        version=start_ref(copy,d["seed"],d["root"]);need(all(b["full"]==(d["layout"]=="full") for b in version.values()),"cold layout replaced")
        current=population(copy,set(d["residents"])|set(hot["dropUuids"]))
        need(victim not in current,("corpse persisted",current.get(victim)))
        need(not(current.keys()&set(hot["dropUuids"])),"picked loot still present on floor")
        for i,old in d["residents"].items():
            if i==victim:continue
            row=current.get(i)
            need(row and row["id"]==old["id"] and row["hp"]>0 and row["persistent"] and not row["passenger"],("unrelated source resident lost",i,row))
        player=nbt_lite(gzip.decompress((copy/"playerdata"/f"{ACTOR}.dat").read_bytes()))
        need(uid(player["UUID"])==str(ACTOR) and player["playerGameType"]==0 and player["Health"]>0,"actual cold player")
        stacks=player["Inventory"];need(sum(x["Count"] for x in stacks if x["id"]==d["expectedFood"])==n,"cold native pickup mismatch")
        expected={100:"boots",101:"leggings",102:"chestplate",103:"helmet",0:"sword"}
        wear={}
        for slot,item in expected.items():
            rows=[x for x in stacks if x["Slot"]==slot and x["id"]=="minecraft:iron_"+item];need(len(rows)==1 and rows[0]["Count"]==1,("kit",item))
            wear[item]=rows[0].get("tag",{}).get("Damage",0)
        need(wear["sword"]>=1 and sum(wear[item] for item in expected.values() if item!="sword")>=1,("cold tool/armor durability",wear))
        print(json.dumps({"result":"cold_copy_and_warm_combat_evidence_verified","case":d["case"],"donorFilesUnchanged":len(d["manifest"]),"survivingOtherResidents":len(d["residents"])-1,"deadUUIDAbsent":victim,"food":n,"wear":wear},indent=2))
if __name__=="__main__":
    ap=argparse.ArgumentParser(description=__doc__);sp=ap.add_subparsers(dest="cmd",required=True)
    p=sp.add_parser("prepare");p.set_defaults(run=prep);p.add_argument("donor",type=Path);p.add_argument("copy",type=Path)
    p.add_argument("receipt",type=Path);p.add_argument("seed",type=int);p.add_argument("rx",type=int);p.add_argument("rz",type=int);p.add_argument("case",choices=CASES)
    p=sp.add_parser("verify");p.set_defaults(run=verify);p.add_argument("receipt",type=Path);p.add_argument("hot",type=Path)
    args=ap.parse_args();args.run(args)
