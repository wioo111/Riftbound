"""Isolated same-actor natural breach and evacuation; start only in a root-assigned slot."""
import hashlib,json,queue,re,shutil,subprocess,sys,threading,time
from pathlib import Path
import preflight as route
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
        route.scan();print(f'same archived actor={route.UUID} player_sha={route.ACTOR} intact');return
    port,tag,jar,prod_sha,observer_sha=sys.argv[1:]
    assert 1024<int(port)<65536 and re.fullmatch(r'breach-r[0-9]+',tag)
    jar=Path(jar).resolve(); assert batch.sha(jar)==prod_sha
    obs=D/'NEVER-SHIP-BellBreach21.jar';assert batch.sha(obs)==observer_sha
    preflight=route.scan(); pre=dryhash(route.M)
    assert batch.seed(route.M)==12001 and not batch.force(route.M) and batch.mem()>=4400000
    time.sleep(2);assert batch.mem()>=4400000
    player=Path('playerdata')/f'{route.UUID}.dat'
    before=inventory(route.M/player)
    case=D/tag;case.mkdir(); world=case/'AbyssBreach21Synthetic'
    shutil.copytree(route.M,world,ignore=shutil.ignore_patterns('session.lock'))
    assert dryhash(world)==pre
    assert batch.sha(world/player)==route.ACTOR
    (case/'private-breach21.sentinel').write_text(
        f'RIFTSTRATA_PRIVATE_BREACH21_R2\n{world.resolve()}\n{route.ACTOR}\n',encoding='ascii')
    (case/'libraries').symlink_to(R/'qa-common/forge-server/libraries');(case/'mods').mkdir()
    (case/'mods/Riftstrata.jar').symlink_to(jar);(case/'mods/NEVER-SHIP-BellBreach21.jar').symlink_to(obs)
    (case/'config').mkdir();(case/'config/fml.toml').write_text('versionCheck=false\n')
    (case/'eula.txt').write_text('eula=true\n')
    (case/'server.properties').write_text('server-ip=127.0.0.1\n'
        f'server-port={port}\nlevel-name={world.name}\nonline-mode=false\nview-distance=3\nsimulation-distance=3\nmax-tick-time=180000\n')
    jdk=next((R/'qa-common/jdk').glob('*/bin/java'))
    p=subprocess.Popen([str(jdk),'-XX:-UsePerfData','-XX:ActiveProcessorCount=1','-Xms256m','-Xmx1200m','-Dabyssbreach21qa=true',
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
                if 'ABYSS_BREACH21 ' in line:
                    event=line.split('ABYSS_BREACH21 ',1)[1].strip()
                    events.append(event);print(event,flush=True)
                    if event=='READY_FOR_CLEAN_STOP':stop(None if any(x.startswith('PASS ') for x in events) else 'observer HOLD')
                if batch.mem()<1572864 or time.monotonic()-started>570:stop('memory or deadline')
                if closing and time.monotonic()-closing>180:p.terminate();hold='unclean';break
        finally:
            stop('unexpected EOF or interrupt')
            rc=p.wait(timeout=50)
    dims=sorted(set(re.findall(r'ThreadedAnvilChunkStorage \(([^)]+)\): All chunks are saved',
         (case/'raw.log').read_text().split('Stopping server')[-1])))
    after=inventory(world/player)
    pd=batch.nbt(world/player)
    landing=pd['Pos']
    reg=world/'region'
    def typed(x,y,z): return batch.state(batch.Terrain(batch.read_chunk(reg,x>>4,z>>4)),x,y,z)
    final={str(k):typed(*k) for k in [route.WINDOW,route.CROSS,route.SOURCE,route.NEG,route.LOWER,route.RETREAT,(365,36,-535)]}
    cross=final[str(route.CROSS)]
    controls=all(final[str(k)]==preflight['marks'][str(k)] for k in (route.SOURCE,route.NEG,route.LOWER,route.RETREAT,(365,36,-535)))
    breached=final[str(route.WINDOW)]['Name']!='minecraft:glass'
    flowed=cross['Name']=='minecraft:water' and cross.get('Properties',{}).get('level','0')!='0'
    required=['SAVED_EFFECT_NATURALLY_EXPIRED','NATIVE_BREAK_START','NATIVE_SINGLE_PANE_OPENED','NATIVE_CROSS_CHUNK_FLUID','RETREAT','PASS','READY_FOR_CLEAN_STOP']
    events_ok=all(any(x.startswith(v) for x in events) for v in required)
    untouched=pre==dryhash(route.M)
    cold=dict(roots_same_player=route.UUID,original_actor_sha=route.ACTOR,world_origin_hash=pre,
       old_world_untouched=untouched,production_sha=prod_sha,observer_sha=observer_sha,
       records=events,exit=rc,dimensions=dims,forced=batch.force(world),hold=hold,
       inventory_unchanged=before==after,breached=breached,flowed=flowed,controls=controls,events_ok=events_ok,cold_blocks=final,raw_sha=batch.sha(case/'raw.log'),
       cold_saved_pos=landing,cold_saved_hp=pd['Health'],cold_saved_air=pd['Air'])
    (case/'receipt.json').write_text(json.dumps(cold,indent=2)+'\n')
    assert (rc==0 and hold is None and len(dims)==4 and not cold['forced'] and untouched and before==after and breached and flowed and controls and events_ok
       and pd['Health']==20 and pd['Air']>=295 and landing and max(abs(x-y) for x,y in zip(landing,(349.5,63,-535.5)))<.07),cold
    print('ABYSS_BREACH21_COLD_PASS same_real_actor=true inventory_unchanged=true native_breach=true neighbor_flow=true protected_controls=true saved_surface=true')
if __name__=='__main__':main()
