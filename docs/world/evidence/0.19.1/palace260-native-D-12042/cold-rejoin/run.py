from pathlib import Path
import subprocess,shutil,hashlib,datetime,sys,time,threading,os
root=Path(__file__).resolve().parent
shared=root.parent.parent/'qa-common'
prod=Path(sys.argv[1]).resolve()
assert hashlib.sha256(prod.read_bytes()).hexdigest()==os.environ['BELL_QA_SHA']
fixture=Path(sys.argv[3]).resolve() if len(sys.argv)>3 else root/'NEVER-SHIP-wild275.jar'
folder=root/('runtime-'+datetime.datetime.now().strftime('%Y%m%d-%H%M%S'));folder.mkdir();(folder/'mods').mkdir()
for f in (prod,fixture):shutil.copy2(f,folder/'mods'/f.name)
(folder/'libraries').symlink_to(shared/'forge-server/libraries',target_is_directory=True)
(folder/'eula.txt').write_text('eula=true\n')
(folder/'server.properties').write_text(('level-name=Wild275Synthetic\nlevel-seed=2029\nlevel-type=minecraft:normal\nserver-ip=127.0.0.1\nserver-port=25785\nonline-mode=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nspawn-protection=0\nmax-players=2\nallow-flight=true\nnetwork-compression-threshold=-1\nmax-tick-time=-1\nbroadcast-console-to-ops=false\n').replace('server-port=25785','server-port='+os.getenv('WILD_QA_PORT','25785')).replace('level-seed=2029','level-seed='+os.getenv('WILD_QA_SEED','2029')))
expected_inventory=None
if len(sys.argv)>4:
    saved=Path(sys.argv[4]).resolve()
    if saved.name=='Bench-50119' and saved.parent.parent.name=='pregen':
        assert 'Stopping server' in (saved.parent/'pregen.log').read_text() and 'All dimensions are saved' in (saved.parent/'pregen.log').read_text()
        assert hashlib.sha256((saved.parent/'mods/riftstrata-0.19.1-complete.jar').read_bytes()).hexdigest()=='a0eb564ab5e5f2636f559e4c88e92bb7cf9761ab69c702d05767c543a42cf2e4'
    else:
        assert 'Synthetic' in saved.name
        receipt=(saved.parent.parent/"native.log") if saved.name=="PalaceSynthetic" and saved.parent.name=="run" and saved.parent.parent.name=="native-route-B" else saved.parent/("raw.log" if saved.name=="PalaceSynthetic" else "native.log")
        assert "Stopping server" in receipt.read_text() and "All dimensions are saved" in receipt.read_text()
        if os.getenv("WILD_QA_SUITE","").endswith(":cold"):
            warm=receipt.read_text()
            ends=[x for x in warm.splitlines() if "PALACE_NATIVE_ROUTE_END" in x]
            baseMode=os.getenv("WILD_QA_SUITE").split(":")[0]
            assert len(ends)==1 and "completedLegs=5" in ends[0] and "hp=20.0" in ends[0] and "mode="+baseMode+" " in ends[0] and "PALACE_NATIVE_ROUTE_START ordinaryIron=true oneInitialPositioning=true noEffectsNoAirSet=true cold=false" in warm and ("reason=nativeFullRoundTripWithDrownedHeart" in ends[0] or "reason=nativeFullRoundTripNoDrownedHeartRandomResult" in ends[0] or "reason=nativeOldOpenedCachePreservedThenEmpty" in ends[0]),"cold requires actual successful native warm receipt"
            import re,io,struct,gzip,collections
            q=saved/"playerdata/6b458fee-ded2-4a59-80be-c3617df4e275.dat"
            assert q.is_file()
            source=(root.parent/'native-cave-route-readback.py').read_text()
            ns={"io":io,"struct":struct}
            exec(source[source.index("def nbt"):source.index("@lru_cache")],ns)
            player=ns["nbt"](gzip.decompress(q.read_bytes()))
            slots=sorted((int(x["Slot"]),x["id"].split(":",1)[1],int(x["Count"])) for x in player["Inventory"] if 0<=int(x["Slot"])<36)
            assert slots and player["Health"]==20 and len({v[0] for v in slots})==len(slots)
            taken=re.findall(r"PALACE_NATIVE_LOOT .*? transfer=(\[.*?\]) desiredHeart=",warm)
            assert len(taken)==1
            counts=collections.Counter()
            for item in taken[0][1:-1].split(", "):
                amount,name=item.split(" ",1)
                counts[name]+=int(amount)
            actual=collections.Counter()
            for _,name,amount in slots:actual[name]+=amount
            assert actual==counts,("saved warm native inventory differs from actual warm menu transfer",actual,counts)
            expected_inventory="["+", ".join(str(n)+" "+name for _,name,n in slots)+"]"
            print("ACTUAL_WARM_END_COLD_SOURCE_INVENTORY",expected_inventory,"sourceWorld",saved,"playerNBT_SHA",hashlib.sha256(q.read_bytes()).hexdigest(),flush=True)
    shutil.copytree(saved,folder/'Wild275Synthetic',ignore=shutil.ignore_patterns('session.lock'))
    print('WORLD_SOURCE',saved,flush=True)
    if os.environ.get('WILD_QA_FAR_RIFT_SOURCE'):
        import io,struct,gzip,json
        other=Path(os.environ['WILD_QA_FAR_RIFT_SOURCE']).resolve(strict=True)
        assert other.name=='CloseBrushSynthetic' and other.parent.name=='run-eco-recovery-12001' and other.parent.parent.name=='brush'
        assert 'All dimensions are saved' in (other.parent/'warm.log').read_text() and 'Stopping server' in (other.parent/'warm.log').read_text()
        assert hashlib.sha256((other.parent/'mods/riftstrata-0.19.1-complete.jar').read_bytes()).hexdigest()=='a0eb564ab5e5f2636f559e4c88e92bb7cf9761ab69c702d05767c543a42cf2e4'
        # Read only seed and WorldGenSettings from both level.dat files using the existing local parser source.
        p=(root/'native-cave-route-readback.py').read_text()
        ns={'io':io,'struct':struct};exec(p[p.index('def nbt'):p.index('@lru_cache')],ns)
        def worldgen(q):return ns['nbt'](gzip.decompress((q/'level.dat').read_bytes()))['Data']['WorldGenSettings']
        ours=worldgen(saved);theirs=worldgen(other)
        assert ours==theirs and ours['seed']==12001,'equal seed + complete generation settings required'
        dest=folder/'Wild275Synthetic'/'dimensions'/'riftstrata'/'far_rift'
        source=other/'dimensions'/'riftstrata'/'far_rift'
        assert source.is_dir() and (source/'entities').is_dir()
        if dest.exists():shutil.rmtree(dest)
        dest.parent.mkdir(parents=True,exist_ok=True)
        shutil.copytree(source,dest)
        print('CONTROLLED_QA_DIMENSION_COPY',source,dest,'equalWorldGenSettingsSHA',hashlib.sha256(json.dumps(ours,sort_keys=True).encode()).hexdigest(),'only private synthetic fixture, no source modification, old entities not newly spawned',flush=True)

    if os.environ.get('WILD_QA_INITIAL_PLAYER_POS'):
        import gzip,struct,uuid
        who='6b458fee-ded2-4a59-80be-c3617df4e275'
        q=folder/'Wild275Synthetic'/'playerdata'/(who+'.dat')
        raw=gzip.decompress(q.read_bytes())
        mark=b'\x09\x00\x03Pos\x06\x00\x00\x00\x03'
        assert raw.count(mark)==1,'unique vanilla player Pos required'
        start=raw.index(mark)+len(mark)
        before=struct.unpack('>ddd',raw[start:start+24])
        after=tuple(float(v) for v in os.environ['WILD_QA_INITIAL_PLAYER_POS'].split(','))
        assert len(after)==3 and all(abs(v)<30000000 for v in after)
        q.write_bytes(gzip.compress(raw[:start]+struct.pack('>ddd',*after)+raw[start+24:]))
        print('CONTROLLED_INITIAL_PRIVATE_PLAYER_NBT_ONLY',who,before,after,'source-world untouched / no world-block edits / no spawn config change',flush=True)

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
