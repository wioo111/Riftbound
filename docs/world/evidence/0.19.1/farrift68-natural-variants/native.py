"""Private Forge Far Rift variant acceptance; run only after a native slot is assigned."""
from pathlib import Path
from hashlib import sha256
import gzip,itertools,json,re,subprocess,sys,threading,queue,time,zipfile
D=Path(__file__).resolve().parent; R=D.parent
sys.path.insert(0,str(R/'qa-landform61-guard-worker'))
import batch
J=R/'qa-integrated-20261223/offline-359395f7-full/riftstrata-0.19.1-candidate-complete.jar'
HASH='a8959cc7185472396d597cf822f355a20c62c6a9300314cdb62ac28a08653b92'
DIM='riftstrata:far_rift'
REL=Path('dimensions/riftstrata/far_rift/region')
WHOLE={
 'collapsed_palace':'collapsed_palace',
 'lost_shipyard':'lost_shipyard_compact',
 'starlit_observatory':'starlit_observatory_compact',
 'suspended_village':'village_split/deck',
 'whale_skeleton':'whale_skeleton_compact',
}
EXPECTED_DIFF={'collapsed_palace':4,'lost_shipyard':13,'starlit_observatory':7,'suspended_village':19,'whale_skeleton':6}
AIR={'minecraft:air','minecraft:cave_air','minecraft:void_air'}
ROT={'NONE':0,'CLOCKWISE_90':1,'CLOCKWISE_180':2,'COUNTERCLOCKWISE_90':3}

def coordinates(receipt):
    hits={}
    for line in Path(receipt).read_text().splitlines():
        k=line.split()
        if not k or k[0]!='VAR68_HIT':continue
        assert len(k)==17,k
        _,seed,key,cx,cz,x,y,z,r,name,*n=k
        hits.setdefault(int(seed),{})[key]=dict(seed=int(seed),key=key,chunk=[int(cx),int(cz)],root=[int(x),int(y),int(z)],
            rotation=r,template=name,box=list(map(int,n[:6])),pieces=int(n[6]))
    return hits

def coverage(receipt):
    hits=coordinates(receipt)
    for count in (1,2):
        for seeds in itertools.combinations(hits,count):
            if set().union(*(hits[s] for s in seeds))==WHOLE.keys():
                used=set()
                for s in seeds:
                    keys=sorted(set(hits[s])-used);used.update(keys);print(s,*keys)
                return
    raise RuntimeError(f'no single/two-seed detached coverage: { {s:list(x) for s,x in hits.items()} }')

def preflight(receipt):
    assert batch.sha(J)==HASH
    hits=coordinates(receipt)
    runs=((12001,'variants-r1',('collapsed_palace','lost_shipyard','starlit_observatory','whale_skeleton')),
          (-50119,'variants-r2',('suspended_village',)))
    record={}
    with zipfile.ZipFile(J) as z:
        for gs,tag,keys in runs:
            assert not (D/tag).exists(), f'disposable runtime already exists: {tag}'
            windows=[]
            for key in keys:
                site=hits[gs][key]; places=area(site)
                assert len(places)==4 and tuple(site['chunk']) in places
                base='data/riftstrata/worldgen/'
                pool=json.loads(z.read(base+f'template_pool/far_rift/sites/{key}.json'))
                expected_weights={f'riftstrata:{old_template(key)}':2,site['template']:1}
                assert {el['element']['location']:el['weight'] for el in pool['elements']}==expected_weights
                assert all(el['element']['projection']=='rigid' and el['element']['processors']=='minecraft:empty'
                    for el in pool['elements'])
                ss=json.loads(z.read(base+f'structure_set/far_rift_{key}.json'))
                assert ss['structures']==[{'structure':'riftstrata:far_rift/sites/'+key,'weight':1}]
                place=ss['placement']
                assert place['type']=='minecraft:random_spread'
                a=read_template(old_template(key));b=read_template(site['template'].removeprefix('riftstrata:'))
                assert all(a[p]==b[p] for p in a.keys()&b.keys())
                assert len(set(a)^set(b))==EXPECTED_DIFF[key]
                assert all((x>>4,zz>>4) in places for p in a.keys()|b.keys()
                           for x,_,zz in (worldpoint(p,site),))
                windows.append({'key':key,'center_chunk':site['chunk'],'world_root':site['root'],'full_window':sorted(places),
                   'root_template':site['template'],'rotation':site['rotation'],'old_new_pool_weights':expected_weights,
                   'expected_native_pieces':site['pieces'],'known_typed_delta':EXPECTED_DIFF[key],'unchanged_placement':place})
            seen=set()
            for w in windows:
                pts={tuple(p) for p in w['full_window']}
                assert not pts.intersection(seen);seen.update(pts)
            record[str(gs)]={'runtime_prefix':tag,'windows':windows,'fresh_path_vacant':True,'overlap_blocks':0}
    print(json.dumps({'frozen_candidate':HASH,'detached_receipt':batch.sha(Path(receipt)),
       'preflight_without_game':True,'native_full_not_observed':True,'runs':record},indent=2))

def read_template(path):
    with zipfile.ZipFile(J) as z:
        data=batch.nbt_lite(gzip.decompress(z.read(f'data/riftstrata/structures/{path}.nbt')))
    return {tuple(v['pos']):(data['palette'][v['state']],v.get('nbt')) for v in data['blocks']}

def old_template(key):
    return ('far_rift/sites/' if key!='suspended_village' else 'far_rift/sites/')+WHOLE[key]

def rot(x,z,rotation):return ((x,z),(-z,x),(-x,-z),(z,-x))[ROT[rotation]]
def worldpoint(p,site):
    x,y,z=site['root']; dx,dz=rot(p[0],p[2],site['rotation'])
    return x+dx,y+p[1],z+dz

def area(site):
    x0,_,z0,x1,_,z1=site['box']
    xs={x0>>4,x1>>4,site['chunk'][0]};zs={z0>>4,z1>>4,site['chunk'][1]}
    out={(x,z) for x in range(min(xs),max(xs)+1) for z in range(min(zs),max(zs)+1)}
    assert len(out)<=12, (out,site)
    return out

def cold(site,world):
    assert batch.seed(world)==site['seed']
    reg=world/REL
    chunks={k:batch.Terrain(batch.read_chunk(reg,*k)) for k in area(site)}
    assert all(v.full for v in chunks.values())
    start=chunks[tuple(site['chunk'])].raw['structures']['starts']['riftstrata:far_rift/sites/'+site['key']]
    assert list(site['chunk'])==[start['ChunkX'],start['ChunkZ']] and len(start['Children'])==site['pieces']
    root=start['Children'][0]
    assert root['BB']==site['box'] and root['rotation']==site['rotation'] and [root['PosX'],root['PosY'],root['PosZ']]==site['root']
    pe=root['pool_element']
    assert pe['location']==site['template'] and pe['projection']=='rigid' and pe['processors']=='minecraft:empty'
    def state(q):
        t=worldpoint(q,site);return batch.state(chunks[t[0]>>4,t[2]>>4],*t)
    def nbt(q):
        t=worldpoint(q,site);m=chunks[t[0]>>4,t[2]>>4].raw.get('block_entities',[])
        return next((b for b in m if tuple(b.get(k) for k in ('x','y','z'))==t),None)
    a=read_template(old_template(site['key'])); b=read_template(site['template'].removeprefix('riftstrata:'))
    added=set(b)-set(a); removed=set(a)-set(b)
    assert len(added)+len(removed)==EXPECTED_DIFF[site['key']] and all(b[p]==a[p] for p in a.keys()&b.keys())
    def matches(p):
        got=state(p); want=b[p][0]
        if got['Name']!=want['Name']:return False
        if 'axis' in want.get('Properties',{}):
            axis=want['Properties']['axis']
            if ROT[site['rotation']]%2 and axis in ('x','z'):axis={'x':'z','z':'x'}[axis]
            if got.get('Properties',{}).get('axis')!=axis:return False
        return True
    assert all(matches(p) for p in added)
    assert all(state(p)['Name'] in AIR for p in removed),(site,{p:state(p) for p in removed if state(p)['Name'] not in AIR})
    props={}
    for p,(v,be) in b.items():
        if be:
            actual=nbt(p); assert matches(p) and actual and actual.get('LootTable')==be.get('LootTable'),(site,p,be,actual)
            props[str(p)]={'state':state(p),'loot_table':actual['LootTable']}
        elif v['Name'] in ('minecraft:tinted_glass','minecraft:sea_lantern','minecraft:lodestone'):
            assert matches(p),(site,p,state(p));props[str(p)]=state(p)
    if site['key']=='suspended_village':
        for d in start['Children'][1:]:
            bb=d['BB']; v=d['pool_element']['location']
            dep=bb[4]-bb[1]+1
            assert dep in (1,2,3) and bb[0]==bb[3] and bb[2]==bb[5] and bb[4]==site['root'][1]-1
            assert v==f'riftstrata:far_rift/sites/village_split/pier_{dep}'
            t=chunks[bb[0]>>4,bb[2]>>4]
            assert all(batch.state(t,bb[0],y,bb[2])['Name']=='minecraft:stripped_spruce_log' for y in range(bb[1],bb[4]+1))
    return dict(site=site,full=len(chunks),changed={str(p):state(p) for p in sorted(added|removed)},
                protected=props,recognized_native_cells=sum(matches(p) for p in b),authored_cells=len(b))

def main():
    if sys.argv[1]=='--coverage':
        coverage(sys.argv[2]);return
    if sys.argv[1]=='--preflight':
        preflight(sys.argv[2]);return
    source,seed,port,tag,*keys=sys.argv[1:]
    assert 1024<int(port)<65536 and re.fullmatch(r'[-_A-Za-z0-9]{1,40}',tag)
    seed=int(seed);all_sites=coordinates(source)[seed];sites=[all_sites[k] for k in keys]
    assert sites and len(set(keys))==len(sites) and batch.sha(J)==HASH and batch.mem()>=3670016
    run=D/tag;run.mkdir(); world=run/'FarRift68Synthetic'
    (run/'libraries').symlink_to(R/'qa-common/forge-server/libraries')
    (run/'mods').mkdir();(run/'mods/Riftstrata.jar').symlink_to(J)
    (run/'config').mkdir();(run/'config/fml.toml').write_text('versionCheck=false\n')
    (run/'eula.txt').write_text('eula=true\n')
    (run/'server.properties').write_text('server-ip=127.0.0.1\n'
        f'server-port={port}\nlevel-name={world.name}\nlevel-seed={seed}\nonline-mode=false\nview-distance=3\nsimulation-distance=3\nmax-tick-time=180000\n')
    jdk=next((R/'qa-common/jdk').glob('*/bin/java'))
    with (run/'raw.log').open('w') as out:
        p=subprocess.Popen([str(jdk),'-XX:-UsePerfData','-XX:ActiveProcessorCount=1','-Xms256m','-Xmx1200m',
             '@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],
             cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,errors='replace')
        q=queue.Queue(); lines=[]; active=None; fail=None; done=[]
        def read():
            for l in p.stdout:q.put(l)
            q.put(None)
        threading.Thread(target=read,daemon=True).start()
        def send(s):
            out.write('QA> '+s+'\n');out.flush();p.stdin.write(s+'\n');p.stdin.flush()
        def pump(timeout=1):
            try:s=q.get(timeout=timeout)
            except queue.Empty:return
            if s is None:raise EOFError()
            lines.append(s);out.write(s);out.flush()
        def wait(regex,off,seconds):
            deadline=time.monotonic()+seconds
            while time.monotonic()<deadline and batch.mem()>=1572864:
                if any(re.search(regex,s) for s in lines[off:]):return
                pump()
            raise RuntimeError('deadline or available <1.5GiB: '+regex)
        try:
            wait(r'Done \(',0,420)
            for idx,site in enumerate(sites):
                places=area(site)
                x,z=min(places);a,b=max(places)
                active=f'{x*16} {z*16} {a*16+15} {b*16+15}'
                off=len(lines);send(f'execute in {DIM} run forceload add {active}')
                wait(r'Marked .*riftstrata:far_rift',off,110)
                for x,z in sorted(places):
                    token=f'FAR68_FULL_{idx}_{x}_{z}'
                    past=len(lines); end=time.monotonic()+180
                    while True:
                        send(f'execute in {DIM} if loaded {x*16+8} {site["root"][1]} {z*16+8} run say {token}')
                        try:wait(r'\[Server\] '+re.escape(token)+r'\s*$',past,4);break
                        except RuntimeError:
                            if time.monotonic()>end or batch.mem()<1572864:raise
                off=len(lines);send('save-all flush');wait('Saved the game',off,135)
                off=len(lines);send(f'execute in {DIM} run forceload remove {active}')
                wait(r'Unmarked .*riftstrata:far_rift',off,90)
                active=None;done.append(site)
        except BaseException as err:fail=repr(err)
        finally:
            if p.poll() is None:
                if active:
                    try:send(f'execute in {DIM} run forceload remove {active}')
                    except BrokenPipeError:pass
                try:send('stop')
                except BrokenPipeError:pass
            try:
                until=time.monotonic()+180
                while time.monotonic()<until:pump()
            except EOFError:pass
            try:rc=p.wait(timeout=15)
            except subprocess.TimeoutExpired:p.terminate();rc=p.wait(timeout=20);fail='unclean stop'
    result={}
    for site in done:
        try: result[site['key']]=cold(site,world)
        except BaseException as err: result[site['key']]=dict(error=repr(err),site=site)
    dims=sorted(set(re.findall(r'ThreadedAnvilChunkStorage \(([^)]+)\): All chunks are saved',
        (run/'raw.log').read_text().split('QA> stop\n')[-1])))
    force=world/'dimensions/riftstrata/far_rift/data/chunks.dat'
    remain=batch.nbt(force)['data'].get('Forced',[]) if force.exists() else []
    record=dict(seed=seed,jar_sha=HASH,fail=fail,exit=rc,dimensions=dims,far_rift_forced=remain,observed=result,raw_sha=batch.sha(run/'raw.log'))
    (run/'receipt.json').write_text(json.dumps(record,indent=2)+'\n')
    assert rc==0 and fail is None and len(dims)==4 and not remain and set(result)==set(keys) and all('error' not in v for v in result.values()),record
    print('FAR68_NATIVE_COLD_PASS',seed,*keys)

if __name__=='__main__':main()
