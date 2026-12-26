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
for token in ('LIMIT=24,TTL=20','MobCategory.MONSTER.getDespawnDistance()','MOVE_SQR=64D',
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
              'if(s.count>=LIMIT){e.setResult(Event.Result.DENY);return;}','for(var s:budgets)s.count++',
              'STOCK.get().remove(p)','SOURCE.remove();STOCK.remove()'):
    assert token in s,token
assert s.count('setResult(')==1 and 'Result.ALLOW' not in s
assert s.index('if(s.count>=LIMIT)')<s.index('for(var s:budgets)s.count++')
for forbidden in ('ServerTickEvent','LevelTickEvent','getAllEntities(','getChunk(','setBlock(','discard(','kill(','addFreshEntity','setPersistenceRequired','finalizeSpawn','SavedData','CompoundTag','nextInt(','getRandom('):
    assert forbidden not in s,forbidden
assert '3L*weight+5' in w and 'row.minCount,row.maxCount' in w
assert 'CragBurrower.ordinaryCaveBiome(biome)' in w and 'noneMatch(row->row.type==crag)' in w and 'SpawnerData(crag,24,1,1)' in w
assert 'biome.is(ORDINARY_CAVE)&&!biome.is(Biomes.DEEP_DARK)&&!biome.is(CORRUPTION)' in c
assert 'reason!=MobSpawnType.NATURAL||!level.getLevel().dimension().equals(Level.OVERWORLD)' in c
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

def admit(proof,kind,reason,default,state,level,tick,pos,active,loaded,same_thread,eligible,counts):
    old=proof[0];proof[0]=None
    valid=old is not None and kind in (1,2,4,8) and bool(old.types&kind) and reason=='NATURAL' and default and state=='DEFAULT' and old.level==level and old.tick==tick and old.pos==pos and active and loaded and same_thread and eligible
    if not valid:return 'DEFAULT',counts
    if any(n>=24 for n in counts):return 'DENY',counts
    return 'DEFAULT',[n+1 for n in counts]
reasons=('NATURAL','CHUNK_GENERATION','SPAWNER','COMMAND','EVENT','REINFORCEMENT','CONVERSION','BREEDING','SPAWN_EGG','STRUCTURE','PATROL','JOCKEY','TRIGGERED')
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
# All source cells remain native below the world / on a protected dark path;
# expiry is strict 20 ticks, movement 8 blocks triggers a new loaded snapshot.
for level,delta,move in itertools.product((False,True),range(-1,23),(0,63.999,64,65)):
    now=10+delta;expected=level and 0<=delta<20 and move<64
    observed=level and now>=10 and now-10<20 and move<64
    assert observed==expected;checks+=1
# Ordinary extension preserves the old corruption branch and never changes
# special sources or opens the deep dark, daylight surface, high Y/rockless.
for reason,corruption,ordinary,deepdark,world,loaded,low,sky,rock,native in itertools.product(('NATURAL','CHUNK_GENERATION','STRUCTURE','SPAWNER'),*( (False,True),)*9):
    old=native and (reason not in ('NATURAL','CHUNK_GENERATION') or (low and corruption and not sky and rock))
    new=native and (reason not in ('NATURAL','CHUNK_GENERATION') or (low and (reason!='NATURAL' or loaded) and not sky and rock and (corruption or (reason=='NATURAL' and world and ordinary and not deepdark))))
    if reason not in ('NATURAL','CHUNK_GENERATION') or corruption and (reason!='NATURAL' or loaded):assert new==old
    if new and not old:assert reason=='NATURAL' and not corruption and ordinary and not deepdark and world and loaded and low and not sky and rock and native
    checks+=1
print(f'PASS {checks} source/model cases; actual native density, compatibility and performance not measured')
