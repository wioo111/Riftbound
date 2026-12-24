"""Fresh, stock Forge seed -50119; no helper mod or world edits.
Default only verifies A/B and sealed earlier positive. Explicit root flag runs
one arm, sequential; all original source paths are read-only.
"""
import argparse,hashlib,json,pathlib,gzip,re,shutil,socket,subprocess,threading,time,zipfile,sys
W=pathlib.Path('/workspace/scratch/8b668d397669')
BASE=W/'qa-bench-current/pregen/-50119/Bench-50119'
BASE_TREE='4fb729d43290f72d84a92360652edbad50382627b4b3c04e019a27b5ebfc1d75'
SCOUT=pathlib.Path('/tmp/rift61-f77d-audit/cascade_cold.py')
SCOUT_SHA='8d0649a83984c1fbcb161af7651598d367f9b82547ddac502cf121d50f5d4412'
CHANGES={'data/riftstrata/loot_tables/chests/ancient/tomb.json','dev/riftstrata/world/crafts/CraftsMaterials.class','dev/riftstrata/world/landforms/CaveCascade$1.class','dev/riftstrata/world/landforms/CaveCascade.class','dev/riftstrata/world/landforms/CaveCascadeShape.class'}
A_EXACT='942303e69643d272caf5f0667fbbdb1dad8b196c2d99eb54852bb4183efe8715'
B_EXACT='d40db99aac15ea9b872ab80454bd47aabe22e07c0c79d9e4b42c18a3b9742294'
def sha(f):
 with f.open('rb') as s:return hashlib.file_digest(s,'sha256').hexdigest()
def tree(w):
 m={str(f.relative_to(w)):sha(f) for f in sorted(w.rglob('*'))if f.is_file()and f.name!='session.lock'}
 return len(m),hashlib.sha256(json.dumps(m,sort_keys=True,separators=(',',':')).encode()).hexdigest()
def entries(p):
 with zipfile.ZipFile(p)as z:
  assert z.testzip() is None
  assert len(z.namelist())==len(set(z.namelist()))
  return {n:hashlib.sha256(z.read(n)).hexdigest()for n in z.namelist()}
def scout(world):
 return json.loads(subprocess.check_output([sys.executable,'-B',str(SCOUT),str(world),'-10','-9'],cwd=W,text=True))
def mem():return int(next(l.split()[1]for l in pathlib.Path('/proc/meminfo').read_text().splitlines()if l.startswith('MemAvailable:')))
def main():
 p=argparse.ArgumentParser();p.add_argument('A',type=pathlib.Path);p.add_argument('Asha');p.add_argument('B',type=pathlib.Path);p.add_argument('Bsha');p.add_argument('arm',choices=('A','B'));p.add_argument('--root-approved',action='store_true');q=p.parse_args()
 A,B=q.A.resolve(),q.B.resolve();assert sha(A)==q.Asha==A_EXACT and sha(B)==q.Bsha==B_EXACT and sha(SCOUT)==SCOUT_SHA
 aa,bb=entries(A),entries(B);assert aa.keys()==bb.keys();changed={n for n in aa if aa[n]!=bb[n]};assert changed==CHANGES,changed
 assert tree(BASE)==(19,BASE_TREE)
 historical=scout(BASE);assert historical['seed']==-50119 and not historical['forced'] and any(x['origin']==[-151,24,-135]for x in historical['results'])
 print('PREFLIGHT same prior source19',BASE_TREE,'changed',sorted(changed),'positive',historical['results'],flush=True)
 if not q.root_approved:return
 case=pathlib.Path(__file__).parent/('fresh-combined-'+q.arm);assert not case.exists();port=26979
 with socket.socket()as s:s.bind(('127.0.0.1',port))
 for _ in range(2):
  print('MEM_GATE',mem(),flush=True);assert mem()>=3670016 and min(shutil.disk_usage(W).free,shutil.disk_usage(case.parent).free)>=170*1024**2;time.sleep(1)
 case.mkdir();world=case/'CascadeFresh-50119';assert not world.exists()
 common=W/'qa-common';(case/'libraries').symlink_to(common/'forge-server/libraries')
 (case/'mods').mkdir();production=A if q.arm=='A' else B;(case/'mods/complete.jar').symlink_to(production)
 assert len(list((case/'mods').iterdir()))==1 and sha(case/'mods/complete.jar')==sha(production)
 (case/'eula.txt').write_text('eula=true\n')
 (case/'server.properties').write_text('level-name=CascadeFresh-50119\nlevel-seed=-50119\nlevel-type=minecraft:normal\ngenerate-structures=true\ngamemode=survival\ndifficulty=normal\nonline-mode=false\nserver-ip=127.0.0.1\nserver-port=26979\nview-distance=4\nsimulation-distance=5\nspawn-protection=0\nmax-tick-time=-1\n')
 (case/'config').mkdir();(case/'config/fml.toml').write_text('versionCheck=false\n')
 (case/'input.json').write_text(json.dumps(dict(seed=-50119,arm=q.arm,prod=sha(production),world_absent_before=True,old_donor=BASE_TREE,scout=SCOUT_SHA,mods=['complete.jar'],changes=sorted(changed)),indent=2)+'\n')
 java=next((common/'jdk').glob('jdk-17*/bin/java'));cmd=[str(java),'-XX:-UsePerfData','-Xms192M','-Xmx1150M','-XX:ActiveProcessorCount=1','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
 raw=case/'native.log';reasons=[];eof=False;started=time.monotonic();lock=threading.Lock()
 with raw.open('x')as out:
  proc=subprocess.Popen(cmd,cwd=case,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,errors='replace',bufsize=1)
  def stop(why):
   with lock:
    if reasons or proc.poll() is not None:return
    reasons.append(why)
    try:proc.stdin.write(('seed\n'if why=='ready' else '')+'save-all flush\nstop\n');proc.stdin.flush()
    except OSError:pass
  def watchdog():
   while proc.poll()is None:
    if mem()<1572864 or min(shutil.disk_usage(W).free,shutil.disk_usage(case).free)<100*1024**2 or time.monotonic()-started>360:stop('safety');return
    time.sleep(1)
  threading.Thread(target=watchdog,daemon=True).start()
  try:
   for line in proc.stdout:
    out.write(line);out.flush()
    if 'Done (' in line:stop('ready')
   eof=True
  finally:
   if proc.poll()is None:stop('finally')
   rc=proc.wait()
 log=raw.read_text();dims=sorted(set(re.findall(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",log)))
 clean=rc==0 and eof and reasons==['ready']and len(dims)==4 and 'All dimensions are saved' in log
 cold=scout(world)if clean else {};positive=bool(cold.get('results')) and len(cold.get('full',[]))==9 and cold.get('seed')==-50119 and not cold.get('forced')
 exact_origin=any(x.get('origin')==[-151,24,-135]for x in cold.get('results',[]))
 untouched=tree(BASE)==(19,BASE_TREE)
 receipt=dict(clean=clean,rc=rc,eof=eof,dims=dims,stop=reasons,cold=cold,positive=positive,same_historical_origin=exact_origin,old_donor_unchanged=untouched,raw_sha=sha(raw),production=sha(production),elapsed=time.monotonic()-started,world_absent_before=True)
 (case/'terminal.json').write_text(json.dumps(receipt,indent=2)+'\n');print(json.dumps(receipt,indent=2),flush=True)
 raise SystemExit(0 if clean and positive and untouched else 1)
if __name__=='__main__':main()
