"""Isolated same-actor natural revisit; start only in a root-assigned slot."""
import hashlib,json,queue,re,shutil,subprocess,sys,threading,time
from pathlib import Path
import route
D=Path(__file__).resolve().parent; R=D.parent
sys.path.insert(0,str(R/'qa-landform61-guard-worker'))
import batch

def inventory(p):
    return {e['Slot']:(e['id'],int(e['Count'])) for e in batch.nbt(p)['Inventory']}
def dryhash(world):
    names={str(p.relative_to(world)):batch.sha(p) for p in world.rglob('*') if p.is_file() and p.name!='session.lock'}
    return hashlib.sha256(json.dumps(names,sort_keys=True).encode()).hexdigest()
def main():
    if sys.argv[1:]==['--preflight']:
        route.routes();print(f'same archived actor={route.UUID} player_sha={route.PLAYER_SHA} intact');return
    port,tag,jar,prod_sha,observer_sha=sys.argv[1:]
    assert 1024<int(port)<65536 and re.fullmatch(r'conduit33-r[0-9]+',tag)
    jar=Path(jar).resolve(); assert batch.sha(jar)==prod_sha
    obs=D/'NEVER-SHIP-ConduitRevisit33-v2.jar';assert batch.sha(obs)==observer_sha
    route.routes(); pre=dryhash(route.M)
    assert batch.seed(route.M)==12001 and not batch.force(route.M) and batch.mem()>=4400000
    time.sleep(2);assert batch.mem()>=4400000
    player=Path('playerdata')/f'{route.UUID}.dat'
    before=inventory(route.M/player)
    spent=[slot for slot,(k,c) in before.items() if (k,c)==('minecraft:prismarine',1)]
    assert len(spent)==1
    case=D/tag;case.mkdir(); world=case/'Conduit33Synthetic'
    shutil.copytree(route.M,world,ignore=shutil.ignore_patterns('session.lock'))
    assert dryhash(world)==pre
    assert batch.sha(world/player)==route.PLAYER_SHA
    (case/'private-conduit33.sentinel').write_text(
        f'RIFTSTRATA_PRIVATE_CONDUIT33_V2\n{world.resolve()}\n{route.PLAYER_SHA}\n',encoding='ascii')
    (case/'libraries').symlink_to(R/'qa-common/forge-server/libraries');(case/'mods').mkdir()
    (case/'mods/Riftstrata.jar').symlink_to(jar);(case/'mods/NEVER-SHIP-ConduitRevisit33.jar').symlink_to(obs)
    (case/'config').mkdir();(case/'config/fml.toml').write_text('versionCheck=false\n')
    (case/'eula.txt').write_text('eula=true\n')
    (case/'server.properties').write_text('server-ip=127.0.0.1\n'
        f'server-port={port}\nlevel-name={world.name}\nonline-mode=false\nview-distance=3\nsimulation-distance=3\nmax-tick-time=180000\n')
    jdk=next((R/'qa-common/jdk').glob('*/bin/java'))
    p=subprocess.Popen([str(jdk),'-XX:-UsePerfData','-XX:ActiveProcessorCount=1','-Xms256m','-Xmx1200m','-Dabyssrevisit33qa=true',
        '@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=case,
        stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,errors='replace')
    q=queue.Queue();started=time.monotonic();closing=None;hold=None;events=[]
    def read():
        for line in p.stdout:q.put(line)
        q.put(None)
    threading.Thread(target=read,daemon=True).start()
    def stop(reason=None):
        nonlocal closing,hold
        if closing is not None:return
        hold=reason;closing=time.monotonic()
        if p.poll() is None:
            try:p.stdin.write(('save-all flush\n' if reason is None else '')+'stop\n');p.stdin.flush()
            except BrokenPipeError:pass
    with (case/'raw.log').open('x') as out:
        try:
            while True:
                try:line=q.get(timeout=1)
                except queue.Empty:line=''
                if line is None:break
                out.write(line);out.flush()
                if 'ABYSS_REVISIT33 ' in line:
                    event=line.split('ABYSS_REVISIT33 ',1)[1].strip()
                    events.append(event);print(event,flush=True)
                    if event=='READY_FOR_CLEAN_STOP':stop(None if any(x.startswith('PASS ') for x in events) else 'observer HOLD')
                if batch.mem()<1572864 or time.monotonic()-started>570:stop('memory or deadline')
                if closing and time.monotonic()-closing>180:p.terminate();hold='unclean';break
        finally:
            stop('unexpected EOF or interrupt')
            rc=p.wait(timeout=50)
    dims=sorted(set(re.findall(r'ThreadedAnvilChunkStorage \(([^)]+)\): All chunks are saved',
         (case/'raw.log').read_text().split('Stopping server')[-1])))
    after=inventory(world/player);want=dict(before);del want[spent[0]]
    pd=batch.nbt(world/player)
    landing=pd['Pos']
    r=route.Regions(world/'region')
    repaired=r.block(370,28,-542)=='minecraft:prismarine'
    untouched=pre==dryhash(route.M)
    cold=dict(roots_same_player=route.UUID,original_actor_sha=route.PLAYER_SHA,world_origin_hash=pre,
       old_world_untouched=untouched,production_sha=prod_sha,observer_sha=observer_sha,
       records=events,exit=rc,dimensions=dims,forced=batch.force(world),hold=hold,
       real_spent_only_prismarine=want==after,cold_frame_repaired=repaired,raw_sha=batch.sha(case/'raw.log'),
       cold_saved_pos=landing,cold_saved_hp=pd['Health'],cold_saved_air=pd['Air'])
    (case/'receipt.json').write_text(json.dumps(cold,indent=2)+'\n')
    assert (rc==0 and hold is None and len(dims)==4 and not cold['forced'] and untouched and want==after and repaired
       and pd['Health']==20 and pd['Air']>=295 and landing and max(abs(x-y) for x,y in zip(landing,(349.5,63,-535.5)))<.07),cold
    print('ABYSS_REVISIT33_COLD_PASS same_real_actor=true spent_prior_prize=true saved_frame=true saved_surface=true')
if __name__=='__main__':main()
