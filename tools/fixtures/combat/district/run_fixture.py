"""Explicit single cloud Java lease. Build a test-only Forge observer or run it against a verified frozen native world copy."""
import argparse,contextlib,json,os,re,shutil,socket,subprocess,sys,zipfile
from pathlib import Path
from types import SimpleNamespace as Ns
import cold
D=Path(__file__).resolve().parent
PIN={"renamer-2.0.4-all.jar":"86a5c5d35b87e19c3ea99ffdc6d8e12b2bca3067a646a40a9fd91b6dc0d9376c","mappings.tsrg":"bedbe39c5d32a2b2f59889b25eab290db3b0f5c82cdc3ece9ba24a28dfb16c15"}
def dump(path,val):
    with path.open("x") as f:json.dump(val,f,indent=2,sort_keys=True)
def bind(a):
    need=cold.need;W=a.workspace.resolve(strict=True)
    need(sys.platform.startswith("linux") and a.confirmed_sole_java_slot,"explicit sole cloud Java lease required")
    need(subprocess.run(["pgrep","-x","java"],stdout=subprocess.DEVNULL).returncode==1,"another java running")
    need(int(re.search(r"^MemAvailable:\s+(\d+)",Path("/proc/meminfo").read_text(),re.M)[1])>=3670016 and shutil.disk_usage(W).free>=1024**3,"cloud headroom")
    for name in ("java","official_receipt","mapped"):
        f=getattr(a,name).resolve(strict=True);need(f.is_relative_to(W),("outside approved cloud workspace",name));setattr(a,name,f)
    r=json.loads(a.official_receipt.read_text())
    need(r["ship"] is False and cold.digest(a.official_receipt)==a.receipt_sha and cold.digest(a.mapped)==r["mapped"] and cold.digest(a.java)==r["java"],"official build/SHA mismatch")
    o=a.out.resolve();need(o.is_relative_to(W) and o!=W and not o.exists(),"fresh isolated output within workspace required")
    o.mkdir()
    return W,r,o
def build(a):
    W,r,o=bind(a);need=cold.need
    cp=a.classpath.resolve(strict=True).read_text().strip().split(os.pathsep)
    need(all(Path(f).resolve(strict=True).is_relative_to(W) for f in cp),"classpath escapes workspace")
    info=[{"name":Path(f).name,"sha256":cold.digest(Path(f))} for f in cp];need(info==r["actualCompileClasspath"],"classpath differs from pinned official build")
    for n,h in PIN.items():need(cold.digest(a.renamer/n)==h,(n,"upstream pin"))
    with (o/"build.log").open("x") as log:
        def run(argv):subprocess.run([str(v) for v in argv],stdout=log,stderr=subprocess.STDOUT,check=True)
        classes=o/"classes";classes.mkdir()
        run([a.java.parent/"javac","-J-Xmx240m","-J-XX:ActiveProcessorCount=1","-proc:none","--release","17","-cp",os.pathsep.join([str(a.mapped)]+cp),"-d",classes,D/"DistrictCombat.java",D/"MarineDonor.java"])
        raw=o/"observer-mapped.jar";out=o/"observer-srg.jar"
        with zipfile.ZipFile(raw,"x",compression=zipfile.ZIP_DEFLATED) as z:
            z.write(D/"META-INF/mods.toml","META-INF/mods.toml")
            for c in classes.rglob("*.class"):z.write(c,c.relative_to(classes))
        libs=[arg for f in [str(a.mapped)]+cp for arg in ["--lib",f]]
        run([a.java,"-Xmx320m","-XX:ActiveProcessorCount=1","-jar",a.renamer/"renamer-2.0.4-all.jar","--input",raw,"--output",out,"--names",a.renamer/"mappings.tsrg",*libs,"--disable-abstract-param"])
        with zipfile.ZipFile(out) as z:
            need(z.testzip() is None and ("privateqa/district/DistrictCombat.class" in z.namelist()) and
                "districtcombatqa" in z.read("META-INF/mods.toml").decode(),"invalid private observer")
    dump(o/"observer.json",{"sourceCommit":r["sourceCommit"],"production":r["production"],"mapped":r["mapped"],"observer":cold.digest(out),
         "source":cold.digest(D/"DistrictCombat.java"),"donorSource":cold.digest(D/"MarineDonor.java"),"metadata":cold.digest(D/"META-INF/mods.toml"),"officialReceipt":a.receipt_sha})
def execute(a):
    W,r,o=bind(a);need=cold.need;official=cold.digest(a.official_receipt)
    for name in ("production","observer","observer_manifest","donor","native_receipt","forge"):
        q=getattr(a,name).resolve(strict=True);need(q.is_relative_to(W),("outside cloud",name));setattr(a,name,q)
    bindrow=json.loads(a.observer_manifest.read_text())
    need(bindrow=={"sourceCommit":r["sourceCommit"],"production":r["production"],"mapped":r["mapped"],"observer":cold.digest(a.observer),
         "source":cold.digest(D/"DistrictCombat.java"),"donorSource":cold.digest(D/"MarineDonor.java"),"metadata":cold.digest(D/"META-INF/mods.toml"),"officialReceipt":official},"wrong probe or classpath")
    need(cold.digest(a.production)==r["production"],"wrong official production")
    with zipfile.ZipFile(a.production) as p:
        need(p.testzip() is None and not any(n.startswith("privateqa/") for n in p.namelist()),"test classes in production")
    n=json.loads(a.native_receipt.read_text());need(cold.digest(a.native_receipt)==a.native_receipt_sha and n.get("clean") and n.get("passed"),"need accepted natural physical/cold donor receipt")
    need(n.get("mode") in ("physical","cold") and n.get("pieceCount")==62 and n.get("javaExit")==0 and isinstance(n.get("forces"),dict) and len(n["forces"])==4 and all(not forced for forced in n["forces"].values()) and n.get("donorUnchanged") is not False,"invalid physical donor: detached/legacy/forced/not clean")
    need(cold.digest(a.native_receipt.parent/"native.log")==n["rawSHA"],"lost or changed native origin raw evidence")
    nb=n["bind"]
    need(nb["source"]==r["sourceCommit"] and nb["production"]==r["production"] and nb["mapped"]==r["mapped"] and nb["seed"]==a.seed and n["root"]==[a.rx,a.rz],"donor/revision-root mismatch")
    with cold.stopped(a.donor):need(cold.manifest(a.donor)==n["worldFiles"],"original donor no longer matches independent native receipt")
    w=o/("RiftResidentQA-"+a.case);pre=o/"before.json"
    cold.prep(Ns(donor=a.donor,copy=w,receipt=pre,rx=a.rx,rz=a.rz,seed=a.seed,case=a.case));before=json.loads(pre.read_text())
    need(before["manifest"]==n["worldFiles"],"source movement between snapshot and copy")
    need(1024<=a.port<=65535,"localhost port required")
    with socket.socket() as s:s.bind(("127.0.0.1",a.port))
    libs=a.forge/"libraries";args="libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt";need((a.forge/args).is_file(),"Forge 47.3.0")
    (o/"libraries").symlink_to(libs);(o/"mods").mkdir();(o/"mods/Production.jar").symlink_to(a.production);(o/"mods/Observer.jar").symlink_to(a.observer)
    (o/"config").mkdir();(o/"config/fml.toml").write_text("versionCheck=false\n")
    # Inherit only the already accepted EULA for this existing authorized test installation.
    eula=(a.forge/"eula.txt")
    need(eula.is_file() and re.search(r"(?im)^eula\s*=\s*true\s*$",eula.read_text()),"no EULA acceptance in approved private Forge installation")
    (o/"eula.txt").write_text("eula=true\n")
    (o/"server.properties").write_text(f"level-name={w.name}\nlevel-seed={a.seed}\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\nview-distance=5\nsimulation-distance=4\ndifficulty=normal\nspawn-protection=0\nmax-tick-time=300000\n")
    cmd=[str(a.java),"-Xms256m","-Xmx1280m","-XX:ActiveProcessorCount=2","-Ddistrictcombat.receipt="+str(pre),"@"+args,"nogui"]
    dump(o/"input.json",dict(source=r["sourceCommit"],production=r["production"],observer=bindrow["observer"],origin=a.native_receipt_sha,java=r["java"],forgeArgs=cold.digest(a.forge/args),case=a.case))
    hot=pre.with_name(pre.name+".warm.json");rc=None
    with (o/"native.log").open("x") as log:
        server=subprocess.Popen(cmd,cwd=o,stdout=log,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True)
        try:rc=server.wait(timeout=480)
        except subprocess.TimeoutExpired:
            server.stdin.write("stop\n");server.stdin.flush()
            try:server.wait(timeout=120)
            except subprocess.TimeoutExpired:server.terminate();server.wait(timeout=60)
            raise RuntimeError("native timeout, saved diagnostic only")
    lines=(o/"native.log").read_text(errors="replace")
    need(rc==0 and hot.is_file() and "WARM ONLY" in lines and not re.search(r"DISTRICT_COMBAT \d+ HOLD",lines) and "All dimensions are saved" in lines,"actual native HOLD/unverified shutdown")
    with (o/"cold.log").open("x") as log,contextlib.redirect_stdout(log):cold.verify(Ns(receipt=pre,hot=hot))
    dump(o/"accepted.json",dict(result="controlled native combat and independent cold read only",source=r["sourceCommit"],production=r["production"],
         raw=cold.digest(o/"native.log"),cold=cold.digest(o/"cold.log"),hot=cold.digest(hot),donorReceipt=a.native_receipt_sha,exit=rc,case=a.case))
def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--confirmed-sole-java-slot",action="store_true",required=True)
    for k in ("workspace","java","official-receipt","mapped","out"):p.add_argument("--"+k,type=Path,required=True)
    p.add_argument("--receipt-sha",required=True)
    sub=p.add_subparsers(required=True)
    q=sub.add_parser("build");q.set_defaults(run=build)
    for k in ("classpath","renamer"):q.add_argument("--"+k,type=Path,required=True)
    q=sub.add_parser("run");q.set_defaults(run=execute)
    for k in ("production","observer","observer-manifest","donor","native-receipt","forge"):q.add_argument("--"+k,type=Path,required=True)
    q.add_argument("--native-receipt-sha",required=True);q.add_argument("--case",choices=cold.CASES,required=True)
    for k in ("seed","rx","rz","port"):q.add_argument("--"+k,type=int,required=True)
    a=p.parse_args();a.run(a)
if __name__=="__main__":main()
