"""One timeline for data pack, local lighting transitions and positional audio.
All source positions are x,z,y in block space. Tick offsets use 20 Hz.
"""
from collections import defaultdict
from pathlib import Path
import json
EXTRA={'approach':(78,171,32,118,202,42),'window':(84,133,34,104,146,38),
       'bridge':(77,43,41,112,48,45),'cache':(105,7,7,115,14,15)}
# Offsets in ticks. The preview uses the same point sources as the world.
CUES={
'approach':[(0,'wind',96,170,38),(33,'chain',102,181,40),(78,'creak',86,184,36)],
'gate':[(0,'creak',108,158,40),(15,'chain',114,148,36),(32,'step',115,144,35)],
'window':[(0,'step',95,127,41),(8,'step',92,127,41),(14,'latch',92,126,43),(38,'step',87,126,41)],
'saloon':[(0,'creak',99,116,40),(13,'step',101,112,41),(19,'step',98,113,40),(52,'chain',87,116,38)],
'alarm':[(0,'bell',108,121,36),(14,'latch',121,127,39)],
'court':[(0,'latch',136,96,38),(13,'chain',142,102,38)],
'cells':[(0,'chain',130,103,27),(13,'step',132,96,25),(22,'step',132,92,25),(44,'chain',135,96,26)],
'chapel':[(0,'creak',61,76,49),(16,'bell',66,76,44),(54,'latch',68,87,43)],
'station':[(0,'wind',106,60,43),(15,'latch',122,65,39)],
'mine':[(0,'stone',100,84,17),(28,'drip',103,87,19),(49,'chain',107,79,16)],
'bridge':[(0,'creak',91,46,42),(34,'stone',96,45,40),(66,'chain',122,47,49)],
'pit':[(0,'stone',131,40,18),(14,'chain',124,50,31)],
'hall':[(0,'drip',105,18,7),(18,'chain',115,20,14),(35,'stone',119,16,9),(57,'step',100,16,7)],
'cache':[(0,'latch',110,8,10),(9,'stone',116,16,11),(44,'step',110,23,7),(65,'chain',104,23,9),(108,'step',99,17,7),(136,'chain',94,14,9)]}
# No new entities. A separate once-only latch schedules existing encounters.
DELAY=dict(gate=37,saloon=28,alarm=17,court=28,cells=35,chapel=37,station=32,mine=46,pit=30,hall=44)
# Block changes are conditional on the expected set, including the figure's base and the lamps.
CHANGES={
 ('window',14):[((x,125,43),'shroomlight','dark_oak_planks') for x in (90,94)] +
 [((92,127,h),m,'air') for h,m in [(43,'wither_skeleton_skull:rotation=0'),(42,'black_wool'),(41,'black_wool')]],
 ('cache',56):[((x,8,17),'soul_lantern:hanging=true','chain') for x in (105,114)],
 **{('cache',t):[(q,'candle:candles=3,lit=false','candle:candles=3,lit=true')] for t,q in
 [(65,(104,23,9)),(94,(98,16,10)),(115,(96,13,9)),(136,(94,11,11))]},
 **{('cache',t):[(q,'chain','lantern:hanging=true')] for t,q in
 [(97,(100,17,10)),(123,(99,11,10)),(139,(94,13,9))]}}
def state(s):
 n,_,rest=s.partition(':')
 return 'minecraft:'+n+('['+rest+']' if rest else '')
def coords(p,off):
 x,z,y=p
 return f'{x} {y+off} {z}'
def export_events(ns,off,zones,write,lookup):
 store=ns+':test'
 active=f'if data storage {store} active'
 watch=[];stop=[f'data remove storage {store} active',f'schedule clear {ns}:watch']
 assert set(zones)==set(DELAY)
 assert set(CUES)==set(zones)|set(EXTRA)
 for k,(box,spawns) in {**zones,**{k:(v,[]) for k,v in EXTRA.items()}}.items():
  x,z,y,xx,zz,yy=box
  predicate=f'if entity @a[gamemode=survival,x={x},y={off+y},z={z},dx={xx-x},dy={yy-y},dz={zz-z}]'
  guard=f'execute {active} unless data storage {store} passed.{k} unless data storage {store} pending.{k} in minecraft:overworld '+predicate
  if k=='alarm':guard+=f' if block 109 {off+35} 121 minecraft:tripwire_hook[powered=true]'
  if k=='cache':
   guard+=f' if block 110 {off+10} 8 minecraft:chest unless data block 110 {off+10} 8 Items[3]'
  watch.append(guard+f' run function {ns}:event/'+k)
  jobs=defaultdict(list)
  for t,snd,a,c,h in CUES[k]:
   # Fixed sources avoid world-global playback. No music or subtitles that reveal threats.
   vol=2.1 if snd in ['wind','bell'] else 1.6
   jobs[t].append(f'execute positioned {a+.5} {h+off+.5} {c+.5} run playsound {ns}:{snd} ambient @a[gamemode=survival,distance=..{int(vol*16)}] ~ ~ ~ {vol} 1')
  for (key,t),edits in CHANGES.items():
   if key!=k:continue
   cmds=[];conditions=[]
   for q,a,b in edits:
    assert lookup(*q)==a,(q,a,lookup(*q))
    conditions.append('if block '+coords(q,off)+' '+state(a))
    cmds.append('setblock '+coords(q,off)+' '+state(b))
   write('effect/'+k+str(t),cmds)
   jobs[t].append('execute '+' '.join(conditions)+f' run function {ns}:effect/{k}{t}')
  if spawns:
   launch=[]
   for index,(kind,X,Z,Y) in enumerate(spawns):
    # Recheck on the server. A sprinting player may reach the ambush during the warning.
    # Retry only once, then skip an occupied site for this run.
    here=f'{X+.5} {Y+off} {Z+.5}'
    stem=f'execute {active} in minecraft:overworld positioned {here} if entity @a[gamemode=survival,distance=..40]'
    people='entity @a[gamemode=survival,distance=..4]'
    safe=stem+' unless '+people
    for u in range(Y-1,Y+3):
     mat=lookup(X,Z,u)
     if u>=Y:assert mat in ['air','red_carpet'] or mat.startswith('rail:'),mat
     safe+=f' if block {X} {u+off} {Z} '+state(mat.split(':')[0])
    do=safe+f' run summon riftstrata:{kind} {here} {{PersistenceRequired:1b,Tags:["badlands_local","badlands_{k}"]}}'
    retry='retry/'+k+'_'+str(index)
    write(retry,[do]);stop.append(f'schedule clear {ns}:{retry}')
    launch.extend([do,stem+' if '+people+f' run schedule function {ns}:{retry} 60t replace'])
   write('spawn/'+k,launch)
   jobs[DELAY[k]].append(f'function {ns}:spawn/{k}')
  # Mark after the last effective world change or summon. An interrupted warning may be retried.
  commit=max([DELAY.get(k,0)]+[t for key,t in CHANGES if key==k])
  jobs[commit]+=[f'data modify storage {store} passed.{k} set value 1b',f'data remove storage {store} pending.{k}']
  start=[f'data modify storage {store} pending.{k} set value 1b']+jobs[0]
  for t in sorted(jobs):
   if t==0:continue
   sub=f'cue/{k}_{t}'
   start.append(f'schedule function {ns}:{sub} {t}t replace')
   stop.append(f'schedule clear {ns}:{sub}')
   write(sub,[f'execute {active} in minecraft:overworld run '+c for c in jobs[t]])
  write('event/'+k,start)
 stop.append(f'data remove storage {store} pending')
 write('disable',stop)
 write('watch',watch+[f'execute {active} run schedule function {ns}:watch 2t replace'])
def frames_for(rows,tracks,zones):
 # Camera path edits only at actual crossings. The alarm and chest require interactions, not proximity.
 hits={}
 for idx,(row,label) in enumerate(zip(rows,tracks)):
  x,z,y=map(float,row.split()[1:4]);y-=1.62
  for key,box in {**{k:v[0] for k,v in zones.items()},**EXTRA}.items():
   if key in hits or key in ['alarm','cache']:continue
   a,c,d,e,u,v=box
   if a<x+.3 and x-.3<e+1 and c<z+.3 and z-.3<u+1 and d<y+1.8 and y<v+1:hits[key]=idx
 return hits
def save_edits(hits,names,pal):
 out=[]
 for (k,t),edits in CHANGES.items():
  if k not in hits:continue
  frame=hits[k]+round(t*24/20)
  assert frame<len(names)
  for (x,z,y),a,b in edits:out.append(f'{names[frame]} {x} {z} {y} {pal.index(a)} {pal.index(b)}')
 return out
