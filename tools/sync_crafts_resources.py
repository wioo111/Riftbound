"""Merge reviewed craft-owned locale fragments without overwriting unrelated keys."""
from pathlib import Path
import json
TOOLS=Path(__file__).resolve().parent
LANG=TOOLS.parent/'src/main/resources/assets/riftstrata/lang'
# Add each actual independent fragment only when that feature integrates.
FRAGMENTS=['crafts_1_locale.json','crafts_2_locales.json','crafts_stonework_lang.json','crafts_4_locales.json','crafts_9_locales.json','crafts_7_locale.json','wayfinding_crystal_locale.json']
def read(path):
 def pairs(items):
  out={}
  for k,v in items:
   if k in out: raise ValueError(f'duplicate {k}: {path}')
   out[k]=v
  return out
 return json.loads(path.read_text(encoding='utf-8'),object_pairs_hook=pairs)
locales={k:read(LANG/(k+'.json')) for k in ('zh_cn','en_us')}
by={}
for file in FRAGMENTS+['art/crafts5','tools/crafts_6']:
 source=({code:read(TOOLS.parent/file/(code+'.json')) for code in locales} if file in ('art/crafts5','tools/crafts_6') else read(TOOLS/file))
 assert source['zh_cn'].keys()==source['en_us'].keys(),file
 for key in source['zh_cn']:
  if key in by:raise ValueError(f'{key} shared by {by[key]} and {file}')
  by[key]=file
  for code in locales:
   val=source[code][key]
   assert isinstance(val,str) and val.strip(),key
   if key in locales[code] and locales[code][key]!=val:
    raise ValueError(f'{file} would overwrite {code}:{key}')
   locales[code][key]=val
assert locales['zh_cn'].keys()==locales['en_us'].keys()
for code,table in locales.items():
 (LANG/(code+'.json')).write_text(json.dumps(table,ensure_ascii=False,indent=2)+'\n',encoding='utf8')
print('Crafts locale keys',len(by),'total',len(locales['zh_cn']))

# Each added record has one original, streaming Ogg. Preserve old sound events.
sound_path=LANG.parent/'sounds.json'
sound=read(sound_path)
for key,val in read(TOOLS/'crafts_9_sounds.json').items():
 if key in sound and sound[key]!=val: raise ValueError(f'sound conflict: {key}')
 sound[key]=val
sound_path.write_text(json.dumps(sound,ensure_ascii=False,indent=2)+'\n',encoding='utf8')
