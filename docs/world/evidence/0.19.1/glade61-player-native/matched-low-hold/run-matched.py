"""Real player-generated A/B only. Start with an explicitly allocated native slot."""
import json,queue,re,shutil,subprocess,sys,threading,time
from pathlib import Path
import cold_low as cold
D=cold.D; R=cold.R; b=cold.b
def main():
    if len(sys.argv)==5 and sys.argv[1]=='--compare':
        arms=[json.loads(Path(x).read_text()) for x in sys.argv[2:]]
        assert [e['arm'] for e in arms]==['A','B','C']
        out=cold.compare(*arms);print(json.dumps(out,indent=2));assert out['qualified'];return
    arm,port,trial,observer_sha=sys.argv[1:]
    assert arm in 'ABC' and len(arm)==1 and 1024<int(port)<65536 and re.fullmatch(r'[0-9]+',trial)
    m=json.loads((D/'manifest.json').read_text())
    jar=Path(m[arm]); assert b.sha(jar)==m[f'{arm}_sha']
    obs=D.parent/'NEVER-SHIP-GladePlayer.jar';assert b.sha(obs)==observer_sha
    assert b.mem()>=4400000
    time.sleep(2);assert b.mem()>=4400000
    pre=cold.check()
    assert pre=='1149ac645e221ec586f3937a02529190244679b286f0af7940b244ba29935259'
    # Fixed-width distinct cases; existing private observer permits A and B directory labels only.
    outer=D/arm;outer.mkdir(exist_ok=True)
    case=outer/f'glade61-{"A" if arm=="A" else "B"}-r{trial}';case.mkdir();world=case/'Glade61Synthetic'
    assert not world.exists()
    shutil.copytree(cold.M,world,ignore=shutil.ignore_patterns("session.lock"))
    assert cold.tree(world)==pre
    (case/'private-glade61.sentinel').write_text(f'GLADE61_FRESH_PLAYER_GENERATION\n{world.resolve()}\n',encoding='ascii')
    (case/'libraries').symlink_to(R/'qa-common/forge-server/libraries')
    (case/'mods').mkdir()
    (case/'mods/Riftstrata.jar').symlink_to(jar);(case/'mods/NEVER-SHIP-GladePlayer.jar').symlink_to(obs)
    (case/'config').mkdir();(case/'config/fml.toml').write_text('versionCheck=false\n')
    (case/'eula.txt').write_text('eula=true\n')
    (case/'server.properties').write_text('server-ip=127.0.0.1\n'
      f'server-port={port}\nlevel-name={world.name}\nlevel-seed=12001\nonline-mode=false\ngamemode=creative\nforce-gamemode=true\nview-distance=3\nsimulation-distance=3\nmax-tick-time=180000\n')
    jdk=next((R/'qa-common/jdk').glob('*/bin/java'))
    p=subprocess.Popen([str(jdk),'-XX:-UsePerfData','-XX:ActiveProcessorCount=1','-Xms256m','-Xmx1200m',
      '-Dglade61qa=true','-Driftlandform61qa=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],
      cwd=case,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,errors='replace')
    q=queue.Queue(); started=time.monotonic(); closing=None; hold=None; ev=[]; indices=[]; idx_ok=False
    def read():
        for line in p.stdout:q.put(line)
        q.put(None)
    threading.Thread(target=read,daemon=True).start()
    def stop(reason=None):
        nonlocal closing,hold
        if closing is not None:return
        closing=time.monotonic();hold=reason
        if p.poll() is None:
            try:p.stdin.write(('save-all flush\n' if reason is None else '')+'stop\n');p.stdin.flush()
            except BrokenPipeError:pass
    with (case/'raw.log').open('x') as out:
        try:
            while True:
                try:l=q.get(timeout=1)
                except queue.Empty:l=''
                if l is None:break
                out.write(l);out.flush()
                if (i:=re.search(r'S61_INDEX (\d+) (\d+) (\S+)',l)):indices.append(list(i.groups()))
                if 'S61_GO possible=55' in l:idx_ok=True
                if 'S61_HOLD' in l:stop('live index HOLD')
                if 'GLAD61 ' in l:
                    e=l.split('GLAD61 ',1)[1].strip();ev.append(e);print(e,flush=True)
                    if e=='READY_FOR_CLEAN_STOP':stop(None if any(x.startswith('PASS ') for x in ev) else 'observer HOLD')
                if b.mem()<1572864 or time.monotonic()-started>570:stop('memory or deadline')
                if closing and time.monotonic()-closing>180:
                    p.terminate();hold='unclean';break
        finally:
            stop('unexpected EOF or interrupt')
            rc=p.wait(timeout=50)
    raw=case/'raw.log'
    dims=sorted(set(re.findall(r'ThreadedAnvilChunkStorage \(([^)]+)\): All chunks are saved',raw.read_text().split('Stopping server')[-1])))
    req=['FRESH9_UNLOADED','CREATIVE_JOIN','PASS PLAYER_NATURAL9','READY_FOR_CLEAN_STOP']
    order=[next((i for i,e in enumerate(ev) if e.startswith(k)),-1) for k in req]
    clean=rc==0 and hold is None and len(dims)==4 and -1 not in order and order==sorted(set(order)) and idx_ok and ['9','80','riftstrata:fluorescent_forest'] in indices and len(indices)==len({(i,j) for i,j,_ in indices})
    proof=None
    if clean:proof=cold.arm(world)
    result=dict(arm=arm,production_sha=b.sha(jar),observer_sha=observer_sha,exit=rc,hold=hold,dimensions=dims,
      raw_sha=b.sha(raw),mother_sha=pre,mother_after_sha=cold.tree(cold.M),events=ev,indices=indices,clean=clean,cold=proof)
    (case/'receipt.json').write_text(json.dumps(result,indent=2)+'\n')
    assert clean and result["mother_after_sha"]==pre,hold
    print(f'GLAD61_ARM_DONE {arm}, distinct world; qualified={proof["qualified"]}')
if __name__=='__main__':main()
