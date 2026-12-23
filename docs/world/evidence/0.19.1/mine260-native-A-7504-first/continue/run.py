from pathlib import Path
import subprocess,shutil,hashlib,datetime,sys,time,threading,os,io,gzip,struct,uuid,re
root=Path(__file__).resolve().parent
shared=root.parent.parent/'qa-common'
prod=Path(sys.argv[1]).resolve()
assert os.environ['BELL_QA_SHA'] in {'12042c9763970c7010fe7d2fe923329f1ea45f0f7e8703c567d734a3ce7c749b','7504f7fe19d8858cc70d8f6c0cad4f69af429774e8e202f1670cb16864a319fb'}
assert hashlib.sha256(prod.read_bytes()).hexdigest()==os.environ['BELL_QA_SHA']
fixture=Path(sys.argv[3]).resolve() if len(sys.argv)>3 else root/'NEVER-SHIP-wild275.jar'
assert fixture.name=='NEVER-SHIP-mine-loot260-v5.jar' and hashlib.sha256(fixture.read_bytes()).hexdigest()=='c78788fc1a1f07460c5a71bad05dbd0f459c080e9cb1c10f7d4a657db4815a6a'
folder=root/('runtime-'+datetime.datetime.now().strftime('%Y%m%d-%H%M%S'));folder.mkdir();(folder/'mods').mkdir()
for f in (prod,fixture):shutil.copy2(f,folder/'mods'/f.name)
(folder/'libraries').symlink_to(shared/'forge-server/libraries',target_is_directory=True)
(folder/'eula.txt').write_text('eula=true\n')
(folder/'server.properties').write_text(('level-name=Wild275Synthetic\nlevel-seed=2029\nlevel-type=minecraft:normal\nserver-ip=127.0.0.1\nserver-port=25785\nonline-mode=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nspawn-protection=0\nmax-players=2\nallow-flight=true\nnetwork-compression-threshold=-1\nmax-tick-time=-1\nbroadcast-console-to-ops=false\n').replace('server-port=25785','server-port='+os.getenv('WILD_QA_PORT','25785')).replace('level-seed=2029','level-seed='+os.getenv('WILD_QA_SEED','2029')))
assert len(sys.argv)==5, "exact candidate, window, fixture, original donor required"
mode=os.environ["WILD_QA_SUITE"]
assert mode in ("mineA:continue","mineA:continue:cold")
assert int(os.environ["WILD_QA_SEED"])==948123
assert not os.getenv("WILD_QA_FAR_RIFT_SOURCE") and not os.getenv("WILD_QA_INITIAL_PLAYER_POS"), "no unrelated save mutations"
saved=Path(sys.argv[4]).resolve(strict=True)
assert saved.name=="Wild275Synthetic"
def tree():
    files=[q for q in sorted(saved.rglob("*")) if q.is_file() and q.name!="session.lock"]
    return len(files),hashlib.sha256("".join(hashlib.sha256(q.read_bytes()).hexdigest()+"  "+q.relative_to(saved).as_posix()+"\n" for q in files).encode()).hexdigest()
before=tree()
receipt=saved.parent/"native.log"
warm=receipt.read_text()
assert "Stopping server" in warm and "All dimensions are saved" in warm
expected_inventory=None
if mode.endswith(":cold"):
    site=mode.split(":")[0]
    who=str(uuid.UUID(bytes=hashlib.md5(("Loot260-"+site).encode()).digest(),version=3))
    p=saved/"playerdata"/(who+".dat");assert p.is_file()
    real=[l for l in warm.splitlines() if "ACTUAL_SITE_LOOT260 END reason=nativeReturn success" in l]
    assert len(real)==1 and "mode="+"mineA:continue"+" " in real[0]
    source=(root.parent/"native-cave-route-readback.py").read_text();ns={"io":io,"struct":struct};exec(source[source.index("def nbt"):source.index("@lru_cache")],ns)
    player=ns["nbt"](gzip.decompress(p.read_bytes()))
    slots=sorted((int(i["Slot"]),i["id"].split(":",1)[1],int(i["Count"])) for i in player["Inventory"] if 0<=int(i["Slot"])<36)
    expected_inventory="["+", ".join(str(n)+" "+name for _,name,n in slots)+"]"
    assert expected_inventory==re.search(r" inventory=(\[.*?\])$",real[0]).group(1)
    assert player.get("playerGameType")==0
    print("ACTUAL_WARM_END_COLD_SOURCE_INVENTORY",who,expected_inventory,hashlib.sha256(p.read_bytes()).hexdigest(),flush=True)
else:
    assert saved==(root/"runtime-20261223-032549/Wild275Synthetic").resolve()
    assert before==(272,"878e7a9d78a886983a3b8403915d11662f64fd0929e156165f1c122d6c64da59"),"exact previously generated original A mother required"
    assert hashlib.sha256(receipt.read_bytes()).hexdigest()=="20e7e14c95e4f564ca8344ce85cb043ac47d445be60695bd608e5cdce3b5b5af"
    prevTerminal=root/"route-v4-src/native-terminal-mineA-fresh-20261223-032549.log"
    assert hashlib.sha256(prevTerminal.read_bytes()).hexdigest()=="5702a8700aa8da4c41d6845466544e04345518ce3c453964171ad9b163630d79"
    assert "ACTUAL_FRESH_MINE_HANGER pos=BlockPos{x=13073, y=-10, z=23551} state=Block{minecraft:chain}[axis=z,waterlogged=false]" in warm and "END reason=unexpected natural obstacle" in warm and " OPEN " not in warm
    import zlib,functools
    source=(root.parent/"native-cave-route-readback.py").read_text()
    ns={"io":io,"struct":struct,"gzip":gzip,"zlib":zlib,"lru_cache":functools.lru_cache,"LEVEL":saved}
    exec(source[source.index("def nbt"):source.index("# Geometry proof")],ns)
    c=ns["chunk"]("region",13073>>4,23549>>4);box=next(b for b in c["block_entities"] if(b["x"],b["y"],b["z"])==(13073,-12,23549))
    assert c["Status"]=="minecraft:full" and box["LootTable"]=="riftstrata:chests/wilderness/mine" and box["LootTableSeed"]==-4176889077169816803 and "Items" not in box
    assert [ns["state"](13082,-12+i,23543) for i in (-1,0,1)]==["minecraft:dripstone_block","minecraft:air","minecraft:air"]
    print("ACTUAL_PREVIOUSLY_UNOPENED_A_COLD_DISK",box,"safeExteriorStart",(13082,-12,23543),flush=True)
print("ORIGINAL_DONOR_PRE_TREE",before,flush=True)
shutil.copytree(saved,folder/'Wild275Synthetic',ignore=shutil.ignore_patterns('session.lock'))
print("WORLD_SOURCE",saved,flush=True)

java=next((shared/'jdk').glob('jdk-17*/bin/java'))
args=[str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftwild275qa=true','-Driftwild275qa.suite='+os.environ.get('WILD_QA_SUITE',''),'-Driftwild275qa.window='+str(sys.argv[2] if len(sys.argv)>2 else 2400),'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
if expected_inventory is not None:args.insert(-2,'-Driftwild275qa.expectedInventory='+expected_inventory)
print('FOLDER',folder,flush=True);print('PRODUCT_SHA',hashlib.sha256(prod.read_bytes()).hexdigest(),flush=True);print('PRIVATE_FIXTURE_SHA',hashlib.sha256(fixture.read_bytes()).hexdigest(),flush=True);print('RUN',args,flush=True)
with (folder/'native.log').open('w',encoding='utf-8') as output:
    p=subprocess.Popen(args,cwd=folder,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True,encoding='utf-8',errors='replace',bufsize=1)
    print('PID',p.pid,flush=True)
    def graceful_stop():
        while p.poll() is None:
            available=int(next(x.split()[1] for x in Path('/proc/meminfo').read_text().splitlines() if x.startswith('MemAvailable:')))//1024
            if (folder/'abort.flag').exists() or available<1536:
                if available<1536:print('LOW_MEMORY_GRACEFUL_STOP availableMiB',available,flush=True)
                try:p.stdin.write('stop\n');p.stdin.flush();print('GRACEFUL_STOP_REQUESTED',flush=True)
                except (BrokenPipeError,OSError):pass
                return
            time.sleep(1)
    threading.Thread(target=graceful_stop,daemon=True).start()
    for line in p.stdout:
        output.write(line);output.flush()
        if 'WILD275_NATIVE' in line or 'ERROR' in line or 'Done (' in line or 'Preparing spawn area' in line or 'Stopping server' in line or 'Saving' in line:print(line.rstrip(),flush=True)
        if 'COMPLETE_FOR_STOP' in line and p.poll() is None:
            p.stdin.write('stop\n');p.stdin.flush()
    rc=p.wait();print('EXIT',rc,flush=True)
print('LOG_SHA',hashlib.sha256((folder/'native.log').read_bytes()).hexdigest(),flush=True)
assert tree()==before, 'original donor changed'
print('ORIGINAL_DONOR_POST_TREE_UNCHANGED',before,flush=True)
sys.exit(rc)
