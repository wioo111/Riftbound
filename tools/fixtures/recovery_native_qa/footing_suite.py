"""No region requests: three original random states, same production jar, authentic complete native columns."""
from pathlib import Path
import argparse,csv,datetime,json,os,queue,re,shutil,socket,subprocess,threading,time
from restore_toolchain import WORK,digest
from run import mem,tree
from collections import Counter
SEEDS=(7105814753089342048,5976480557733175271,5189741696187694218)
DIMS={'minecraft:overworld','minecraft:the_nether','minecraft:the_end','riftstrata:far_rift'}
def audit(d):
    counts=Counter();fluid=Counter();keys=set();mismatches=[];timings=[]
    with (d/'native-pairs.tsv').open()as f:
        for r in csv.DictReader(f,delimiter='\t'):
            seed,x,y,z,kind=(int(r['seed']),int(r['x']),int(r['y']),int(r['z']),r['kind']);k=(seed,x,y,z,kind)
            assert seed in SEEDS and (kind in ('bearing','state','revisit')or re.fullmatch(r'zigzag[0-8]',kind))and k not in keys
            keys.add(k);counts[seed,kind]+=1
            if kind=='state':fluid[seed,r['fluid']]+=1
            if int(r['expected'])!=int(r['actual']):mismatches.append(r)
    # Independently reconstruct the complete predeclared query set rather than trusting reported totals.
    coords=list(dict.fromkeys([(a+x,b+z)for a,b in ((-9040,6864),(-9041,6867),(-9037,6871),(-8817,7087),(-2,8190),(8190,-2),(-8194,-8194),(12345,6789)) for z in range(4)for x in range(4)]+[(-8000+137*i,6191-97*i)for i in range(24)]))
    ys={-65,-64,-63,-62,-56,-55,-54,-53,-48,-33,-32,-31,-17,-16,-15,-9,-8,-7,-1,0,1,7,8,9,15,16,17,30,31,32,33,35,36,44,47,48,54,58,60,62,63,64,65,70,71,80,95,96,112,128,191,255,318,319,320}
    exp=set()
    for seed in SEEDS:
        for i,(x,z)in enumerate(coords):
            exp.update((seed,x,y,z,'state')for y in (ys|set(range(-64,320))if i%16==0 else ys))
            exp.update((seed,x,y,z,'bearing')for y in (-64,-56,-49,-32,0,34,36,60,65,73,98,319,320,321))
        for ax,az in ((-9040,6864),(-9041,6867),(-9037,6871),(-8817,7087),(-2,8190),(8190,-2),(-8194,-8194),(12345,6789)):
            sx,sz=ax//4*4,az//4*4
            for j,(dx,y,dz)in enumerate(((0,-63,0),(3,319,3),(0,-63,0),(1,61,2),(0,-63,0),(3,-51,0),(0,111,3),(3,319,3),(0,-63,0))):
                exp.add((seed,sx+dx,y,sz+dz,'zigzag'+str(j)))
        for i in range(len(coords)-1,-1,-7):
            x,z=coords[i];exp.update((seed,x,y,z,'revisit')for y in (319,-22,62,-62,48,64,-50))
    with (d/'native-bench.tsv').open()as f:
        for r in csv.DictReader(f,delimiter='\t'):
            timings.append(r);assert int(r['queries'])==len(coords)*3 and int(r['originalNs'])>0 and int(r['candidateNs'])>0
    assert {(int(r['seed']),int(r['round']),r['order'])for r in timings}=={(s,n,'new-old'if n else'old-new')for s in SEEDS for n in range(2)} and len(timings)==6
    missing=len(exp-keys);extra=len(keys-exp);present={key for (_,key),n in fluid.items()if n>0}
    # No alternate specimen or preselection if lava/water coverage happens to be absent.
    return dict(passed=not missing and not extra and not mismatches and all(r['originalHash']==r['candidateHash']for r in timings)and {'lava','water','dry'}<=present,expectedRows=len(exp),receivedRows=len(keys),missing=missing,extra=extra,mismatches=len(mismatches),firstMismatches=mismatches[:12],perSeed={str(s):{k:counts[s,k]for k in ('state','revisit','bearing')}for s in SEEDS},withinCellZigzags=sum(n for (_,kind),n in counts.items()if kind.startswith('zigzag')),nativeFluidBySeed={str(s):{k:fluid[s,k]for k in ('dry','water','lava','other')}for s in SEEDS},bench=timings,pairsSHA=digest(d/'native-pairs.tsv'),benchSHA=digest(d/'native-bench.tsv'))
def main():
    p=argparse.ArgumentParser();p.add_argument('--sole-java-slot',required=True);p.add_argument('--fixture-source-sha',required=True);p.add_argument('--donor-receipt',type=Path,required=True);p.add_argument('--donor-sha',required=True);p.add_argument('--port',type=int,default=32370);a=p.parse_args()
    sha=a.sole_java_slot;assert all(re.fullmatch('[0-9a-f]{40}|[0-9a-f]{64}',v)for v in (sha,a.fixture_source_sha))
    assert subprocess.run(['pgrep','-x','java'],stdout=subprocess.DEVNULL).returncode==1 and mem()>3.5*1024**2 and shutil.disk_usage(WORK).free>5.15*1024**3 and 1024<=a.port<=65535
    O=WORK/('actual-'+sha[:12]);u=O/'private-complete.jar';f=O/'official-receipt.json';r=json.loads(f.read_bytes());m=O/('footing-'+a.fixture_source_sha[:12]);q=json.loads((m/'observer-manifest.json').read_bytes());obs=m/'observer-srg.jar'
    assert q['kind']=='footing' and r['sourceCommit']==sha==q['official'] and r['production']==digest(u)and digest(f)==q['officialSHA'] and digest(obs)==q['observer'] and r['ship']is False and q['fixtureSource']==a.fixture_source_sha
    donor=a.donor_receipt.resolve(strict=True);assert donor.is_relative_to(WORK.resolve())and digest(donor)==a.donor_sha;dr=json.loads(donor.read_bytes());src=donor.parent/'RecoveryBadlandsSynthetic';old=tree(src)
    assert dr['mode']=='detached'and dr['clean']and dr['passed']and dr['javaExit']==0 and dr['bind']['seed']==SEEDS[0]and old==dr['worldFiles']
    d=O/('footing-matched-native-'+a.fixture_source_sha[:12]);d.mkdir();world=d/'FootingParityQA';shutil.copytree(src,world,ignore=shutil.ignore_patterns('session.lock'));assert tree(world)==old
    java=Path(json.loads((WORK/'jdk-receipt.json').read_bytes())['java_home'])/'bin/java';assert digest(java)==r['java']
    forge=WORK/'forge-runtime';args='libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt';(d/'libraries').symlink_to(forge/'libraries');(d/'mods').mkdir();(d/'mods/Production.jar').symlink_to(u);(d/'mods/Observer.jar').symlink_to(obs)
    (d/'config').mkdir();(d/'config/fml.toml').write_text('versionCheck=false\n');(d/'eula.txt').write_text('eula=true\n');(d/'private-footing-sentinel').write_text('private exact native footing parity\n')
    (d/'server.properties').write_text(f'level-name={world.name}\nlevel-seed={SEEDS[0]}\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\nview-distance=5\nsimulation-distance=5\ndifficulty=normal\nmax-tick-time=900000\n')
    with socket.socket()as sk:sk.bind(('127.0.0.1',a.port))
    rs=dict(source=sha,package=r['production'],observer=q['observer'],java=digest(java),forge=digest(forge/args),official=digest(f),donor=a.donor_sha,utc=datetime.datetime.now(datetime.timezone.utc).isoformat());(d/'input.json').write_text(json.dumps(rs,indent=2)+'\n')
    now=time.monotonic();exc='';stop=None;dims=set();logs=[];raw=d/'native.log'
    with raw.open('x')as log:
        cli=subprocess.Popen([str(java),'-Xms256m','-Xmx1280m','-XX:ActiveProcessorCount=2','@'+args,'nogui'],cwd=d,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,start_new_session=True);rows=queue.Queue(maxsize=2048)
        def pump():
            for line in cli.stdout:rows.put(line)
            rows.put(None)
        threading.Thread(target=pump,daemon=True).start()
        while True:
            t=time.monotonic()
            if not stop and (t-now>1000 or mem()<1536*1024 or shutil.disk_usage(WORK).free<5*1024**3):
                stop=t;exc='safety stop';cli.stdin.write('stop\n');cli.stdin.flush()
            if stop and t-stop>90 and cli.poll()is None:cli.terminate();break
            try:l=rows.get(timeout=.4)
            except queue.Empty:continue
            if l is None:break
            log.write(l);log.flush()
            if 'FOOTING_PARITY 'in l:logs.append(l.rstrip());print(l,end='',flush=True)
            if s:=re.search(r"Saving chunks for level '[^']*'/([a-z0-9_]+:[a-z0-9_]+)",l):dims.add(s[1])
        try:rc=cli.wait(timeout=18)
        except subprocess.TimeoutExpired:cli.kill();rc=cli.wait(timeout=15)
    metrics={}
    try:metrics=audit(d)
    except (ValueError,KeyError,AssertionError,OSError)as e:exc='independent evidence audit failed: '+repr(e)
    clean=rc==0 and tree(src)==old and dims==DIMS;ok=clean and not exc and metrics.get('passed',False) and sum('FOOTING_PARITY DONE 'in l for l in logs)==1 and not any('FOOTING_PARITY HOLD 'in l for l in logs)
    receipt=dict(input=rs,rawSHA=digest(raw),exit=rc,clean=clean,passed=bool(ok),cause=exc,observed=metrics,wall=time.monotonic()-now,scope='Native original and diagnostic branch only; three random states. No claim of production integration, arbitrary generators, global parity or survival.')
    (d/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n');print(d/'receipt.json',digest(d/'receipt.json'),ok);return 0 if ok else 2
if __name__=='__main__':raise SystemExit(main())
