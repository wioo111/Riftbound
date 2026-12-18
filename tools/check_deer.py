"""Resource invariants and optional packaged-client evidence assertions."""
import json,sys
from pathlib import Path
from PIL import Image
root=Path(__file__).resolve().parents[1]
assets=root/'src/main/resources/assets/riftbound'
data=assets.parents[1]/'data/riftbound'
def read(p):return json.loads(p.read_bytes())
geo=read(assets/'geo/deerclops.geo.json')['minecraft:geometry'][0]
names=set()
areas=set()
total=0
for b in geo['bones']:
    assert b['name'] not in names and (b['name']=='root' or b['parent'] in names)
    names.add(b['name'])
    for c in b['cubes']:
        total+=1
        x,y=c['uv']
        w,h,d=c['size']
        assert min(w,h,d)>0 and x>=0 and y>=0 and x+2*(w+d)<=1024 and y+h+d<=1024
        rect={(u,v) for u in range(x,x+2*(w+d)) for v in range(y,y+h+d)}
        assert areas.isdisjoint(rect)
        areas.update(rect)
assert 600<=total<1400 and {'head','eye','pupil','lid','jaw','hips','coat','neck'}<=names
for side in 'LR':
    for part in ['leg','shin','foot','arm','fore','paw','antler']:assert part+side in names
assert not any(x.lower() in {'base','crystal','laser'} for x in names)
for suffix in ['', '_glowmask']:
    img=Image.open(assets/f'textures/entity/deerclops{suffix}.png')
    assert img.size==(1024,1024) and img.getbbox()
    if suffix:assert img.getchannel('A').getextrema()==(0,255)
clips=read(assets/'animations/deerclops.animation.json')['animations']
assert set(clips)==set('idle breathe blink watch walk turn roar swipe pound break hurt death'.split())
for key,c in clips.items():
    assert c['bones'].keys()<=names
    for channels in c['bones'].values():
        for track in channels.values():
            assert min(map(float,track))==0 and max(map(float,track))<=c['animation_length']
            if c['loop']:assert list(track.values())[0]==list(track.values())[-1]
src=root/'src/main/java/dev/riftbound'
java=(src/'Deerclops.java').read_text()
for key,lock,hit,end in [('swipe',10,20,44),('pound',16,32,60),('break',18,36,64)]:
    assert f'"{key}",{lock},{hit},{end},' in java
    assert clips[key]['animation_length']==end/20
    for n in ['armL','armR','spine']:
        assert str(hit/20) in clips[key]['bones'][n]['rotation']
for n in ['hostile_flare','eyebrella']:
    assert read(data/f'recipes/{n}.json')['result']['item']=='riftbound:'+n
    assert read(data/f'advancements/{n}_recipe.json')['rewards']['recipes']==['riftbound:'+n]
for l in ['en_us','zh_cn']:
    lang=read(assets/f'lang/{l}.json')
    for k in ('entity.riftbound.deerclops','item.riftbound.deerclops_eyeball','item.riftbound.eyebrella','item.riftbound.hostile_flare'):assert lang[k]
assert b'riftbound:deerclops_eyeball' in (data/'loot_tables/entities/deerclops.json').read_bytes()
assert b'riftbound:deerclops' in (data/'advancements/long_winter.json').read_bytes()
print('PASS winter rig',len(names),total,'UV, glow, 12 clips, strike ticks, recipes, loot, advancement')

if len(sys.argv) > 1:
    log = Path(sys.argv[1]).read_text(encoding='utf-8')
    markers = (
        'DEERLAB_READY', 'CLEAR_NO_INVASION', 'SNOW_INVASION', 'RAGE',
        'RULE_PROTECTED', 'FIRST_KILL_ADVANCEMENT', 'CRYSTAL_READY', 'CRYSTAL_REVIVED',
        'REVIVED_RELOAD', 'ONE_CRYSTAL_CONSUMED',
    )
    at = [log.index(marker) for marker in markers]
    assert at == sorted(set(at))
    assert 'LAB input use' in log
    print('PASS clear-night control, snow invasion, rage, mobGriefing, advancement, revival and reload')


if '--client' in sys.argv:
    evidence=root/'evidence/v0.6.0'
    def log(name):return (evidence/(name+'.log')).read_text(encoding='utf8')
    fight,forest,restore=map(log,['fight','forest0','restore'])
    for name in ['PROTECTED','DOWN','ADVANCED','LOOT_OK']:assert '[Server] '+name in fight,name
    for name in ['RESUMED','RETAINED','FENCES_DISABLED','FIVE_BOSSES']:assert '[Server] '+name in forest,name
    for name in ['CRAFTED','RAIN_SPEED','COOLDOWN','NATURAL_ARRIVAL','GRIEF_OFF']:assert '[Server] '+name in restore,name
    assert re.search(r'WIN \d+ break \d+ 220.0f 1 ',fight)
    assert re.search(r'WIN 370 pound 32 [^\n]+ 15.0f \d+ 13 ',fight)
    assert 'FOREST 280 swipe 29 196.76799f 0' in forest
    assert re.search(r'FOREST 360 swipe 29 .*? 180  ',forest)
    assert re.search(r'FOREST 440 swipe 29 .*? 20.0f   ',forest)
    uid=re.search(r'FOREST 810 pound 26 196.76799f .*?(\[I;[^\]]+\])',forest).group(1)
    assert any('RESTORED idle 0 196.76799f' in line and uid in line for line in restore.splitlines())
    print('PASS packaged client break, shield, damage, loot, advancement, freeze and warmth, recipe crafting, UUID and event reload, natural spawn, coexistence')

    duel=log('duel')
    before=re.search(r'BEFORE (\[I;[^\]]+\])',duel).group(1)
    assert '[Server] UNLOADED' in duel and 'AFTER '+before in duel
    assert '[Server] IRON_WIN' in duel and '20.0f 22 81' in duel
    print('PASS legacy save chunk return and iron sword + shield victory')
