
from pathlib import Path
import re
from locale_source import read_locales, apply_contextual_copy, LANGUAGES
ROOT=Path(__file__).resolve().parent.parent
JAVA=ROOT/'src/main/java/dev/riftstrata'
def raw(path): return (JAVA/path).read_text(encoding='utf8')
def ordered(source,*needles):
 pos=-1
 for token in needles:
  nxt=source.find(token,pos+1)
  if nxt<0: raise AssertionError(token)
  pos=nxt
texts=read_locales(ROOT/'src/main/resources/assets/riftstrata')
for lang in LANGUAGES:
 expected={}
 apply_contextual_copy(expected,lang)
 assert all(texts[lang].get(key)==value for key,value in expected.items()),lang
other={}
apply_contextual_copy(other,'en_us')
args=re.compile(r'%(?:\d+\$)?[sdif]')
expected={}
apply_contextual_copy(expected,'zh_cn')
assert expected.keys()==other.keys()
assert all(args.findall(v)==args.findall(other[k]) for k,v in expected.items())
sky=raw('SkyLure.java')
ordered(sky,'dimension()','getY()<100','time<11000 || time>=14000','Riftstrata.RAY.get().create','Difficulty.PEACEFUL','instanceof RayPup','canSeeSky(base)','space.maxY','noCollision(space)','isWithinBounds(space)','addFreshEntity(ray)','shrink(1)')
assert sky.count('shrink(1)')==1 and sky.count(' time<11000')==1
guard=raw('FrostSigil.java')
ordered(guard,'!=Direction.UP','Difficulty.PEACEFUL','isFaceSturdy','world.isClientSide','dimension()','coldEnoughToSnow','!frozen','BASE_STONE_OVERWORLD','boss == null','noCollision','containsAnyLiquid','world.getEntities','getEntitiesOfClass','addFreshEntity','shrink(1)')
brain=raw('brain/BrainContent.java').split('private static final class Focus')[0]
ordered(brain,'getY()>35','"crimson"))','getFluidState','canSeeSky','Difficulty.PEACEFUL','inflate(48)','brain==null','for(int a=0;a<8','containsAnyLiquid','hasLineOfSight','addFreshEntity','commit(p,stack)','insertionRejected=true')
whale=raw('boss/skywhale/SkyWhaleContent.java')
ordered(whale,'getXRot()>=-30','InteractionHand.MAIN_HAND','siteProblem(level,player,site)==null','hint(player,"look_up")','return;','if (!ENCOUNTER.requestAt')
court=raw('boss/courtlord/CourtLordContent.java')
ordered(court,'BlockPos lamp=canonicalLamp(level,floor)','if (lamp==null) return','hint(p,"range")','hint(p,"clearance")','ENCOUNTER.requestAt')
matriarch=raw('matriarch/MatriarchContent.java')
ordered(matriarch,'e.getHand()!=InteractionHand.MAIN_HAND','if (match(world,e.getPos())!=null)','message(e.getEntity(),world.getDifficulty()','if (nest==null) return','boolean dry=fits','SCHEDULER.requestAt')
client=raw('client/SkyLureTooltip.java')
assert 'Dist.CLIENT' in client and 'Screen.hasShiftDown()' in client
assert client.count('Map.entry(')==10
assert all(k in texts[lang] for k in re.findall(r'(?:new Text\(|, )"(\w[^"]+?\.(?:hint|conditions|hint_detail))"',client) for lang in LANGUAGES)
print(f'{len(expected)} bilingual copy pairs, placeholder parity, 10 client tooltip routes, and 6 source order/quiet-control guards passed')
