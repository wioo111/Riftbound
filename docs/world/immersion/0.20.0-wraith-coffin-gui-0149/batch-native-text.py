"""Actual private one-client controls only. No direct mob AI/animation/position writes."""
import re,subprocess,sys,time
from pathlib import Path
r=Path(__file__).resolve().parent
log=r/'client-console.log'
W='@e[type=riftstrata:wraith,tag=qa294295,limit=1]'
C='@e[type=riftstrata:coffin_revenant,tag=qa294295,limit=1]'
def ui(*args):
    out=subprocess.check_output([sys.executable,'-B',str(r/'native_input.py'),*args],text=True)
    print(out,flush=True)
    assert 'ERROR' not in out and 'focus False' not in out
    return out
def actual(s,expect,wait=.7):
    start=log.stat().st_size
    ui('focus','key t','wait .4','text '+s,'wait .7','key Return',f'wait {wait}')
    deadline=time.monotonic()+10
    while time.monotonic()<deadline:
        with log.open('rb') as f:f.seek(start);new=f.read().decode('utf8','replace')
        if re.search(expect,new,re.I):
            print('NATIVE FEEDBACK',s,[l for l in new.splitlines() if re.search(expect,l,re.I)],flush=True);return new
        time.sleep(.25)
    raise RuntimeError(f'HOLD absent actual feedback {s} {new[-300:]}')
def pos(sel):
    return actual(f'/data get entity {sel} Pos','following entity data')
def hp(sel):
    return actual(f'/data get entity {sel} Health','following entity data')
def camera(sel,x,y,z):
    actual(f'/tp @s {x} {y} {z} facing entity {sel} eyes','Teleported')
def clip(label,*actions,n=15):
    assert re.fullmatch(r'[a-zA-Z0-9_-]+',label)
    ui('video-start '+label+' '+str(n),*actions,'wait '+str(n+1),'video-status')
    assert (r/(label+'.mkv')).stat().st_size>1000
def clean():
    actual('/data get entity @s playerGameType','following entity data')
    actual('/kill @e[tag=qa294295]','Killed|No entity was found')
def setup():
    # Controlled spatially separate new arena in copied prior client synthetic world.
    # Existing old tagged mobs unchanged. No claim of natural woods.
    for cmd,pat in (
        ('/data get entity @s playerGameType','following entity data'),('/difficulty','difficulty'),
        ('/gamerule doMobSpawning false','doMobSpawning'),
        ('/gamerule doDaylightCycle false','doDaylightCycle'),
        ('/gamerule doWeatherCycle false','doWeatherCycle'),
        ('/weather clear','weather'),('/time set 18000','Set the time'),
        ('/tp @s 80.5 83 0.5 0 0','Teleported'),
        ('/fill 68 79 -12 104 79 12 stone','Successfully filled'),
        ('/fill 68 80 10 104 84 10 birch_planks','Successfully filled'),
        ('/fill 69 80 -10 82 84 -10 dark_oak_leaves[persistent=true]','Successfully filled'),
        ('/fill 69 80 -10 69 84 -10 dark_oak_log','Successfully filled'),
        ('/fill 82 80 -10 82 84 -10 dark_oak_log','Successfully filled'),
        ('/tp @s 78.5 80 4.5 180 0','Teleported'),
    ):actual(cmd,pat)
    ui('shot controlled-backgrounds')
    for piece in ('helmet','chestplate','leggings','boots'):
        actual('/item replace entity @s armor.'+{'helmet':'head','chestplate':'chest','leggings':'legs','boots':'feet'}[piece]+' with minecraft:iron_'+piece,'Replaced')
    actual('/item replace entity @s weapon.offhand with minecraft:shield','Replaced')
    actual('/give @s minecraft:bread 8','Gave')
def wraith():
    actual('/summon riftstrata:wraith 76.5 80 0.5 {Tags:[qa294295],PersistenceRequired:1b}','Summoned new')
    # Same living UUID, no NoAI, no direct animation triggers. Camera relocations before action only.
    actual('/data get entity '+W+' UUID','following entity data')
    camera(W,76.5,80,5);ui('shot wraith-dark-leaf-frame')
    camera(W,76.5,80,-5);ui('shot wraith-pale-wall-frame')
    camera(W,78.5,80,7.5); pos(W)
    print('Arm 1: survival approach/turn, fixed camera yaw to initial Wraith; use real movement, no source/target edits.',flush=True)
    # clip before actual survival transition; paste is real UI input, normal actor action.
    ui('video-start wraith-chase-stop 18','key t','wait .35','text /gamemode survival','wait .5','key Return','wait 1.2','key w 0.8','wait .8','key a 0.9','wait 1','key d 0.9','button-down 3','wait 2.5','button-up 3','shot wraith-active-lowparticles','key t','wait .35','text /gamemode creative','wait .5','key Return','wait 6','video-status')
    # Confirm actual game mode from chat, movement/pose via clip and real position only.
    pos(W);hp(W);ui('shot wraith-after-disengage')
    print('Review actual clip movement/stop and manifest text/audio. Stationary, occluded, missed transition => scoped HOLD. Do not infer motion from resource alone.',flush=True)
def coffin():
    actual('/data get entity @s playerGameType','following entity data')
    actual('/summon riftstrata:coffin_revenant 95.5 80 0.5 {Tags:[qa294295],PersistenceRequired:1b}','Summoned new')
    actual('/data get entity '+C+' UUID','following entity data')
    camera(C,95.5,80,-7);pos(C)
    actual('/item replace entity @s weapon.mainhand with minecraft:stone_sword','Replaced')
    # real pursuit walk, not teleported/motion-forced.
    ui('video-start coffin-native-walk 15','key t','wait .35','text /gamemode survival','wait .5','key Return','wait 2','key s 1.3','button-down 3','wait 3','button-up 3','shot coffin-walking-lowparticles','key t','wait .3','text /gamemode creative','wait .5','key Return','wait 6','video-status')
    pos(C);hp(C)
    print('Actual walk clip: if movement/traces not onscreen, HOLD; next attack arms independently controlled.',flush=True)
def attack(kind,x,y,z):
    # Actual same controlled mob; camera player relocation only before arm,
    # never reposition entity or change recovery, health, AI or animation.
    actual('/data get entity @s playerGameType','following entity data')
    camera(C,x,y,z)
    if kind=='sword':
        actual('/item replace entity @s weapon.mainhand with minecraft:stone_sword','Replaced')
    elif kind=='axe':
        actual('/item replace entity @s weapon.mainhand with minecraft:wooden_axe','Replaced')
    else:
        raise ValueError(kind)
    hp(C);pos(C)
    # Native left click only; camera must actually face entity within 3m
    # and accepted ordinary DAMAGE verified by unchanged same UUID + health delta.
    clip('coffin-'+kind+'-real-click','shot coffin-'+kind+'-before','button-down 1','wait .1','button-up 1','wait .5','shot coffin-'+kind+'-during','wait 1.8','shot coffin-'+kind+'-after',n=9)
    hp(C);pos(C)
    print('If no health delta / frontal guard, do not call ordinary hurt PASS. Choose another actual safe side once (no reroll entity) or HOLD.',flush=True)
def fire(x,y,z):
    actual('/data get entity @s playerGameType','following entity data');camera(C,x,y,z);hp(C);pos(C)
    # Native ordinary flint-and-steel right-click on actual target support.
    # Operator checks screenshot crosshair on floor adjacent to creature first;
    # argument camera faces entity, manually aim down to floor before proceeding.
    actual('/item replace entity @s weapon.mainhand with minecraft:flint_and_steel','Replaced')
    ui('shot coffin-fire-aim-HOLD')
    print('Fire setup only. Inspect floor crosshair and aim via native_input rel before manually invoking fire-click. No direct on-fire NBT or /damage.',flush=True)
def fireclick():
    hp(C)
    clip('coffin-fire-real-click','button-down 3','wait .1','button-up 3','wait .7','shot coffin-fire-during','wait 2.5','shot coffin-fire-after',n=10)
    hp(C);pos(C)
    print('Require real visible ignition + actual mob hurt and same UUID; fire elsewhere is HOLD.',flush=True)
if __name__=='__main__':
    arm=sys.argv[1]
    if arm=='setup':setup()
    elif arm=='wraith':wraith()
    elif arm=='coffin':coffin()
    elif arm in ('sword','axe'):attack(arm,*map(float,sys.argv[2:5]))
    elif arm=='fire-aim':fire(*map(float,sys.argv[2:5]))
    elif arm=='fire-click':fireclick()
    elif arm=='cleanup':clean()
    else:raise ValueError(arm)
