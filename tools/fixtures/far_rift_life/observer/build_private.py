"""Build the private two-JAR experiment's separate observer, never the Riftbound JAR."""
import argparse
from hashlib import sha256
import json
import os
from pathlib import Path
import re
import subprocess as sp
from zipfile import ZipFile, ZIP_DEFLATED

SRC=Path(__file__).resolve().parent
EXPECTED_CP="3da3c68a1641ec1d4d1a09b982ff67105d0c527f65d8977180703189ad7d5e79"

def digest(path):
    out=sha256()
    with path.open("rb") as f:
        for block in iter(lambda:f.read(1024*1024),b""):
            out.update(block)
    return out.hexdigest()

def members(root,records):
    result=[]
    for r in records:
        path=(root/r["path"]).resolve()
        if not path.is_relative_to(root) or not path.is_file() or path in result:
            raise ValueError(f"Unexpected source member {r['path']}")
        if path.stat().st_size!=r["bytes"] or digest(path)!=r["sha256"]:
            raise ValueError(f"Mismatched source member {r['path']}")
        result.append(path)
    return result

def main():
    p=argparse.ArgumentParser()
    p.add_argument("--java-home",required=True,type=Path)
    p.add_argument("--mapped",required=True,type=Path)
    p.add_argument("--renamer-tools",required=True,type=Path)
    p.add_argument("--private-out",required=True,type=Path)
    a=p.parse_args()
    j=(a.java_home.resolve()/"bin")
    mapped=a.mapped.resolve(strict=True)
    toolroot=a.renamer_tools.resolve(strict=True)
    out=a.private_out.resolve()
    if out.exists() or ("mods" in out.parts) or out.is_relative_to(SRC/"src"):
        p.error("Choose a fresh private test-output folder outside src or mods")
    manifest=mapped/"manifest.json"
    assert digest(manifest)==EXPECTED_CP
    libraries=members(mapped,json.loads(manifest.read_bytes()))
    assert len(libraries)==114 and all(q.suffix==".jar" for q in libraries)
    tool_manifest=json.loads((toolroot/"manifest.json").read_bytes())
    tools=members(toolroot,tool_manifest["files"])
    assert tool_manifest["engine_version"]=="2.0.4" and len(tools)==2
    renamer=next(q for q in tools if q.name=="renamer-2.0.4-all.jar")
    mappings=next(q for q in tools if q.name=="mappings.tsrg")
    cp=os.pathsep.join(map(str,libraries))
    java,javac,javap=(j/n for n in ("java","javac","javap"))
    assert sp.check_output([javac,"-version"],text=True).startswith("javac 17.")
    out.mkdir(parents=True)
    pure=out/"pure"; pure.mkdir()
    sources=sorted((SRC/"src/java").rglob("*.java"))
    src_pkg=SRC/"src/java/dev/riftbound/qa/riftlife"
    qatest=SRC/"test/dev/riftbound/qa/riftlife/SpawnTraceLedgerTest.java"
    sp.run([javac,"--release","17","-d",pure,src_pkg/"SpawnTraceLedger.java",src_pkg/"RunTally.java",qatest],check=True)
    sp.run([java,"-ea","-cp",pure,"dev.riftbound.qa.riftlife.SpawnTraceLedgerTest"],check=True)
    classes=out/"mapped";classes.mkdir()
    log=out/"mapped-javac.log"
    with log.open("w") as f:
        sp.run([javac,"-J-XX:ActiveProcessorCount=2","-J-Xmx1000m","--release","17","-proc:none","-encoding","UTF-8",
                "-classpath",cp,"-d",classes,*sources],stdout=f,stderr=sp.STDOUT,check=True)
    compiled=sorted(classes.rglob("*.class"))
    assert len(sources)==3 and len(compiled)==6
    thin=out/"observer-mapped-input.jar"
    with ZipFile(thin,"w",ZIP_DEFLATED) as z:
        for f in compiled:
            z.write(f,f.relative_to(classes).as_posix())
        resources=SRC/"src/resources"
        for path in ("META-INF/mods.toml","pack.mcmeta"):
            z.write(resources/path,path)
    native=out/"far-rift-spawn-observer-private-qa.jar"
    args=[java,"-XX:ActiveProcessorCount=2","-Xmx1100m","-jar",renamer,"--input",thin,"--output",native,
          "--names",mappings,"--threads","2","--disable-abstract-param"]
    for lib in libraries:
        args.extend(("--lib",lib))
    with (out/"reobf.log").open("w") as f:
        sp.run(args,stdout=f,stderr=sp.STDOUT,check=True)
    expected={"META-INF/mods.toml","pack.mcmeta",*(f.relative_to(classes).as_posix() for f in compiled)}
    with ZipFile(native) as z:
        assert z.testzip() is None
        entries=set(i.filename for i in z.infolist() if not i.is_dir())
        assert entries==expected,(entries,expected)
        assert json.loads(z.read("pack.mcmeta"))["pack"]["pack_format"]==15
        assert z.read("META-INF/mods.toml")== (SRC/"src/resources/META-INF/mods.toml").read_bytes()
    disasm=sp.check_output([javap,"-p","-c","-classpath",native,"dev.riftbound.qa.riftlife.FarRiftSpawnObserver"],text=True)
    (out/"remapped-observer-javap.txt").write_text(disasm)
    if not re.search(r"ServerLevel\.m_\d+_:\(Ljava/util/UUID;\)Lnet/minecraft/world/entity/Entity;",disasm):
        raise RuntimeError("Remapped loaded-entity UUID lookup missing")
    if "ServerLevel.getEntity:(Ljava/util/UUID;)" in disasm:
        raise RuntimeError("Official-only lookup left in runtime jar")
    r={"scope":"Private observer only; never a player release or replacement Riftbound jar",
       "file":native.name,"sha256":digest(native),"bytes":native.stat().st_size,"class_files":len(compiled),
       "classpath_sha256":digest(manifest),"classpath_jars":len(libraries),"mappings_sha256":digest(mappings),
       "renamer_sha256":digest(renamer),"CRC":"PASS","pack_format":15,"loaded_uuid_lookup_remapped":True}
    (out/"receipt.json").write_text(json.dumps(r,indent=2)+"\n")
    print(json.dumps(r,indent=2))

if __name__=="__main__":
    main()
