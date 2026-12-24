"""Real GUI control of private copy only. No injected animation, AI, target or damage."""
import re,subprocess,sys,time,json,uuid,hashlib
from pathlib import Path
r=Path(__file__).resolve().parent;log=r/'client-console.log'
T='@e[type=riftstrata:coffin_revenant,tag=qa295v0,limit=1]'
def ui(*args):
 out=subprocess.check_output([sys.executable,'-B',str(r/'native_input.py'),*args],text=True)
 print(out,flush=True);assert 'ERROR' not in out and 'focus False' not in out
 return out
def actual(s,expect,wait=.65):
 start=log.stat().st_size
 ui('focus','key t','wait .35','text '+s,'wait .5','key Return',f'wait {wait}')
 deadline=time.monotonic()+10
 while time.monotonic()<deadline:
  with log.open('rb') as f:f.seek(start);new=f.read().decode('utf8','replace')
  if re.search(expect,new,re.I):print('NATIVE_FEEDBACK',s,[l for l in new.splitlines() if re.search(expect,l,re.I)],flush=True);return new
  time.sleep(.25)
 raise RuntimeError(f'HOLD absent actual feedback {s} {new[-300:]}')
def uid(i):return uuid.UUID(f'29500000-0000-4000-8000-00000000000{i}')
def arr(i):
 b=uid(i).bytes
 return '[I;'+','.join(str(int.from_bytes(b[j:j+4],'big',signed=True)) for j in range(0,16,4))+']'
def spot(i):return (160+10*(i%4),-6+12*(i//4))
def sel(i):return f'@e[type=riftstrata:coffin_revenant,tag=qa295v{i},limit=1]'
def hp(sel):
 txt=actual(f'/data get entity {sel} Health','following entity data')
 m=re.search(r'following entity data:\s*([0-9.]+)f',txt);assert m,txt
 return float(m[1])
def pos(sel):return actual(f'/data get entity {sel} Pos','following entity data')
def camera(s,x,y,z):actual(f'/tp @s {x} {y} {z} facing entity {s} eyes','Teleported')
def mode(desired):
 txt=actual('/data get entity @s playerGameType','following entity data')
 m=re.search(r'following entity data:\s*([0-3])(?:b)?',txt)
 assert m,txt
 want={'creative':1,'survival':0}[desired]
 if int(m[1])!=want:actual('/gamemode '+desired,'game mode')
def setup():
 mode('creative')
 # Broad controlled floor and perimeter prevent the prior accidental fall.
 # Explicit normal mobs, no NoAI flag; no natural spawn claim.
 for cmd,pat in (
 ('/gamerule doMobSpawning false','doMobSpawning'),
 ('/gamerule doDaylightCycle false','doDaylightCycle'),('/gamerule doWeatherCycle false','doWeatherCycle'),
 ('/weather clear','weather'),('/time set 18000','Set the time'),
 ('/tp @s 176.5 114 0.5 0 0','Teleported'),
 ('/fill 145 109 -16 205 109 16 glowstone','Successfully filled'),
 ('/fill 145 110 -16 205 112 -16 stone','Successfully filled'),
 ('/fill 145 110 16 205 112 16 stone','Successfully filled'),
 ('/fill 145 110 -15 145 112 15 stone','Successfully filled'),
 ('/fill 205 110 -15 205 112 15 stone','Successfully filled'),
 ('/tp @s 176.5 110 0.5 0 0','Teleported')):
  actual(cmd,pat)
 ui('shot controlled-arena')
def variant(i):
 assert 0<=i<8
 x,z=spot(i);s=sel(i)
 # Native low fence keeps actor visible and ordinary AI active. All geometry
 # is explicitly controlled in this copy; no mutation of a natural mob.
 actual(f'/fill {x-1} 110 {z-1} {x+1} 110 {z+1} oak_fence','Successfully filled')
 actual(f'/setblock {x} 110 {z} air','Changed the block')
 actual(f'/summon riftstrata:coffin_revenant {x+.5} 110 {z+.5} {{UUID:{arr(i)},Tags:[qa295visual,qa295v{i}],PersistenceRequired:1b,Rotation:[0f,0f]}}','Summoned new')
 actual(f'/data get entity {s} UUID','following entity data')
 camera(s,x+.5,110,z+3.7);ui(f'shot native-coffin-v{i}-front')
 # All stock texture selection is additionally proven by actual post-render observer.
 text=log.read_text(errors='replace');assert f'COFFIN295_RENDER_POST uuid={uid(i)} mask={i} ' in text,f'HOLD no actual draw for {i}'
 if i in (0,7):
  camera(s,x+3.7,110,z+.5);ui(f'shot native-coffin-v{i}-side')
  camera(s,x+.5,110,z-3.7);ui(f'shot native-coffin-v{i}-back')
def ready():
 # Isolate same UUID v0 for dynamic test; other tagged fixtures only.
 for i in range(1,8):actual('/kill '+sel(i),'Killed|No entity was found')
 x,z=spot(0);actual(f'/fill {x-1} 110 {z-1} {x+1} 110 {z+1} air replace oak_fence','Successfully filled')
 for slot,name in [('head','helmet'),('chest','chestplate'),('legs','leggings'),('feet','boots')]:
  actual(f'/item replace entity @s armor.{slot} with minecraft:iron_{name}','Replaced')
 actual('/item replace entity @s weapon.offhand with minecraft:shield','Replaced')
 actual('/give @s minecraft:bread 8','Gave')
 actual('/data get entity '+T+' UUID','following entity data');pos(T);hp(T)
def attack(kind,x,y,z):
 assert kind in ('ordinary','axe','fire')
 # Operator supplies native observed safe position within <=2.5m, y=110.
 # No target reposition, no health/recovery write, no status injection.
 assert y==110 and 148<x<202 and -13<z<13
 mode('creative');pos(T);before=hp(T)
 assert before>({'ordinary':4,'axe':7,'fire':9}[kind]),'HOLD insufficient same-subject health'
 weapon={'ordinary':'minecraft:wooden_sword','axe':'minecraft:wooden_axe',
 'fire':'minecraft:wooden_sword{Enchantments:[{id:"minecraft:fire_aspect",lvl:1s}]}'}[kind]
 actual(f'/item replace entity @s weapon.mainhand with {weapon}','Replaced')
 actual('/execute at '+T+' run tp @s ~ ~ ~2.1 180 12','Teleported',.3)
 ui(f'shot native-{kind}-before')
 # Actual survival admission. Ordinary arm holds shield through real
 # anticipated 16t hostile attack, then uses native left click in recovery.
 # Timing is approximate; actual health and frame proof, not intended timing,
 # determines acceptance. Axe/fire use vanilla item attack, not /damage.
 actions=['video-start native-coffin-'+kind+' 12','key t','wait .35','text /gamemode survival','wait .5','key Return','wait .25']
 if kind=='ordinary':actions+=['button-down 3','wait 1.45','button-up 3','wait .1']
 actions+=['button-down 1','wait .1','button-up 1','wait .2',f'shot native-{kind}-during','wait 1.0',f'shot native-{kind}-near-recovery','button-down 3','wait 1.3','button-up 3','key t','wait .35','text /gamemode creative','wait .5','key Return','wait 6','video-status']
 ui(*actions)
 actual('/data get entity '+T+' UUID','following entity data');after=hp(T);pos(T)
 print('ACTUAL_NATIVE_HEALTH',kind,before,after,'accepted',after<before,flush=True)
 if after>=before:raise RuntimeError('HOLD ordinary hit was blocked/missed: no lid acceptance')
 print('Review actual post-render lid rotations, same-frame native clip, and actual sound/subtitle; no inferred angle or successful fire without real flame.')
if __name__=='__main__':
 arm=sys.argv[1]
 if arm=='setup':setup()
 elif arm=='variant':variant(int(sys.argv[2]))
 elif arm=='gallery':
  for i in range(8):variant(i)
 elif arm=='ready':ready()
 elif arm in ('ordinary','axe','fire'):attack(arm,*map(float,sys.argv[2:5]))
 else:raise ValueError(arm)
