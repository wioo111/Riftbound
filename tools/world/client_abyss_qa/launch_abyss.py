from pathlib import Path
import argparse, hashlib, os, subprocess, uuid

ROOT = Path.cwd().resolve() / ".local"
GEO_SHA = "6a7b96faf47ff6f925a0934795a3a61fca098fb82881f5be5b48bb6e18ab4019"
MAIN = "cpw.mods.bootstraplauncher.BootstrapLauncher"

def digest(p): return hashlib.file_digest(p.open("rb"), "sha256").hexdigest()

def main():
    ap=argparse.ArgumentParser()
    ap.add_argument("--forge-fixture",type=Path,required=True,
                    help="local Forge 47.3.0 bootstrap fixture with args.txt and libraries")
    ap.add_argument("--assets",type=Path,required=True)
    ap.add_argument("--java",type=Path,required=True)
    ap.add_argument("--geckolib",type=Path,required=True)
    ap.add_argument("--instance",type=Path,required=True)
    ap.add_argument("--world-source",type=Path,required=True)
    ap.add_argument("--agent",type=Path,required=True)
    ap.add_argument("jar",type=Path)
    ap.add_argument("--launch",action="store_true")
    args=ap.parse_args()
    PRIOR=args.forge_fixture.resolve(strict=True)
    ASSETS=args.assets.resolve(strict=True)
    JAVA=args.java.resolve(strict=True)
    GECKO=args.geckolib.resolve(strict=True)
    jar=args.jar.resolve(strict=True)
    if not jar.is_relative_to(ROOT.parent.resolve()) or jar.suffix != ".jar":
        raise SystemExit("Use only the current worktree production JAR")
    world=args.world_source.resolve(strict=True)
    if not world.is_relative_to(ROOT) or not (world/"level.dat").is_file():
        raise SystemExit("Use the disposable server fixture generated in this worktree")
    instance=args.instance.resolve()
    if not instance.is_relative_to(ROOT) or instance==ROOT or not args.agent.resolve(strict=True).is_relative_to(ROOT):
        raise SystemExit("Client and instrumentation must reside in this worktree")
    if args.launch and not (ASSETS/"indexes/5.json").is_file(): raise SystemExit("Missing asset index")
    instance.mkdir(exist_ok=True)
    (instance/"riftstrata-progression-test").touch()
    dest=instance/"saves"/"AbyssSurvival"
    if not dest.exists():
        dest.parent.mkdir(exist_ok=True)
        import shutil
        shutil.copytree(world,dest,ignore=shutil.ignore_patterns("session.lock","playerdata","advancements","stats"))
    if instance.resolve()!=instance:
        raise SystemExit("Acceptance instance must be physical rather than linked")
    for name in ("mods","tmp"):
        p=instance/name
        p.mkdir(exist_ok=True)
        if p.resolve()!=p: raise SystemExit("Do not use linked writable directories")
    filenames={jar.name,GECKO.name}
    if digest(GECKO)!=GEO_SHA: raise SystemExit("Unexpected GeckoLib bytes")
    if set(p.name for p in (instance/"mods").iterdir())-filenames:
        raise SystemExit("Other installed mods: use a clean instance")
    for src in (jar,GECKO):
        dst=instance/"mods"/src.name
        if not dst.exists():
            dst.write_bytes(src.read_bytes())
        if digest(dst)!=digest(src): raise SystemExit(f"Existing {dst.name} differs, new instance needed")
    # Read only the JVM prefix of the old, known test fixture. Use no stored
    # account, game instance, authentication parameters or save paths.
    jvm=[]
    with (PRIOR/"args.txt").open(encoding="utf-8-sig") as fp:
        for ln in fp:
            tok=ln.strip().strip('"')
            if tok==MAIN: break
            jvm.append(tok)
        else: raise SystemExit("No Forge bootstrap class")
    for flag in ("-p","-cp"):
        for item in jvm[jvm.index(flag)+1].split(";"):
            p=Path(item).resolve(strict=True)
            if not p.is_relative_to(PRIOR):
                raise SystemExit("Library outside the approved existing test fixture")
    test_name="Dev"
    fake_id=uuid.uuid3(uuid.NAMESPACE_DNS,"riftstrata-offline-qa.invalid").hex
    game=["--username",test_name,"--uuid",fake_id,"--accessToken","0","--userType","legacy",
          "--quickPlaySingleplayer","AbyssSurvival","--version","1.20.1-forge-47.3.0","--versionType","release","--gameDir",str(instance),
          "--assetsDir",str(ASSETS),"--assetIndex","5","--width","1120","--height","700",
          "--launchTarget","forgeclient","--fml.forgeVersion","47.3.0","--fml.mcVersion","1.20.1",
          "--fml.forgeGroup","net.minecraftforge","--fml.mcpVersion","20230612.114412"]
    temp=str(instance/"tmp")
    cmd=[str(JAVA),"-Xmx1792M",f"-javaagent:{args.agent.resolve()}",f"-Djava.io.tmpdir={temp}",f"-Djna.tmpdir={temp}",f"-Dorg.lwjgl.system.SharedLibraryExtractPath={temp}",
         *jvm,MAIN,*game]
    print("Verified isolated install:",instance.name,jar.name,digest(jar),flush=True)
    if args.launch:
        env=os.environ.copy()
        env.update(TEMP=temp,TMP=temp,TMPDIR=temp)
        with (instance/"probe-console.log").open("ab") as log:
            p=subprocess.Popen(cmd,cwd=instance,env=env,stdout=log,stderr=subprocess.STDOUT)
            print("Started Forge process",p.pid,flush=True)
            raise SystemExit(p.wait())

if __name__=="__main__": main()
