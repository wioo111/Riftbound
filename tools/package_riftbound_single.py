from argparse import ArgumentParser
from hashlib import sha256
from pathlib import Path
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED, ZIP_STORED
import json
from copy import copy

base_hash = "550f3859f6db4a38d826381342d8c3fe06a012dbcdf1e730588dd984aeb3de8f"
gecko_hash = "6a7b96faf47ff6f925a0934795a3a61fca098fb82881f5be5b48bb6e18ab4019"
mclib_hash = "74fac6a10e6e365045c220370c86a4f7739cf89d2a2ad8b63e0cebebc947b949"
path = "META-INF/jarjar/geckolib-forge-1.20.1-4.8.6.jar"
metadata_path = "META-INF/jarjar/metadata.json"
def digest(b): return sha256(b).hexdigest()
def add(z,name,data,typ):
    f=ZipInfo(name,(1980,1,1,0,0,0)); f.compress_type=typ; f.create_system=0; z.writestr(f,data)
def main():
    p=ArgumentParser()
    for arg in ("riftbound","geckolib","mclib_notice","output"): p.add_argument(arg,type=Path)
    a=p.parse_args()
    gecko=a.geckolib.read_bytes()
    assert digest(a.riftbound.read_bytes())==base_hash
    assert digest(gecko)==gecko_hash
    assert len({x.resolve() for x in vars(a).values()})==4
    with ZipFile(a.geckolib) as g:
        assert g.testzip() is None and digest(g.read("META-INF/jarjar/mclib-20.jar"))==mclib_hash
        license=g.read("LICENSE")
    metadata={"jars":[{"identifier":{"group":"software.bernie.geckolib","artifact":"geckolib-forge-1.20.1"},"version":{"range":"[4.8.6,5)","artifactVersion":"4.8.6"},"path":path,"isObfuscated":True}]}
    with ZipFile(a.riftbound) as original:
        names=original.namelist()
        assert len(set(names))==len(names) and not any(x.startswith("META-INF/jarjar/") or x.endswith((".SF",".RSA",".DSA")) for x in names)
        extras={path:gecko,metadata_path:json.dumps(metadata,indent=2).encode()+b"\n","META-INF/licenses/GeckoLib-MIT.txt":license,
                "META-INF/licenses/McLib-MIT.txt":a.mclib_notice.read_bytes()}
        assert not set(names)&set(extras)
        with ZipFile(a.output,"x") as z:
            for info in original.infolist(): z.writestr(copy(info),original.read(info))
            for name,data in sorted(extras.items()): add(z,name,data,ZIP_STORED if name==path else ZIP_DEFLATED)
        with ZipFile(a.output) as z:
            assert z.testzip() is None and len(z.namelist())==len(names)+len(extras)
            assert all(z.read(name)==original.read(name) for name in names)
            assert all(z.read(name)==data for name,data in extras.items())
    print("SINGLE_SHA256="+digest(a.output.read_bytes()))
    print("SIZE="+str(a.output.stat().st_size))
if __name__=="__main__":main()
