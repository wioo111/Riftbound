#!/usr/bin/env python3
"""Source contract and independent finite transition model, not native birth evidence."""
from pathlib import Path
from dataclasses import dataclass
import itertools,json,re
r=Path(__file__).resolve().parents[2]
s=(r/'src/main/java/dev/riftstrata/world/landforms/OrdinaryHostileAdmission.java').read_text()
w=(r/'src/main/java/dev/riftstrata/world/landforms/OrdinaryHostileWeights.java').read_text()
c=(r/'src/main/java/dev/riftstrata/world/underground/CragBurrower.java').read_text()
assert set(re.findall(r't==EntityType\.([A-Z_]+)',s))=={'ZOMBIE','SKELETON','SPIDER','CREEPER'}
for token in ('LIMIT=24,SURFACE_LIMIT=5,UNDERGROUND_LIMIT=19,TTL=20','MobCategory.MONSTER.getDespawnDistance()','MOVE_SQR=64D',
              'actual.size()!=biome.size()', 'row!=biome.get(i)', 'mask|=bit(row.type)',
              'SOURCE.remove(); // even an unrelated', 'SOURCE.get();SOURCE.remove()',
              'source.level().get()!=l', 'source.at()!=l.getGameTime()', 'source.pos().equals(e.getPos())',
              '(source.types()&bit)==0','e.getSpawnType()!=MobSpawnType.NATURAL',
              'e.getResult()!=Event.Result.DEFAULT','!e.getDefaultResult()',
              'getChunkNow(p.getX()>>4,p.getZ()>>4)!=null','registry(ForgeRegistries.Keys.BIOME_MODIFIERS)',
              'registry.get(MODIFIER) instanceof OrdinaryHostileWeights','OrdinaryHostileWeights.targets(biome)',
              'l.getServer().isSameThread()','l.dimension().equals(Level.OVERWORLD)',
              'l.getDifficulty()!=Difficulty.PEACEFUL','GameRules.RULE_DOMOBSPAWNING',
              'ThreadLocal.withInitial(WeakHashMap::new)','WeakReference<ServerLevel>',
              'now>=at&&now-at<TTL','origin.distanceToSqr(player.position())<MOVE_SQR',
              'm.isAlive()&&!m.isPersistenceRequired()&&!m.requiresCustomPersistence()',
              'OrdinaryHostileWeights.ordinary(m.getType())&&m.distanceToSqr(center)<=RADIUS_SQR',
              'l.getEntities(EntityTypeTest.forClass(Mob.class),new AABB(center,center).inflate(RADIUS)',
              'm->ordinaryOccupant(m,center),found,LIMIT','player instanceof FakePlayer||player.isSpectator()||!player.isAlive()',
              'player.distanceToSqr(p.getX()+.5,p.getY(),p.getZ()+.5)>RADIUS_SQR',
              'if(s.full(candidateLayer)){e.setResult(Event.Result.DENY);return;}','for(var s:budgets)s.reserve(candidateLayer)',
              'StackWalker.Option.RETAIN_CLASS_REFERENCE','stream.limit(32)','frame.getDeclaringClass()!=EventBus.class',
              'frame.getMethodType().equals(expected.type())','nativePath(MEMBER_PATH)','nativePath(PLACEMENT_PATH)',
              'MethodType.methodType(boolean.class,Event.class,IEventBusInvokeDispatcher.class)',
              'MethodType.methodType(boolean.class,Event.class)','!matches(frame,DISPATCH)||!it.hasNext()||!matches(it.next(),POST)',
              'for(var wanted:expected)if(!it.hasNext()||!matches(it.next(),wanted))return false;',
              'BlockPos.MutableBlockPos.class,double.class','SpawnPlacements.class,MethodType.methodType',
              'source.liveRows()','exactTypes(live,biome.value().getMobSettings().getMobs(MobCategory.MONSTER).unwrap())',
              'getChunkNow(x>>4,z>>4)','!chunk.hasPrimedHeightmap(FLOOR)','chunk.getHeight(FLOOR,x&15,z&15)+1',
              'p.getY()>=top-2?Layer.SURFACE:Layer.UNDERGROUND','Heightmap.Types.MOTION_BLOCKING_NO_LEAVES',
              'found.size()<LIMIT&&standardOverworld(l)','layer(l,mob.blockPosition())','case UNKNOWN -> fresh.layersKnown=false',
              'generator.getClass()!=NoiseBasedChunkGenerator.class','settings.is(NoiseGeneratorSettings.OVERWORLD)',
              'settings.is(NoiseGeneratorSettings.LARGE_BIOMES)','settings.is(NoiseGeneratorSettings.AMPLIFIED)',
              'count>=LIMIT||layersKnown','layer==Layer.SURFACE&&surface>=SURFACE_LIMIT',
              'layer==Layer.UNDERGROUND&&underground>=UNDERGROUND_LIMIT','if(layer==Layer.UNKNOWN)layersKnown=false',
              'STOCK.get().remove(p)','SOURCE.remove();STOCK.remove()'):
    assert token in s,token
assert s.count('setResult(')==1 and 'Result.ALLOW' not in s
assert s.index('if(s.full(candidateLayer))')<s.index('for(var s:budgets)s.reserve(candidateLayer)')
assert s.index('!chunk.hasPrimedHeightmap(FLOOR)')<s.index('chunk.getHeight(FLOOR,x&15,z&15)+1')
assert s.index('nativePath(PLACEMENT_PATH)')<s.index('exactTypes(source.liveRows()')<s.index('stock(l,player,l.getGameTime())')
for forbidden in ('ServerTickEvent','LevelTickEvent','getAllEntities(','getChunk(','setBlock(','discard(','kill(','addFreshEntity','setPersistenceRequired','finalizeSpawn','SavedData','CompoundTag','nextInt(','getRandom('):
    assert forbidden not in s,forbidden
assert '3L*weight+5' in w and 'row.minCount,row.maxCount' in w
assert 'CragBurrower.ordinaryCaveBiome(biome)' in w and 'noneMatch(row->row.type==crag)' in w and 'SpawnerData(crag,24,1,1)' in w
assert 'biome.is(ORDINARY_CAVE)&&!biome.is(Biomes.DEEP_DARK)&&!biome.is(CORRUPTION)' in c
assert 'reason!=MobSpawnType.NATURAL||!level.getLevel().dimension().equals(Level.OVERWORLD)' in c
assert '!OrdinaryHostileAdmission.enabled(level.getLevel())' in c
assert 'pos.getY() > 35' in c and 'level.canSeeSky(pos)' in c and 'hasRockFace(level, pos)' in c
assert 'return Monster.checkMonsterSpawnRules(type, level, reason, pos, random);' in c
assert 'level.hasChunkAt(side)' in c and 'state.isFaceSturdy(level, side, facing.getOpposite())' in c
p=r/'src/main/resources/data/riftstrata/tags/worldgen/biome/ordinary_cave_ecology.json'
tag=json.loads(p.read_text());assert tag=={'replace':False,'values':['#riftstrata:long_night_wraith_surface','minecraft:dark_forest','minecraft:swamp','minecraft:snowy_plains','minecraft:taiga','minecraft:dripstone_caves','minecraft:lush_caves']}
assert json.loads((r/'tools/fixtures/reshape_ecology/control_datapack/data/riftstrata/forge/biome_modifier/ordinary_hostile_weights.json').read_text())=={'type':'forge:none'}

# Distinct row reference, not matching textual fields; ordinal identity checks
# are tested with all small orderings and an equal-looking independent override.
@dataclass(eq=False,frozen=True)
class Row:
    kind:int
rows=[Row(1),Row(2),Row(4),Row(8),Row(0)]
def mask(actual,native):
    if len(actual)!=len(native) or any(x is not y for x,y in zip(actual,native)):return 0
    return sum({x.kind for x in actual if x.kind})
assert mask(rows,rows)==15
assert mask([Row(x.kind) for x in rows],rows)==0
checks=0
for permutation in itertools.permutations(rows):
    assert mask(permutation,rows)==(15 if all(x is y for x,y in zip(permutation,rows)) else 0)
    checks+=1
for i in range(len(rows)):
    assert mask(rows[:i]+[Row(rows[i].kind)]+rows[i+1:],rows)==0
    assert mask(rows[:i]+rows[i+1:],rows)==0
    checks+=2
assert mask(rows+[Row(0)],rows)==0
checks+=1

# One-shot witness consumption; exact proof + NATURAL + native DEFAULT success
# + exact registered modifier are required even in a saturated local sample.
@dataclass
class Proof:
    level:int=1
    tick:int=10
    pos:tuple=(2,-33,4)
    types:int=15

def admit(proof,kind,reason,default,state,level,tick,pos,active,loaded,same_thread,eligible,counts,native_path=True,live_identity=True):
    old=proof[0];proof[0]=None
    valid=old is not None and kind in (1,2,4,8) and bool(old.types&kind) and reason=='NATURAL' and default and state=='DEFAULT' and old.level==level and old.tick==tick and old.pos==pos and active and loaded and same_thread and eligible and native_path and live_identity
    if not valid:return 'DEFAULT',counts
    if any(n>=24 for n in counts):return 'DENY',counts
    return 'DEFAULT',[n+1 for n in counts]
# Actual pinned Forge enum constant roster (15 special reasons, not just 12 examples).
reasons=('NATURAL','CHUNK_GENERATION','SPAWNER','STRUCTURE','BREEDING','MOB_SUMMONED','JOCKEY','EVENT','CONVERSION','REINFORCEMENT','TRIGGERED','BUCKET','SPAWN_EGG','COMMAND','DISPENSER','PATROL')
for kind,reason,default,state,level,tick,pos,active,loaded,same_thread,eligible in itertools.product((0,1,2,4,8,16),reasons,(False,True),('DEFAULT','ALLOW','DENY'),(1,2),(10,11),((2,-33,4),(3,-33,4)),(False,True),(False,True),(False,True),(False,True)):
    p=[Proof()];args=(kind,reason,default,state,level,tick,pos,active,loaded,same_thread,eligible,[24])
    result,counts=admit(p,*args);expected=(kind in (1,2,4,8) and reason=='NATURAL' and default and state=='DEFAULT' and level==1 and tick==10 and pos==(2,-33,4) and active and loaded and same_thread and eligible)
    assert (result=='DENY')==expected and counts==[24] and p[0] is None
    assert admit(p,*args)[0]=='DEFAULT' # never reuse stale proof, including denied candidates
    checks+=2
for a,b in itertools.product(range(26),repeat=2):
    p=[Proof()];state,counts=admit(p,1,'NATURAL',True,'DEFAULT',1,10,(2,-33,4),True,True,True,True,[a,b])
    if max(a,b)>=24:assert state=='DENY' and counts==[a,b] # no partial overlapping reservation
    else:assert state=='DEFAULT' and counts==[a+1,b+1]
    checks+=1
p=[Proof(types=2)];assert admit(p,1,'NATURAL',True,'DEFAULT',1,10,(2,-33,4),True,True,True,True,[24])[0]=='DEFAULT';checks+=1
# The closest factory frame must be the exact adjacent native path. Outer
# legitimate frames cannot lend proof through arbitrary nested callbacks.
dispatch=('EventBus','postEventDispatcherDescriptor');post=('EventBus','postEventDescriptor')
forge=('Forge','getPotentialSpawnsDescriptor');mobs=('Native','mobsAtDescriptor');member=('Native','canSpawnMobAtDescriptor');valid=('Native','validPositionDescriptor');draw=('Native','weightedDrawDescriptor')
member_path=[dispatch,post,forge,mobs,member,valid]
placement_forge=('Forge','placementDescriptor');placement=('SpawnPlacement','rulesDescriptor')
placement_path=[dispatch,post,placement_forge,placement,valid]
def path(frames,expected):
    frames=frames[:32]
    for i,f in enumerate(frames):
        if f[0]=='EventBus':return frames[i:i+len(expected)]==expected
    return False
for expected in (member_path,placement_path):
    assert path([('Listener','call')]*5+expected,expected)
    assert path([('Listener','call')]*(32-len(expected))+expected,expected)
    assert not path([('Listener','call')]*(33-len(expected))+expected,expected)
    assert not path([('EventBus','unknownDescriptor')]+expected,expected)
    assert not path(expected[:2]+[('Other','callback')]+expected[2:],expected)
    assert not path(expected[:-1],expected)
    assert not path([('Other','x')]+list(reversed(expected)),expected)
    # The concrete third-party direct nested EventBus.post: there is no
    # extra ForgeFactory frame, only two post frames and an outer listener.
    assert not path([dispatch,post,('ThirdParty','listener')]+expected,expected)
    assert not path([dispatch,('ThirdParty','customDispatcher')]+expected,expected)
    checks+=9
assert not path([dispatch,post,forge,mobs,draw,valid],member_path);checks+=1
for path_ok,live_ok in itertools.product((False,True),repeat=2):
    p=[Proof()];state,_=admit(p,1,'NATURAL',True,'DEFAULT',1,10,(2,-33,4),True,True,True,True,[24],path_ok,live_ok)
    assert (state=='DENY')==(path_ok and live_ok) and p[0] is None
    checks+=1
# Live list late changes invalidate the previous reference match. A second
# genuine native source would have to re-establish the witness.
live=list(rows);assert mask(live,rows)==15;live[0]=Row(1);assert mask(live,rows)==0
live=list(rows);live.append(Row(0));assert mask(live,rows)==0
live=list(rows);live.reverse();assert mask(live,rows)==0
checks+=3
# The same loaded current-position classification as Level.getHeight; no
# prime when absent and no fabricated height for out-of-bounds coordinates.
for x,z,first,delta,loaded,primed in itertools.product((-30_000_001,-30_000_000,-1,0,29_999_999,30_000_000),(-30_000_001,-30_000_000,-1,0,29_999_999,30_000_000),(-64,0,65,321),range(-4,4),(False,True),(False,True)):
    y=first+delta;expected='unknown' if not loaded or not primed or not(-30_000_000<=x<30_000_000 and -30_000_000<=z<30_000_000) else ('surface' if y>=first-2 else 'underground')
    got='unknown' if not loaded or not primed or not(-30_000_000<=x<30_000_000 and -30_000_000<=z<30_000_000) else ('surface' if y>=(first-1)+1-2 else 'underground')
    assert got==expected
    checks+=1

def full(stock,layer):
    count,surface,underground,known=stock
    return count>=24 or known and ((layer=='surface' and surface>=5) or (layer=='underground' and underground>=19))
def reserve(stock,layer):
    count,surface,underground,known=stock
    count+=1
    if layer=='unknown':known=False
    elif known:
        if layer=='surface':surface+=1
        else:underground+=1
    return count,surface,underground,known
for surface,underground,known,layer in itertools.product(range(26),range(26),(False,True),('surface','underground','unknown')):
    a=(surface+underground,surface,underground,known)
    expected=(surface+underground>=24 or known and (layer=='surface' and surface>=5 or layer=='underground' and underground>=19))
    assert full(a,layer)==expected
    if not expected:
        after=reserve(a,layer);assert after[0]==a[0]+1
        if layer=='unknown':assert not after[3]
        elif known:assert after[1]+after[2]==after[0] and (after[1]<=5 if layer=='surface' else after[2]<=19)
    # Overlap never partially reserves one player when another is saturated.
    b=(5,5,0,True);before=(a,b)
    after=before if any(full(q,layer) for q in before) else tuple(reserve(q,layer) for q in before)
    if layer=='surface':assert after==before
    checks+=2
# All source cells remain native below the world / on a protected dark path;
# expiry is strict 20 ticks, movement 8 blocks triggers a new loaded snapshot.
for level,delta,move in itertools.product((False,True),range(-1,23),(0,63.999,64,65)):
    now=10+delta;expected=level and 0<=delta<20 and move<64
    observed=level and now>=10 and now-10<20 and move<64
    assert observed==expected;checks+=1
# Ordinary extension preserves the old corruption branch and never changes
# special sources or opens the deep dark, daylight surface, high Y/rockless.
for reason,corruption,ordinary,deepdark,world,loaded,low,sky,rock,native,enabled in itertools.product(('NATURAL','CHUNK_GENERATION','STRUCTURE','SPAWNER'),*( (False,True),)*10):
    old=native and (reason not in ('NATURAL','CHUNK_GENERATION') or (low and corruption and not sky and rock))
    new=native and (reason not in ('NATURAL','CHUNK_GENERATION') or (low and (reason!='NATURAL' or loaded) and not sky and rock and (corruption or (reason=='NATURAL' and world and ordinary and not deepdark and enabled))))
    if reason not in ('NATURAL','CHUNK_GENERATION') or corruption and (reason!='NATURAL' or loaded):assert new==old
    if new and not old:assert reason=='NATURAL' and not corruption and ordinary and not deepdark and world and loaded and low and not sky and rock and native and enabled
    checks+=1
print(f'PASS {checks} source/model cases; actual native density, compatibility and performance not measured')
