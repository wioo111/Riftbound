"""Resource invariants and optional packaged-client evidence assertions."""
import json,sys,re
from pathlib import Path
from PIL import Image
root=Path(__file__).resolve().parents[1]
assets=root/'src/main/resources/assets/riftstrata'
data=assets.parents[1]/'data/riftstrata'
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
assert {'shardL','shardR'}<=names and 'base' not in names
for suffix in ['', '_glowmask', '_crystal', '_crystal_glowmask']:
    img=Image.open(assets/f'textures/entity/deerclops{suffix}.png')
    assert img.size==(1024,1024) and img.getbbox()
    if suffix.endswith('_glowmask'):assert img.getchannel('A').getextrema()==(0,255)
clips=read(assets/'animations/deerclops.animation.json')['animations']
assert set(clips)==set('idle breathe blink watch walk turn roar swipe pound break hurt death corpse rise throw fissure rake'.split())
for key,c in clips.items():
    assert c['bones'].keys()<=names
    for channels in c['bones'].values():
        for track in channels.values():
            assert min(map(float,track))==0 and max(map(float,track))<=c['animation_length']
            if c['loop']:assert list(track.values())[0]==list(track.values())[-1]
src=root/'src/main/java/dev/riftstrata'
java=(src/'Deerclops.java').read_text()
for key,lock,hit,end in [('swipe',10,20,44),('pound',16,32,60),('break',18,36,64),('fissure',12,28,49),('rake',10,26,50)]:
    assert f'"{key}",{lock},{hit},{end},' in java
    assert clips[key]['animation_length']==end/20
    for n in ['armL','armR','spine']:
        assert str(hit/20) in clips[key]['bones'][n]['rotation']
for n in ['hostile_flare','eyebrella']:
    assert read(data/f'recipes/{n}.json')['result']['item']=='riftstrata:'+n
    assert read(data/f'advancements/{n}_recipe.json')['rewards']['recipes']==['riftstrata:'+n]
for l in ['en_us','zh_cn']:
    lang=read(assets/f'lang/{l}.json')
    for k in ('entity.riftstrata.deerclops','item.riftstrata.deerclops_eyeball','item.riftstrata.eyebrella','item.riftstrata.hostile_flare'):assert lang[k]
assert b'riftstrata:deerclops_eyeball' in (data/'loot_tables/entities/deerclops.json').read_bytes()
assert b'riftstrata:deerclops' in (data/'advancements/long_winter.json').read_bytes()
print('PASS winter rig',len(names),total,'UV, glow, 17 clips, strike ticks, recipes, loot, advancement')



assert 'THROW("throw",12,38,58,15,11)' in java
assert '1.9' in clips['throw']['bones']['spine']['rotation']
assert clips['rise']['animation_length']==44/20
assert clips['throw']['animation_length']==58/20
assert b'#minecraft:wooden_fences' in (data/'tags/blocks/deerclops_breakable.json').read_bytes()
if '--client' in sys.argv:
    from hashlib import sha256
    jar=root/'artifacts/riftstrata-0.6.0.jar'
    assert sha256(jar.read_bytes()).hexdigest()==jar.with_suffix('.jar.sha256').read_text().split()[0]
    e=root/'evidence/v0.6.0'
    def log(name,*markers):
        raw=(e/(name+'.log')).read_text(encoding='utf8')
        assert 'All dimensions are saved' in raw
        for m in markers:assert '[Server] '+m in raw,(name,m)
        return raw
    assert sha256(jar.read_bytes()).hexdigest()=='9d8e3498ebb51707ef3119c7e9300a1ca704b8635108b4109f72c2e14b46227d'
    linear=log('linear','UNLOADED','DOWN_PLAYER')
    flank=log('flank','UNLOADED','RAGE','DOWN_PLAYER')
    def health(raw,action,tick):
        rows=re.findall(r'DUEL '+action+' '+str(tick)+r' [^\n]*?\] ([\d.]+)f ',raw)
        assert rows,(action,tick)
        return float(rows[0])
    for action,tick in [('fissure',28),('rake',26)]:
        assert health(linear,action,tick)<health(linear,action,tick-1)
        assert health(flank,action,tick)==health(flank,action,tick-1)
    early=log('early','UNLOADED','RAGE','IRON_WIN')
    assert early.count('DUEL fissure 28 ')==5 and early.count('DUEL rake 26 ')==4
    assert 'DOWN_PLAYER' not in early
    assert 'left' in (e/'flank-input.log').read_text() and 'left' not in (e/'linear-input.log').read_text()
    print('PASS follow-ups: linear defeat, lateral dodge and sweep exit')
    # Prior production build 404bef2. Keep the original six recordings as regression data.
    guard=log('guard','UNLOADED','DOWN_PLAYER')
    mobile=log('mobile','UNLOADED','RAGE','IRON_WIN')
    for f in (guard,mobile):
        uid=re.search(r'BEFORE (\[I;[^\]]+\])',f).group(1)
        assert 'AFTER '+uid in f
    assert re.search(r'DUEL pound 32 .*? 12.32f 198 ',guard)
    assert 'IRON_WIN' not in guard
    assert len(re.findall(r'DUEL pound 32 .*? 20.0f ',mobile))>=3
    ice=log('crystal','CLEAR_NO_INVASION','SNOW_BIOME','SNOW_INVASION','BREAK_SAFE','RAGE',
        'CRYSTAL_READY','COST_OK','REVIVED','CRYSTAL_RAGE','CRYSTAL_DOWN','CRYSTAL_REWARD')
    assert re.search(r'ICE \d+ rise \d+ 330.0f 2',ice)
    assert re.findall(r'ICE \d+ throw 12 [\d.]+f (\d)',ice)[:3]==['1','0','0']
    assert re.search(r'ICE 111 throw 38 [^\n]*? 0b *$',ice,re.M)
    assert re.search(r'ICE 390 pound 17 .*? 1 0b *$',ice,re.M)
    log('views','GRIEF_OFF','LOOT_OK','NO_DUPLICATE_COST','REPEAT_OK')
    woods=log('forest','FENCES_DISABLED','FIVE_BOSSES')
    assert re.search(r'FOREST 410 .*? 104  ',woods)
    assert re.search(r'FOREST 440 .*? 20.0f   ',woods)
    last=re.search(r'FOREST 810 \w+ \d+ ([\d.]+f).*?(\[I;[^\]]+\])',woods)
    restored=log('restore','CLEARED','CRAFTED','GRIEF_OFF','RAIN_SPEED')
    assert any('RESTORED idle 0 '+last[1] in row and last[2] in row for row in restored.splitlines())
    print('PASS historical client logs: guard death, mobile victory, unloaded UUID, rage, frost, crystal cycle, drop, weather, camp protection, reload and crafting')

    legacy=log('legacy-duel-excerpt','UNLOADED','IRON_WIN')
    uid=re.search(r'BEFORE (\[I;[^\]]+\])',legacy).group(1)
    positions=[legacy.index(mark) for mark in (
        'BEFORE '+uid,'[Server] UNLOADED','AFTER '+uid,'20.0f 22 81',
        '[Server] IRON_WIN','All dimensions are saved')]
    assert positions == sorted(set(positions))
    print('PASS earlier Deerclops run: chunk unload, same entity, iron kit victory and world save')

if "--architecture-log" in sys.argv:
    log = Path(sys.argv[sys.argv.index('--architecture-log') + 1]).read_text(encoding='utf-8')
    markers = (
        'DEERLAB_READY', 'CLEAR_NO_INVASION', 'SNOW_INVASION', 'RAGE',
        'RULE_PROTECTED', 'FIRST_KILL_ADVANCEMENT', 'CRYSTAL_READY', 'CRYSTAL_REVIVED',
        'REVIVED_RELOAD', 'ONE_CRYSTAL_CONSUMED',
    )
    at = [log.index(marker) for marker in markers]
    assert at == sorted(set(at))
    assert 'LAB input use' in log
    print('PASS clear-night control, snow invasion, rage, mobGriefing, advancement, revival and reload')
