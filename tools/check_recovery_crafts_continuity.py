#!/usr/bin/env python3
"""Current source continuity for the 117/47 approved matrix, no native claim.

Run on the integrated tree, not a terrain-only branch:
  python -B tools/check_recovery_crafts_continuity.py --root REPO
Use --diagnose to report (not waive) unresolved production-source regressions.
"""
import argparse,collections,csv,gzip,json,re,struct,subprocess,sys
from pathlib import Path
P=argparse.ArgumentParser(description=__doc__)
P.add_argument('--root',type=Path,default=Path(__file__).resolve().parents[1]);P.add_argument('--diagnose',action='store_true');a=P.parse_args()
R=a.root.resolve();D=R/'src/main/resources/data/riftstrata';A=R/'src/main/resources/assets/riftstrata';J=R/'src/main/java';B='114269c2f1169e4def11f18646eb6406b6d50bad89f3a9c2ccd51b6a9fa7619a'
sys.path.insert(0,str(R/'tools/world'));from check_abyss import nbt_lite
def git(*args):return subprocess.check_output(['git','-C',str(R),*args])
def old(p):return git('show',B+':'+p.relative_to(R).as_posix())
def same(p):assert p.read_bytes()==old(p),p
def read(p):return json.loads(p.read_text())
def matrix(name):
 with (R/'docs/crafts'/f'{name}-matrix.csv').open() as f:return list(csv.DictReader(f))
recipes=matrix('recipe');actions=matrix('interaction')
assert [r['number']for r in recipes]==[f'{n:02d}'for n in range(1,118)] and [r['number']for r in actions]==[f'I{n:02d}'for n in range(1,48)]
assert len({r['registered_id']for r in recipes})==117
files={str(p.relative_to(D/'recipes').with_suffix('')):p for p in (D/'recipes').rglob('*.json')}
expected={r['registered_id'].split(':',1)[1]for r in recipes};manual={r['registered_id'].split(':',1)[1]for r in recipes if int(r['number']) in (58,59)or int(r['number'])>=108}
assert expected-set(files)==manual and set(files)-expected=={'dead_copper','grave_key','home_bone_flute'} and len(files)==108
recipe_exact=0;newline_only=[]
for p in files.values():
 prev=old(p);raw=p.read_bytes();orig=git('show','ee8dc2e364cec44b33008d91dbf82bc21a0bf05117535d0cebb4d8b4c2b8c5a5:'+p.relative_to(R).as_posix())
 assert prev==orig,p
 if raw==prev:recipe_exact+=1
 else:
  assert raw.replace(b'\r\n',b'\n')==prev.replace(b'\r\n',b'\n') and json.loads(raw)==json.loads(prev),p
  newline_only.append(p.relative_to(D/'recipes').as_posix())
base_paths=set(git('ls-tree','-r','--name-only',B,'--',str((D/'recipes').relative_to(R))).decode().splitlines())
assert base_paths=={p.relative_to(R).as_posix()for p in files.values()}
byname=collections.defaultdict(list)
for p in J.rglob('*.java'):byname[p.stem].append(p)
impl=set();changed={}
for row in recipes+actions:
 for token in re.split(r'\s*(?:;| or )\s*',row['implementation']):
  if '.json'in token:
   assert (R/token).is_file();continue
  name=token.split('/')[-1].removesuffix('.java')
  assert len(byname[name])==1,(row['number'],token)
  p=byname[name][0];impl.add(p)
  if old(p)!=p.read_bytes():changed.setdefault(p.name,[]).append(row['number'])
same(byname['CraftsMaterials'][0])
main=(J/'dev/riftstrata/Riftstrata.java').read_text()
for c in ('CraftFoods','CraftCollections','ArchaeologyLoot','CraftsMaterials','CraftStonework','StormItems','RedstoneCrafts','CraftSmithing','CovenantItems','ProgressionContent'):
 assert main.count('.'+c+'.register(bus);')==1,c
chart=R/'src/main/resources/coremods/riftstrata_chart_maintenance.js'
marker=b'riftstrataCompassInput:'
assert chart.read_bytes().split(marker,1)[1]==old(chart).split(marker,1)[1] # existing 4 hooks untouched; new survey hooks separate
# Current four cartography-row code edits require native re-test, not silent historical acceptance.
assert set(changed)<={'ChartMaintenance.java','ArchaeologyLoot.java'},changed
craft_sources=0
for row in actions[19:27]+actions[38:43]:
 name=row['registered_id'].split(':')[1]
 for p in (A/'models/item'/f'{name}.json',A/'textures/item'/f'{name}.png'):same(p);craft_sources+=1
 if name.startswith('pattern_'):
  part=name.removeprefix('pattern_')
  for p in (D/'tags/banner_pattern/crafts'/f'{part}.json',A/'textures/entity/banner'/f'crafts_{part}.png',A/'textures/entity/shield'/f'crafts_{part}.png'):same(p);craft_sources+=1
 else:
  p=A/'sounds/records'/f'{name}.ogg';same(p);craft_sources+=1
  sounds=read(A/'sounds.json');assert sounds[name]==json.loads(old(A/'sounds.json'))[name]
# All five native original archaeology reward definitions and record wrappers retained.
for name in ('village','mine','ancient','wreck','ice'):
 p=D/'loot_tables/archaeology'/f'{name}.json';same(p)
 table=read(p);assert table['type']=='minecraft:archaeology'and table['pools'][0]['entries'][0]['functions']==[{'function':'riftstrata:archaeology_reward','site':name}]
record_tables={'crafts/ice_temple_record':'record_snowline','crafts/lost_village_crypt':'record_last_bell','corruption_core':'record_purple_earth','abyss/wreck':'record_sunken_ship','wilderness/star':'record_stars_fall','wilderness/star_compact':'record_stars_fall'}
for table,item in record_tables.items():
 p=D/'loot_tables/chests'/f'{table}.json';t=read(p)
 def pool(po):return any(e.get('name')=='riftstrata:'+item for e in po.get('entries',[]))
 prev=[x for x in json.loads(old(p))['pools']if pool(x)]
 assert len(prev)==1 and prev[0]in t['pools'],p
# Existing source actor loot never removed its old native pool; only additive rebalance here.
retained=0
for p in (D/'loot_tables/entities').glob('*.json'):
 if subprocess.run(['git','-C',str(R),'cat-file','-e',B+':'+p.relative_to(R).as_posix()],capture_output=True).returncode:continue
 before=json.loads(old(p));after=read(p)
 assert all(x in after.get('pools',[])for x in before.get('pools',[])),p
 retained+=1
# Actual packed active native root assets still carry the expected brush/record source.
expected_assets={
 'ancient/expansion_mine_0':('archaeology/mine',),'ancient/expansion_mine_1':('archaeology/mine',),
 'ancient/waystation_living_railway':('archaeology/ancient',),
 'ancient/micro_ice_temple_0':('archaeology/ice','chests/crafts/ice_temple_record'), 'ancient/micro_ice_temple_1':('archaeology/ice','chests/crafts/ice_temple_record'),
 'abyss/trench_living_route':('archaeology/wreck','chests/abyss/wreck'), 'abyss/thermal_living_route':('archaeology/wreck','chests/abyss/wreck'), 'abyss/trench_living_wreck_pocket_route':('archaeology/wreck','chests/abyss/wreck'),
 'abyss/large_wreck_hull':('archaeology/wreck','chests/abyss/large_wreck_captain'),
 'world/corruption/rift_complex_0':('chests/corruption_core',),'world/corruption/rift_complex_1':('chests/corruption_core',),
 'far_rift/sites/starlit_observatory':('chests/wilderness/star',),'far_rift/sites/starlit_observatory_compact':('chests/wilderness/star_compact',),'far_rift/sites/starlit_observatory_screened':('chests/wilderness/star_compact',)}
for asset,required in expected_assets.items():
 n=nbt_lite(gzip.decompress((D/'structures'/f'{asset}.nbt').read_bytes()));bypos={tuple(b['pos']):b for b in n['blocks']}
 for t in required:
  hits=[b for b in bypos.values()if b.get('nbt',{}).get('LootTable')=='riftstrata:'+t]
  assert len(hits)==1,(asset,t,len(hits))
  if t.startswith('archaeology/'):
   b=hits[0];x,y,z=b['pos'];pal=n['palette']
   assert b['nbt']['id']=='minecraft:brushable_block'and pal[b['state']]['Name']in ('minecraft:suspicious_gravel','minecraft:suspicious_sand')
   support={'archaeology/mine':'minecraft:deepslate_bricks','archaeology/ancient':'minecraft:deepslate_tiles','archaeology/ice':'minecraft:blue_ice','archaeology/wreck':'minecraft:dark_oak_planks' if asset=='abyss/large_wreck_hull'else 'minecraft:cobbled_deepslate'}[t]
   assert pal[bypos[x,y-1,z]['state']]['Name']==support,(asset,b,support)
# Production village explicit live source, not the historical compact template.
v=D/'lost_village_production';index=read(v/'integration.json');palette=(v/'palette.txt').read_text().splitlines()
blockids={}
for part in index['parts']:
 i=part['order'];raw=gzip.decompress((v/'parts'/f'{i:03}.bin.gz').read_bytes())
 assert len(raw)==16*16*64*2;blockids[i]=raw
def state(x,y,z):
 if not(0<=x<144 and 0<=y<64 and 0<=z<144):return 'outside'
 raw=blockids[x//16*9+z//16];off=((x%16*16+z%16)*64+y)*2
 return palette[struct.unpack_from('<H',raw,off)[0]].split('[')[0]
holds=[]
crypt=read(D/'loot_tables/chests/reshape/lost_village/crypt_relic.json')
if sum(e.get('name')=='riftstrata:chests/crafts/lost_village_crypt'for p in crypt['pools']for e in p['entries'])!=1:holds.append('I40 active crypt lacks original record wrapper')
ar=index.get('archaeology',[])
if len(ar)!=2:holds.append('I44 production village missing two source brushable records')
else:
 for row in ar:
  x,y,z=row['block'];assert row['table']=='riftstrata:archaeology/village'
  assert state(x,y,z)=='suspicious_gravel' and state(x,y-1,z)=='mossy_cobblestone'
  assert any(state(x+dx,y,z+dz)==state(x+dx,y+1,z+dz)=='air'and state(x+dx,y-1,z+dz)not in ('air','outside','water')for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)))
 assert {tuple(row['block'])for row in ar}=={(70,32,17),(98,32,11)}
 assert len(index['containers'])==16
 writer=(J/'dev/riftstrata/world/lostvillage/LostVillageProductionPiece.java').read_text();late=(J/'dev/riftstrata/world/lostvillage/LostVillageProductionLateFeature.java').read_text()
 assert 'instanceof BrushableBlockEntity be' in writer and 'be.setLootTable(archaeology.table(),seed)' in writer and 'validArchaeologyTag(tag,deposit.table())' in late and 'setLootTable' not in late
ct=(J/'dev/riftstrata/world/longnight/VillageTrailLoot.java').read_text()
filters=read(D/'loot_modifiers/long_night/cartographer_wayfinding.json')['conditions'][0]['terms']
if 'chests/reshape/lost_village/cartographer_cache' not in ct or 'nativeCartographerCache(level,at)' not in ct or sum(t.get('loot_table_id')=='riftstrata:chests/reshape/lost_village/cartographer_cache'for t in filters)!=1:holds.append('Old cartographer cache clue not explicitly recognized at active outer table')
print(json.dumps(dict(scope='current source continuity; archived matrix NATIVE_VERIFIED is historical only, not current Forge acceptance',source=git('rev-parse','HEAD').decode().strip(),baseline=B,recipes=len(recipes),recipeJSONByteIdentical=recipe_exact,recipeNewlineNormalizationOnly=newline_only,existingNonJSON=sorted(manual),interactions=len(actions),implementationClasses=len(impl),changedImplementationRows=changed,recordPatternResourcesByteIdentical=craft_sources,existingEntityTablesPreserved=retained,activeRootAssets=len(expected_assets),productionVillageHolds=holds),indent=2))
if holds and not a.diagnose:raise SystemExit(1)
