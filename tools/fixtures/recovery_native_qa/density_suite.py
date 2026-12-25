"""Six matched native runs, never alternate seeds, never summon mobs, never delete a world."""
from pathlib import Path
import argparse,datetime,hashlib,json,os,queue,re,shutil,socket,subprocess,threading,time
from restore_toolchain import WORK,ROOT,digest
from measured_process import MeasuredProcess
from run import mem
SEED=7105814753089342048; TICKS=2400; DIMS={'minecraft:overworld','minecraft:the_nether','minecraft:the_end','riftstrata:far_rift'}
X=Z=0
C=('surface_night','underground_day','underground_night'); V=('control','modified')
def parse_map(rows,prefix):
    m=[l.split(prefix+' ',1)[1] for l in rows if 'RESHAPE_ECOLOGY '+prefix+' ' in l];assert len(m)==1 and m[0][0]=='{'and m[0][-1]=='}'
    if m[0]=='{}':return {}
    ans={};parts=m[0][1:-1].split(', ')
    for row in parts:
        k,n=row.rsplit('=',1);assert re.fullmatch('[a-z]+/[a-z0-9_]+:[a-z0-9_/.-]+',k) and k not in ans and n.isdecimal();ans[k]=int(n)
    return ans
def main():
    p=argparse.ArgumentParser();p.add_argument('--sole-java-slot',required=True);p.add_argument('--context',choices=C,required=True);p.add_argument('--variant',choices=V,required=True);p.add_argument('--fixture-source-sha',help='Independent test-only source pinned for every run; never changes the production JAR');p.add_argument('--port',type=int,default=32280);a=p.parse_args()
    sha=a.sole_java_slot;assert re.fullmatch('[0-9a-f]{40}|[0-9a-f]{64}',sha)and not subprocess.run(['pgrep','-x','java'],stdout=subprocess.DEVNULL).returncode==0
    assert 1024<=a.port<=65535 and mem()>=3.5*1024**2 and shutil.disk_usage(WORK).free>5.15*1024**3
    O=WORK/('actual-'+sha[:12]);f=O/'official-receipt.json';r=json.loads(f.read_bytes());u=O/'private-complete.jar';fixture=a.fixture_source_sha or sha;assert re.fullmatch('[0-9a-f]{40}|[0-9a-f]{64}',fixture);m=O/('density-'+fixture[:12]);q=json.loads((m/'observer-manifest.json').read_bytes());obs=m/'observer-srg.jar'
    assert r['sourceCommit']==sha==q['official'] and fixture==q['fixtureSource']and r['production']==digest(u)and digest(f)==q['officialSHA'] and digest(obs)==q['observer'] and not r['ship']
    src='tools/fixtures/reshape_ecology/SpawnDensity.java'
    assert q['kind']=='density' and digest(m/'SpawnDensity.java')==q['sourceFile'] and subprocess.check_output(['git','show',fixture+':'+src],cwd=ROOT)==(m/'SpawnDensity.java').read_bytes()
    assert q['mapped']==r['mapped'] and digest(O/'mapped.jar')==r['mapped']
    java=Path(json.loads((WORK/'jdk-receipt.json').read_bytes())['java_home'])/'bin/java';assert digest(java)==r['java']
    d=O/('ecology-v1-'+a.context+'-'+a.variant);d.mkdir();world=d/'ReshapeEcologySynthetic';world.mkdir();(d/'mods').mkdir()
    forge=WORK/'forge-runtime';args='libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt';(d/'libraries').symlink_to(forge/'libraries')
    (d/'mods/Production.jar').symlink_to(u);(d/'mods/Observer.jar').symlink_to(obs)
    (d/'config').mkdir();(d/'config/fml.toml').write_text('versionCheck=false\n');(d/'eula.txt').write_text('eula=true\n')
    (d/'reshape-ecology-private').write_text('private natural density QA\n')
    origin=WORK/('source-'+sha[:12])/'tools/fixtures/reshape_ecology/control_datapack';special=None
    if a.variant=='control':
        assert {p.relative_to(origin).as_posix()for p in origin.rglob('*')if p.is_file()}=={'pack.mcmeta','data/riftstrata/forge/biome_modifier/ordinary_hostile_weights.json'}
        assert json.loads((origin/'data/riftstrata/forge/biome_modifier/ordinary_hostile_weights.json').read_bytes())=={'type':'forge:none'}
        new=world/'datapacks/ecology-control';shutil.copytree(origin,new);special={p.relative_to(new).as_posix():digest(p) for p in new.rglob('*')if p.is_file()}
    (d/'server.properties').write_text(f'level-name={world.name}\nlevel-seed={SEED}\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\nview-distance=7\nsimulation-distance=6\ndifficulty=normal\nspawn-protection=0\nmax-tick-time=300000\n')
    with socket.socket()as sk:sk.bind(('127.0.0.1',a.port))
    cmd=[str(java),'-Xms256m','-Xmx1280m','-XX:ActiveProcessorCount=2',f'-Ddensity.seed={SEED}',f'-Ddensity.x={X}',f'-Ddensity.z={Z}',f'-Ddensity.ticks={TICKS}',f'-Ddensity.context={a.context}',f'-Ddensity.variant={a.variant}','@'+args,'nogui']
    now=time.monotonic();raw=d/'native.log';rows=[];dims=set();stats=[];end=None;exc=None
    begin=dict(sha=sha,package=r['production'],observer=q['observer'],observerSourceCommit=fixture,observerSourceSHA=q['sourceFile'],observerManifestSHA=digest(m/'observer-manifest.json'),javaSHA=digest(java),officialReceiptSHA=digest(f),seed=SEED,x=X,z=Z,ticks=TICKS,context=a.context,variant=a.variant,controlDatapack=special,stockForge=digest(forge/args),utc=datetime.datetime.now(datetime.timezone.utc).isoformat())
    (d/'input.json').write_text(json.dumps(begin,indent=2)+'\n')
    with raw.open('x')as log:
        cli=MeasuredProcess(cmd,cwd=d,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,start_new_session=True);inq=queue.Queue(maxsize=4096)
        def pump():
            for l in cli.stdout:inq.put(l)
            inq.put(None)
        threading.Thread(target=pump,daemon=True).start();last=0
        try:
            while True:
                t=time.monotonic()
                if t-last>5:
                    last=t
                    try:
                        z=(Path('/proc')/str(cli.pid)/'status').read_text();stats.append([round(t-now,3),int(re.search(r'^VmRSS:\s+(\d+)',z,re.M)[1]),int(re.search(r'^VmHWM:\s+(\d+)',z,re.M)[1])])
                    except (OSError,TypeError):pass
                if not end and(t-now>1000 or mem()<1536*1024 or shutil.disk_usage(WORK).free<5*1024**3):end=t;exc='safety stop';cli.stdin.write('stop\n');cli.stdin.flush()
                if end and t-end>70:cli.terminate();break
                try:l=inq.get(timeout=.4)
                except queue.Empty:continue
                if l is None:break
                log.write(l);log.flush()
                if 'RESHAPE_ECOLOGY 'in l:rows.append(l.rstrip());print(l,end='',flush=True)
                match=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",l)
                if match:dims.add(match[1])
        finally:
            try:rc=cli.wait(timeout=20)
            except subprocess.TimeoutExpired:cli.kill();rc=cli.wait(timeout=15)
    actual={}
    try:
        window=next(l for l in rows if 'RESHAPE_ECOLOGY WINDOW 'in l);extra={k:int(v) for k,v in re.findall(r'(\w+)=(\d+)',window)}
        assert extra['actualTicks']>=TICKS-1 and extra['samples']==24 and extra['unmatchedJoin']==0
        anchor=next(l.split('RESHAPE_ECOLOGY ANCHOR ',1)[1]for l in rows if 'RESHAPE_ECOLOGY ANCHOR 'in l)
        actual=dict(window=extra,anchor=anchor,**{k:parse_map(rows,k)for k in ('PLACEMENT_ATTEMPTS','LIVE_NATURAL_BIRTHS','STOCK_SAMPLE_SUM','VISIBLE_32_SAMPLE_SUM','TARGETING_ACTOR_SAMPLE_SUM')})
        assert sum(actual['PLACEMENT_ATTEMPTS'].values())>0
    except (AssertionError,KeyError,StopIteration,ValueError)as e:exc='incomplete native measurement '+str(e)
    ok=not exc and rc==0 and dims==DIMS and any('RESHAPE_ECOLOGY DONE 'in l for l in rows)and not any('RESHAPE_ECOLOGY HOLD 'in l for l in rows)
    result=dict(input=begin,actual=actual,sha256=digest(raw),samplesRSSKiB=stats,kernelLifetimePeakRSSKiB=cli.kernelPeakRSSKiB,clean=(rc==0 and dims==DIMS),passed=bool(ok),failure=exc,elapsedSec=round(time.monotonic()-now,3),noHumanPlayer=True)
    (d/'receipt.json').write_text(json.dumps(result,indent=2)+'\n');print(d/'receipt.json',digest(d/'receipt.json'),'PASS'if ok else'HOLD');return 0 if ok else 2
if __name__=='__main__':raise SystemExit(main())
