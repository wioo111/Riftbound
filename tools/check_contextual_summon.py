
from pathlib import Path
import json
import re
import sys
from zipfile import ZipFile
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
manifest=json.loads(Path(__file__).with_name('contextual_required_keys.json').read_text(encoding='utf8'))
assert set(manifest['expected_locales'])==set(LANGUAGES)
required={key for family in manifest['groups'] for key in family['keys']}
assert len(required)==manifest['required_unique_keys']==169
for family in manifest['groups']:
    assert all((ROOT/path).is_file() for path in family['source']), family['source']
for lang in LANGUAGES:
    missing={key for key in required if not texts[lang].get(key,'').strip()}
    assert not missing, f'{lang}: missing/empty summon keys {sorted(missing)}'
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
sky_keys=set(re.findall(r'"(riftstrata\.lure\.[a-z_]+)"',sky))
sky_keys.update('riftstrata.lure.'+suffix for suffix in re.findall(r'problem="([a-z_]+)"',sky))
assert sky_keys=={'riftstrata.lure.'+suffix for suffix in (
    'overworld','altitude','dusk','peaceful','near','sky','space','ceiling','border','failed'
)}, sky_keys
for lang in LANGUAGES:
    assert sky_keys <= texts[lang].keys(), f'{lang}: missing live SkyLure keys {sky_keys - texts[lang].keys()}'
    assert sky_keys <= expected.keys(), f'{lang}: live SkyLure keys absent from owning generator source'
if len(sys.argv)>1:
    assert len(sys.argv)==2, 'optionally pass the exact production or single installable JAR'
    with ZipFile(sys.argv[1]) as jar:
        for lang in LANGUAGES:
            resource=f'assets/riftstrata/lang/{lang}.json'
            assert jar.namelist().count(resource)==1, f'missing/duplicate {resource}'
            packed=json.loads(jar.read(resource))
            assert packed==texts[lang], f'{resource} differs from tracked translations'
# The native A/B regression proved the vanilla AABB predicate only checks overlap.
# Require containment of all four sides; an exact border contact remains legal.
assert all(term in sky for term in (
    "volume.minX >= border.getMinX()", "volume.maxX <= border.getMaxX()",
    "volume.minZ >= border.getMinZ()", "volume.maxZ <= border.getMaxZ()"))
assert "isWithinBounds(space)" not in sky
ordered(sky,'dimension()','getY()<100','time<11000 || time>=14000','Riftstrata.RAY.get().create','Difficulty.PEACEFUL','instanceof RayPup','canSeeSky(base)','space.maxY','noCollision(space)','fullyInside(w.getWorldBorder(), space)','addFreshEntity(ray)','shrink(1)')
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
for detail_prefix in ('item.riftstrata.sky_lure.conditions_', 'item.riftstrata.hostile_flare.hint_detail_'):
    tail = {k for k in required if k.startswith(detail_prefix)}
    assert len(tail) == 3 and tail <= expected.keys()
    assert all(f'"{key}"' in client for key in tail)
assert all(k in texts[lang] for k in re.findall(r'(?:new Text\(|, )"(\w[^"]+?\.(?:hint|conditions|hint_detail))"',client) for lang in LANGUAGES)
# Tooltip lines are separate vanilla components, never a newline inside one key.
for item, namespace in (("suspicious_lens", "item.riftstrata.suspicious_lens"),
                        ("worm_food", "item.riftstrata.worm_food"),
                        ("frost_sigil", "riftstrata.sigil"),
                        ("bloody_spine", "item.riftstrata.bloody_spine")):
    key = namespace + ".hint_detail"
    route = re.search(rf'Map.entry\("item.riftstrata.{item}", new Text\("([^"]+)", '
                      rf'"{re.escape(key)}", List.of\(([^)]+)\)', client)
    assert route and route[1] == namespace + ".hint", item
    tail = re.findall(r'"([^"]+)"', route[2])
    assert tail == [key + "_2", key + "_3"] and {key, *tail} <= required, item
    for lang in LANGUAGES:
        assert all("\n" not in texts[lang][k] for k in (key, *tail)), (item, lang)
for item, key in (("celestial_sigil","riftstrata.moon.sigil"),
                  ("slime_crown","riftstrata.king_slime.crown")):
    hint, main = key + "_hint", key + "_hint_detail"
    route = re.search(rf'Map.entry\("item.riftstrata.{item}", new Text\("{re.escape(hint)}", '
                      rf'"{re.escape(main)}", List.of\(([^)]+)\)', client)
    tail = re.findall(r'"([^"]+)"',route[1]) if route else []
    assert tail == [main + "_2", main + "_3"] and {main, *tail} <= required, item
print(f'{len(expected)} bilingual copy pairs, placeholder parity, 10 client tooltip routes, and 6 source order/quiet-control guards passed')
