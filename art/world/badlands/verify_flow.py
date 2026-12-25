"""Offline checks on exported functions, event/scene timing and mono asset headers.
No claims about engine command parsing, enemy AI, client lighting or hearing tests.
"""
from atmosphere import *
from world import zones,mobs,loot,g,pal
from unsupported import loose
import re,subprocess as sp
ns='badlands_test'
root=Path('devpack/data')/ns/'functions'
scripts={p.relative_to(root).with_suffix('').as_posix():p.read_text().strip().splitlines() for p in root.rglob('*.mcfunction')}
def test():
 assert not list(loose())
 cancel=set(row.split(':')[-1] for row in scripts['disable'] if row.startswith('schedule clear'))
 linked=set()
 for name,rows in scripts.items():
  for line in rows:
   for f in re.findall('function badlands_test:([a-z_0-9/]+)',line):
    assert f in scripts,(f,name)
    if 'schedule function' in line and not name.startswith('stage/'):linked.add(f)
 assert cancel==linked,(cancel-linked,linked-cancel)
 assert len(scripts['watch'])==len(CUES)+1
 spawns=0;sim=0;blocks=0
 for key,allFX in CUES.items():
  starts=scripts['event/'+key]
  guard=next(x for x in scripts['watch'] if x.endswith(':event/'+key))
  assert 'gamemode=survival' in guard and 'in minecraft:overworld' in guard
  assert all('unless data storage badlands_test:test '+field+'.'+key in guard for field in ('pending','passed'))
  if key=='cache':
   assert 'if block 110 74 8 minecraft:chest unless data block 110 74 8 Items[3]' in guard
   assert len(loot[110,8,10])==4
  if key=='alarm':assert 'tripwire_hook[powered=true]' in guard
  pending='pending.'+key;passed='passed.'+key
  log=[];active={};observed=[]
  for line in starts:
   if line.startswith('schedule'):
    a,b,fn,t,replace=line.split()
    assert replace=='replace' and fn not in active
    active[fn]=int(t[:-1])
   else:log.append((0,line))
  for fn,t in sorted(active.items(),key=lambda item:item[1]):
   for row in scripts[fn.split(':')[1]]:
    prefix='execute if data storage badlands_test:test active in minecraft:overworld run '
    assert row.startswith(prefix)
    log.append((t,row[len(prefix):]))
  state0=set();trigger_count=0
  for t,line in log:
   if line.startswith('data modify'):state0.add(line.split()[4])
   if line.startswith('data remove'):state0.remove(line.split()[4])
   if 'playsound' in line:
    parts=line.split()
    x,y,z=map(float,parts[2:5]);snd=parts[7].split(':')[1]
    observed.append((t,snd,int(x),int(z),int(y)-64))
   assert pending in state0 or passed in state0
   if line.startswith('function badlands_test:spawn/'):
    trigger_count+=1;assert t==DELAY[key] and t>observed[0][0]
   if ':effect/' in line:
    parts=line.split(' run function badlands_test:')
    ed=CHANGES[key,t]
    for q,a,b in ed:
     assert g(*q)==a
     assert 'if block '+coords(q,64)+' '+state(a) in parts[0]
    assert scripts[parts[1]]==['setblock '+coords(q,64)+' '+state(b) for q,_,b in ed]
    blocks+=len(ed)
  assert observed==allFX,(observed,allFX)
  assert state0=={passed}
  assert trigger_count==(key in zones)
  if key not in zones:continue
  starts=scripts['spawn/'+key];assert len(starts)==2*len(zones[key][1])
  for i,(entity,x,z,y) in enumerate(zones[key][1]):
   do,retry=starts[i*2:i*2+2]
   assert 'unless entity @a[gamemode=survival,distance=..4]' in do
   assert ' if entity @a[gamemode=survival,distance=..4] run schedule' in retry
   assert 'distance=..40' in do and 'distance=..40' in retry
   assert retry.endswith('60t replace') and scripts['retry/'+key+'_'+str(i)]==[do]
   for yy in range(y-1,y+3):assert f'if block {x} {yy+64} {z} minecraft:'+g(x,z,yy).split(':')[0] in do
   assert 'run summon riftstrata:'+entity+f' {x+.5} {y+64} {z+.5}' in do
   spawns+=1
   # Evaluate the generated distance tests at both boundaries including a retreated or blocked player.
   near,far=sorted(map(int,re.findall(r'distance=\.\.(\d+)',do)))
   for d,d2,clear,on,expected in [(4,4,True,True,0),(4,5,True,True,1),(4,5,True,False,0),(4.01,9,True,True,1),(40,5,True,True,1),(41,6,True,True,0),(5,7,False,True,0)]:
    initial=near<d<=far and clear
    later=d<=near and near<d2<=far and clear and on
    assert initial+later==expected;sim+=1
 assert spawns==len(mobs) and blocks==sum(map(len,CHANGES.values()))
 print(len(CUES),'event chains,',sum(map(len,CUES.values())),'sound calls,',blocks,'conditional edits,',len(cancel),'cancelable tasks,',sim,'distance cases')
 timeline=json.loads(Path('timeline.json').read_text());rows=Path('motioncams').read_text().splitlines()
 hits=frames_for(rows,timeline['labels'],zones)
 assert hits=={k:t for k,t in timeline['hits'].items() if k!='cache'}
 eye=list(map(float,rows[timeline['hits']['cache']].split()[1:4]))
 assert sum((a-b)**2 for a,b in zip(eye,(110.5,8.5,10.5)))<16
 assert save_edits(timeline['hits'],[r.split()[0] for r in rows],pal)==Path('motion.changes').read_text().splitlines()
 assert [tuple(o[:3]) for o in json.loads(Path('spatial.json').read_text())]==sorted([(round((frame+round(1.2*t))/24,3),key,snd) for key,frame in timeline['hits'].items() for t,snd,*_ in CUES[key] if key!='court' or t==0])
 assets=Path('devresources/assets/badlands_test')
 names=json.loads((assets/'sounds.json').read_text())
 assert set(names)=={q[1] for v in CUES.values() for q in v}
 for n in names:
  f=assets/'sounds'/(n+'.ogg')
  assert names[n]['sounds'][0]['name']==ns+':'+n
  stream=json.loads(sp.check_output(['ffprobe','-loglevel','error','-show_streams','-of','json',str(f)]))['streams'][0]
  assert stream['channels']==1 and stream['codec_name']=='vorbis'
 print('Offline crossings and staged cache cue match. All',len(names),'resource sounds are mono Ogg Vorbis.')
if __name__=='__main__':test()
