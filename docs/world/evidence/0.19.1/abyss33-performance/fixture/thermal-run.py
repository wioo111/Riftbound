"""Run only with an exclusive server slot. Validates the real saved thermal route."""
import gzip,hashlib,json,queue,re,shutil,subprocess,sys,threading,time
from pathlib import Path
D=Path(__file__).resolve().parent;R=D.parent
sys.path.insert(0,str(R/'qa-landform61-guard-worker'))
import batch as common
K1=R/'qa-abyss-kelp-worker/B--50119-k1-thermal'
MOTHER=K1/'Landform61Synthetic'
PLAYER='92ad74b4-43e1-4392-ae22-a05533000033'
CHEST=(900,20,-1821)

def chest(world):
    s=common.read_chunk(world/'region',CHEST[0]//16,CHEST[2]//16)
    assert str(s['Status']).split(':')[-1]=='full'
    found=[b for b in s['block_entities'] if tuple(b.get(k) for k in ('x','y','z'))==CHEST]
    assert len(found)==1 and found[0]['id']=='minecraft:chest'
    return found[0]

def sha(p):return common.sha(p)
def main():
    port,tag,observer_sha=sys.argv[1:]
    assert re.fullmatch(r'[-_A-Za-z0-9]{1,40}',tag) and 1024<int(port)<65536
    obs=D/'NEVER-SHIP-Thermal33.jar';assert sha(obs)==observer_sha
    proof=json.loads((K1/'receipt.json').read_text())
    assert proof['clean'] and proof['fresh_world_from_seed'] and proof['seed']==-50119 and proof['cold']['k1']['qualified']
    jar=K1/'mods/Riftstrata.jar';assert sha(jar)==proof['jar_sha']
    before=chest(MOTHER)
    assert before['LootTable']=='riftstrata:chests/abyss/thermal'
    assert common.seed(MOTHER)==-50119 and not common.force(MOTHER) and common.mem()>=3670016
    old=(sha(MOTHER/'level.dat'),hashlib.sha256((MOTHER/'region/r.1.-4.mca').read_bytes()).hexdigest())
    run=D/tag;run.mkdir();world=run/'Thermal33Synthetic'
    shutil.copytree(MOTHER,world,ignore=shutil.ignore_patterns('session.lock'))
    (run/'libraries').symlink_to(R/'qa-common/forge-server/libraries');(run/'mods').mkdir()
    (run/'mods/Riftstrata.jar').symlink_to(jar)
    (run/'mods/NEVER-SHIP-Thermal33.jar').symlink_to(obs)
    (run/'config').mkdir();(run/'config/fml.toml').write_text('versionCheck=false\n')
    (run/'eula.txt').write_text('eula=true\n')
    (run/'server.properties').write_text('server-ip=127.0.0.1\n'
        f'server-port={port}\nlevel-name={world.name}\nonline-mode=false\nview-distance=3\nsimulation-distance=3\nmax-tick-time=180000\n')
    jdk=next((R/'qa-common/jdk').glob('*/bin/java'))
    p=subprocess.Popen([str(jdk),'-XX:-UsePerfData','-XX:ActiveProcessorCount=1','-Xms256m','-Xmx1200m',
         '-Driftthermal33qa=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],
         cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,errors='replace')
    q=queue.Queue()
    def read():
        for line in p.stdout:q.put(line)
        q.put(None)
    threading.Thread(target=read,daemon=True).start()
    t0=time.monotonic();closing=None;hold=None;records=[]
    def stop(reason=None):
        nonlocal closing,hold
        if closing is not None:return
        hold=reason;closing=time.monotonic()
        if p.poll() is None:
            try:p.stdin.write(('save-all flush\n' if reason is None else '')+'stop\n');p.stdin.flush()
            except BrokenPipeError:pass
    with (run/'raw.log').open('w') as f:
        try:
            while True:
                try:line=q.get(timeout=1)
                except queue.Empty:line=''
                if line is None:break
                f.write(line);f.flush()
                if 'THERMAL33_NATIVE ' in line:
                    rec=line.split('THERMAL33_NATIVE ',1)[1].strip();records.append(rec);print(rec,flush=True)
                    if rec=='READY_FOR_CLEAN_STOP':stop(None if any(k.startswith('PASS ') for k in records) else 'observer HOLD')
                if common.mem()<1572864:stop('below 1.5 GiB')
                if time.monotonic()-t0>570:stop('deadline')
                if closing is not None and time.monotonic()-closing>180:
                    p.terminate();hold='unclean shutdown';break
        finally:
            stop('interrupted or no completion')
            rc=p.wait(timeout=50)
    dims=set(re.findall(r'ThreadedAnvilChunkStorage \(([^)]+)\): All chunks are saved',(run/'raw.log').read_text().split('Stopping server')[-1]))
    after=chest(world)
    ps=world/'playerdata'/f'{PLAYER}.dat'
    inv=common.nbt(ps).get('Inventory',[]) if ps.exists() else []
    pose=common.nbt(ps).get('Pos',[]) if ps.exists() else []
    pass0=next((k for k in records if k.startswith('PASS ')),'')
    taken=re.search(r'loot=([^ ]+)@(\d+)',pass0)
    selected=taken.group(1) if taken else None
    saved_loot=bool(selected and any(e['id']==selected and int(e['Count'])>=int(taken.group(2)) for e in inv))
    saved_bell=bool(pose and max(abs(pose[i]-(899.5,28,-1830.5)[i]) for i in range(3))<.3)
    unchanged=old==(sha(MOTHER/'level.dat'),hashlib.sha256((MOTHER/'region/r.1.-4.mca').read_bytes()).hexdigest())
    result=dict(exit=rc,status=hold,dims=sorted(dims),records=records,served_jar_sha=proof['jar_sha'],observer_sha=observer_sha,
      original_untouched=unchanged,original_loot_table=before['LootTable'],chest_unpacked='LootTable' not in after,
      saved_loot=saved_loot,saved_dry_bell=saved_bell,saved_pose=pose,force=common.force(world),raw_sha=sha(run/'raw.log'))
    (run/'receipt.json').write_text(json.dumps(result,indent=2)+'\n')
    assert rc==0 and hold is None and len(dims)==4 and unchanged and 'LootTable' not in after and saved_loot and saved_bell and not result['force'],result
    print('THERMAL33_COLD_PASS copied_native_K1=true natural_chest_unpacked=true player_loot_and_dry_return_saved=true exit0=true four_dimensions=true')

if __name__=='__main__':main()
