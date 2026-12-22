"""Strict comparison of the reviewed recipes with the locked common branch."""
from hashlib import sha256
from pathlib import Path
import json
import subprocess
import sys

ROOT=Path(__file__).resolve().parents[1]
BASE='90a00a8a68f0174a4505ad29a9f6c6bbd0380276b65ebad8bf904292abeffaf7'
RECIPE='src/main/resources/data/riftstrata/recipes/'
SLOTS='frost_sigil slime_crown suspicious_lens sky_lure hostile_flare worm_food bloody_spine mechanical_worm abyssal_conch celestial_sigil rimeblade eyebrella scale_diamond misdirection_focus lunar_ward prism_lance abyssal_focus mana_crystal amethyst_staff starlight_staff rift_wing iris_focus silverlight_arrow armor_piercing_arrow ringing_arrow holy_salt_bottle corrosion_bottle'.split()
EXTRA={'dead_copper','grave_key','home_bone_flute'}
def old(path):return subprocess.check_output(['git','-C',str(ROOT),'show',BASE+':'+path])
def hash(data):return sha256(data).hexdigest()
def same(path):
 now=(ROOT/path).read_bytes()
 assert now==old(path),path
 return now
assert len(SLOTS)==len(set(SLOTS))==27
brewing='src/main/java/dev/riftstrata/progression/MagicBrewing.java'
rows=[]
for i,key in enumerate(SLOTS,1):
 path=RECIPE+key+'.json'; blob=same(path)
 rows.append({'reviewed':f'{i:02d}','id':'riftstrata:'+key,'sha256':hash(blob),'actual':json.loads(blob)})
base_brewing=same(brewing)
for token in (b'FALLEN_STAR.get(), restore.get()',b'AMETHYST_SHARD, regeneration.get()',b'MANA_CRYSTAL.get(), expansion.get()'):
 assert token in base_brewing
base_files=subprocess.check_output(['git','-C',str(ROOT),'ls-tree','--name-only',f'{BASE}:{RECIPE.rstrip(chr(47))}'],text=True).splitlines()
assert {Path(name).stem for name in base_files if name.endswith('.json')}==set(SLOTS)|EXTRA
assert set(SLOTS)|EXTRA <= {p.stem for p in (ROOT/RECIPE).glob('*.json')}
for key in EXTRA:same(RECIPE+key+'.json')
from generate_crafts_1 import CACHE, NAMES, RECIPES
for n,ingredient,output,amount in RECIPES:
 a=json.loads((ROOT/(RECIPE+'crafts_1/blast_'+n+'.json')).read_text())
 assert a['ingredient']=={'item':'riftstrata:'+ingredient}
 assert a['experience']==0 and a['cookingtime']==100
 assert (a['result'] if isinstance(a['result'],dict) else {'item':a['result'],'count':1})=={'item':output,'count':amount}
 if n in {'56','57'}:
  input_recipe=json.loads((ROOT/(RECIPE+ingredient+'.json')).read_text())
  assert {'item':output} in input_recipe['ingredients'] and input_recipe['result']['count']==1
for n in ('58','59'):assert not (ROOT/(RECIPE+'crafts_1/blast_'+n+'.json')).exists()
for _,table,_,_,_ in CACHE:
 assert (ROOT/('src/main/resources/data/riftstrata/loot_tables/'+table.split(':',1)[1]+'.json')).exists(),table
payload={'base_sha':BASE,'unchanged_reviewed_crafting':rows,
 'unchanged_extra_018_json_recipes':sorted(EXTRA),
 'existing_brewing_ids':{'108':'awkward + fallen_star -> mana','109':'awkward + amethyst_shard -> mana_regeneration','110':'awkward + mana_crystal -> mana_expansion'},
 'existing_brewing_source_sha256':hash(base_brewing),
 'existing_brewing_variants_not_counted_as_numbered':{'strength_or_duration':5,'splash':8}}
if '--record' in sys.argv:(ROOT/'docs/crafts/CRAFTS_1_BASELINE.json').write_text(json.dumps(payload,indent=2,ensure_ascii=False)+'\n')
else:assert json.loads((ROOT/'docs/crafts/CRAFTS_1_BASELINE.json').read_text())==payload
subprocess.run([sys.executable,str(ROOT/'tools/generate_crafts_1.py'),'--verify'],check=True)
langs=json.loads((ROOT/'tools/crafts_1_locale.json').read_text())
assert langs['en_us'].keys()==langs['zh_cn'].keys()
for k in NAMES:
 key='item.riftstrata.'+k
 assert all(key in d and key+'.hint' in d for d in langs.values())
print('PASS: 27 reviewed unchanged + 3 retained extra; MagicBrewing preexisting unchanged; 4 native blast routes; 2 excluded automatic weapon routes; 4 real cache table targets; bilingual/asset parity.')
