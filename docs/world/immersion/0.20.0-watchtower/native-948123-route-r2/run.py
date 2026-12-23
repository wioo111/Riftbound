"""Private; dry preflight is default. --confirmed-slot requires exclusive Forge runtime."""
import argparse, gzip, hashlib, json, re, shutil, socket, subprocess, sys, threading, time
from pathlib import Path
R=Path.cwd(); D=Path(__file__).resolve().parent
sys.path.insert(0,str(R/'qa-repo/tools/fixtures/far_rift_life'))
from collect_saved_population import Terrain, read_chunk, nbt_lite
PLANS={948123:('/tmp/rift19-watchtower-route/native-948123-walk1/Natural61Private',{'tower':(45,13)})}
SHA='bd5be8d14dc42110fe46610b27e9539c35746700405dd173495325a5c5a530d8'
PROD=Path('/tmp/rift-watchtower-final-build/PRIVATE-IMMERSION-b7952dce-complete.jar')
def sha(p):
 with p.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def tree(p):return {str(f.relative_to(p)):sha(f) for f in sorted(p.rglob('*')) if f.is_file() and f.name!='session.lock'}
def nbt(p):return nbt_lite(gzip.decompress(p.read_bytes()))
def force(w):
 p=w/'data/chunks.dat'
 return nbt(p)['data'].get('Forced',[]) if p.exists() else []
def grid(x,z):return {(i,j) for i in range(x-1,x+2) for j in range(z-1,z+2)}
def pre(seed,world,sites):
 assert nbt(world/'level.dat')['Data']['WorldGenSettings']['seed']==seed and not force(world)
 assert cold_paths(world,sites,opened=True)['tower']['qualified']
 a=world/'playerdata/19000000-0000-4000-8000-000000001901.dat'
 assert sha(a)=='7cf39063258651810c22e400d21de10d0d04f9ac809b93b83e9b68e98faa212b'
 return tree(world)
def mem():return int(next(l.split()[1] for l in Path('/proc/meminfo').read_text().splitlines() if l.startswith('MemAvailable:')))
def cold_paths(world,sites,opened=False):
 import zipfile
 cx,cz=sites['tower']
 t=Terrain(read_chunk(world/'region',cx,cz))
 starts=t.raw.get('structures',{}).get('starts',{})
 start=starts.get('riftstrata:ancient_watchtower',{})
 if not start or start.get('id')=='INVALID':
  return {'tower':{'qualified':False,'saved_start':start,'starts':list(starts)}}
 children=start.get('Children',[])
 if len(children)!=1:return {'tower':{'qualified':False,'start':start}}
 c=children[0]
 x,y,z=[int(c[k]) for k in ('PosX','PosY','PosZ')]
 rot=c['rotation']
 r=['NONE','CLOCKWISE_90','CLOCKWISE_180','COUNTERCLOCKWISE_90'].index(rot)
 with zipfile.ZipFile(PROD) as f:
  path=next(n for n in f.namelist() if n.endswith('/structures/ancient/watchtower.nbt'))
  template=nbt_lite(gzip.decompress(f.read(path)))
 assert template['size']==[7,13,7]
 def coords(a,b,c):
  u,v,w=[(a,b,c),(-c,b,a),(-a,b,-c),(c,b,-a)][r];return x+u,y+v,z+w
 terrain={}
 def block(a,b,c):
  u,v,w=coords(a,b,c); key=(u//16,w//16)
  if key not in terrain:terrain[key]=Terrain(read_chunk(world/'region',*key))
  tt=terrain[key];assert tt.full;return tt.block(u,v,w)
 # Verify every authored non-air block, ignoring only unfilled template cells.
 authored=[(e['pos'],template['palette'][e['state']]['Name']) for e in template['blocks'] if template['palette'][e['state']]['Name'] not in ('minecraft:air','minecraft:structure_void')]
 mismatches=[(p,m,block(*p)) for p,m in authored if block(*p)!=m]
 air={'minecraft:air','minecraft:cave_air','minecraft:void_air'}
 stable={'minecraft:'+n for n in ('stone','dirt','grass_block','coarse_dirt','podzol','rooted_dirt','gravel','andesite','granite','diorite','tuff','deepslate','snow_block','calcite','moss_block','sand','sandstone','packed_ice','mud','terracotta')}
 footing=all(block(a,0,b)=='minecraft:cobbled_deepslate' and block(a,-1,b) in stable for a in range(7) for b in range(7))
 doors=all(block(a,b,c) in air for a in (2,3) for b in (2,3) for c in (0,6))
 lanes=[]
 for side in (-1,1):
  for sx in (2,3):
   near=-1 if side<0 else 7; far=near+side
   for offset in (-1,0,1):
    if block(sx,1+offset,near) in stable and block(sx,2+offset,near) in air and block(sx,3+offset,near) in air:
     for offset2 in (-1,0,1):
      if abs(offset-offset2)<=1 and block(sx,1+offset2,far) in stable and block(sx,2+offset2,far) in air and block(sx,3+offset2,far) in air:lanes.append([coords(sx,2+offset,near),coords(sx,2+offset2,far)])
 # Exact archive container coordinates from template, rather than a synthetic chest.
 archive=[]
 for entry in template['blocks']:
  n=entry.get('nbt',{})
  if n.get('LootTable')=='riftstrata:chests/ancient/archive':
   u,v,w=coords(*entry['pos']); tt=Terrain(read_chunk(world/'region',u//16,w//16))
   archive.extend([b for b in tt.raw.get('block_entities',[]) if [b.get('x'),b.get('y'),b.get('z')]==[u,v,w] and b.get('id')=='minecraft:barrel' and (not b.get('LootTable') if opened else b.get('LootTable')==n['LootTable']) and not b.get('Items')])
 return {'tower':{'qualified':not mismatches and footing and doors and bool(lanes) and len(archive)==1,'origin':[x,y,z],'rotation':rot,'child':c,'authored':len(authored),'mismatches':mismatches,'footing':footing,'doors':doors,'lanes':lanes,'archive':archive}}
def main():
 p=argparse.ArgumentParser();p.add_argument('seed',type=int,choices=list(PLANS));p.add_argument('--trial',default='r1')
 p.add_argument('--port',type=int,default=26972);p.add_argument('--confirmed-slot',action='store_true');q=p.parse_args()
 assert re.fullmatch('[a-z0-9]{1,16}',q.trial) and 1024<q.port<65536
 donor,sites=PLANS[q.seed];donor=R/donor;before=pre(q.seed,donor,sites)
 parent=donor.parent
 prior=json.loads((parent/'receipt.json').read_text())
 assert prior['raw_sha']=='f34881c12e5e020351b7fcf542eeb7a0a6618644b5488278fe9f8784b325bc04'==sha(parent/'raw.log')
 assert prior['exit']==0 and len(prior['dimensions'])==4 and prior['donor_unchanged'] and not prior['forcing']
 assert [int(re.match(r'TOWER_STEP index=(\d+)',e)[1]) for e in prior['events'] if e.startswith('TOWER_STEP ')]==list(range(33))
 assert sum(e.startswith('TOWER_LOOT first=true') for e in prior['events'])==1 and not any(e.startswith('TOWER_LOOT first=false') for e in prior['events'])
 print('PREFLIGHT_REAL_COLD_NATIVE_TOWER',q.seed,{k:25 for k in sites},'files',len(before),flush=True)
 assert sha(PROD)==SHA
 if not q.confirmed_slot:return
 fixture=D/'build/NEVER-SHIP-NaturalSurvey61.jar'
 assert sha(fixture)==(D/'build/SHA256SUMS').read_text().split()[0]
 with socket.socket() as s:s.bind(('127.0.0.1',q.port))
 for _ in range(2):
  n=mem(); print('MEM_GATE',n,flush=True);assert n>=3670016 and shutil.disk_usage(R).free>=170*1024**2 and shutil.disk_usage(D).free>=170*1024**2;time.sleep(1)
 case=D/f'native-{q.seed}-{q.trial}';case.mkdir(); world=case/'Natural61Private'
 shutil.copytree(donor,world,ignore=shutil.ignore_patterns('session.lock'))
 assert pre(q.seed,world,sites)==before
 (case/'private-natural61.sentinel').write_text(f'NATURAL61_PRIVATE_PLAYER_GENERATION\n{world.resolve()}\n{q.seed}\n')
 common=R/'qa-common';(case/'libraries').symlink_to(common/'forge-server/libraries')
 (case/'mods').mkdir();(case/'mods/Riftstrata.jar').symlink_to(PROD);(case/'mods/NEVER-SHIP.jar').symlink_to(fixture)
 (case/'eula.txt').write_text('eula=true\n')
 (case/'server.properties').write_text(f'level-name=Natural61Private\nlevel-seed={q.seed}\nserver-ip=127.0.0.1\nserver-port={q.port}\nonline-mode=false\ngamemode=survival\nforce-gamemode=true\nview-distance=3\nsimulation-distance=3\nspawn-protection=0\nmax-tick-time=-1\n')
 java=next((common/'jdk').glob('jdk-17*/bin/java'))
 cmd=[str(java),'-XX:-UsePerfData','-Xms256m','-Xmx1180m','-XX:ActiveProcessorCount=1','-Dprivatenatural61=true',f'-Dprivatenatural61.seed={q.seed}','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
 raw=case/'raw.log'; events=[]; reason=[]; start=time.monotonic()
 with raw.open('x') as f:
  proc=subprocess.Popen(cmd,cwd=case,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,errors='replace',bufsize=1)
  lock=threading.Lock()
  def stop(why):
   with lock:
    if reason or proc.poll() is not None:return
    reason.append(why)
    try:proc.stdin.write('save-all flush\nstop\n');proc.stdin.flush()
    except OSError:pass
  def watchdog():
   while proc.poll() is None:
    if mem()<1572864 or shutil.disk_usage(D).free<100*1024**2 or shutil.disk_usage(R).free<100*1024**2 or (case/'abort.flag').exists() or time.monotonic()-start>660:stop('safety');return
    time.sleep(1)
  threading.Thread(target=watchdog,daemon=True).start()
  try:
   for line in proc.stdout:
    f.write(line);f.flush()
    if 'NATURAL61 ' in line:
     e=line.split('NATURAL61 ',1)[1].strip();events.append(e);print(e,flush=True)
     if e=='READY_FOR_CLEAN_STOP':stop('observer-terminal')
  finally:
   if proc.poll() is None:stop('finally')
   rc=proc.wait()
 dims=sorted(set(re.findall(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",raw.read_text())))
 real={}
 for site in sites:
  real[site]=[int(re.match(r'TOWER_STEP index=(\d+)',e)[1]) for e in events if e.startswith('TOWER_STEP ')]==list(range(33,45)) and all(Terrain(read_chunk(world/'region',i,j)).full for i,j in grid(*sites[site]))
 complete=rc==0 and len(dims)==4 and all(real.values()) and any(e.startswith('PASS_TOWER_SURVIVAL_RESUME') for e in events) and not force(world) and tree(donor)==before and reason==['observer-terminal']
 proof=cold_paths(world,sites,opened=True) if complete else {}
 import math
 pp=world/'playerdata/19000000-0000-4000-8000-000000001901.dat'
 player=nbt(pp) if pp.exists() else {}
 inv=player.get('Inventory',[])
 def count(i):return sum(e['Count'] for e in inv if e['id']==i)
 cold_player=bool(player and math.dist(player['Pos'],[726.5,80,218.5])<.13 and player['Health']>0 and player['playerGameType']==0 and count('minecraft:compass')==1 and count('minecraft:map')==1 and count('minecraft:book')==2 and count('minecraft:lapis_lazuli')==8)
 complete=complete and cold_player and sum(e.startswith('TOWER_LOOT first=true') for e in events)==0 and sum(e.startswith('TOWER_LOOT first=false moved=[]') for e in events)==1
 positives={k:bool(v.get('strict_positive',v.get('qualified',False))) for k,v in proof.items()}
 receipt=dict(prior_actual_steps=33,current_actual_steps=len([e for e in events if e.startswith('TOWER_STEP ')]),prior_vertical_steps=16,current_vertical_steps=0,seed=q.seed,production_sha=SHA,fixture_sha=sha(fixture),raw_sha=sha(raw),exit=rc,dimensions=dims,stop=reason,
   events=events,real_route=real,clean=complete,donor_unchanged=tree(donor)==before,forcing=False,
   eligible_denominator='12 new actual collision stations after original 33, same cold actor; no teleport or grants on this arm',
   positive=positives,cold=proof,player_cold=player,player_cold_pass=cold_player)
 (case/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n')
 print(json.dumps({k:v for k,v in receipt.items() if k not in ('events','cold')},indent=2))
 raise SystemExit(0 if complete and all(positives.values()) else 1)
if __name__=='__main__':main()
