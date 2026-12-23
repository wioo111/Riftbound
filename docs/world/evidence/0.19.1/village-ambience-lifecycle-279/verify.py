"""Read-only independent proof validation; no Java or live world required."""
from pathlib import Path
from hashlib import sha256
from gzip import decompress
import json,re,struct,sys
p=Path(__file__).resolve().parent
repo=Path(sys.argv[1]).resolve();sys.path.insert(0,str(repo/'tools'))
from crafts_stonework_veins import read_nbt
truth={}
targets=[('baseline','warm',{}),('fixed','warm',{'bellDay':4,'boardsDay':2}),('fixed','cold',{'bellDay':4,'boardsDay':4})]
for folder,phase,want in targets:
 d=p/folder
 meta=json.loads((d/(phase+'-clean.json')).read_text())
 log=(d/(phase+'-native-console.log')).read_bytes(); t=log.decode()
 c=decompress((d/(phase+'-classload.log.gz')).read_bytes())
 assert meta['EOF'] and meta['exit']==0 and meta['server_common_loaded'] and not meta['client_renderer_loaded']
 assert sha256(log).hexdigest()==meta['log_SHA256'] and sha256(c).hexdigest()==meta['classlog_SHA256']
 assert b'dev.riftstrata.encounter.BloodNightAmbience source:' in c and b'dev.riftstrata.client.BloodNightSky' not in c
 assert 'All dimensions are saved' in t and 'AMBIENCE_LIFECYCLE_PASS '+phase in t
 assert all(x in t for x in ('seed=2029','sky=true','sky=false','x=748, y=144, z=241','x=766, y=151, z=233'))
 def capture(label):
  matches=[s for s in t.splitlines() if s.startswith('AMBIENCE_LIFECYCLE_CASE '+label+' ')]
  assert len(matches)==1,(label,matches)
  return matches[0]
 if phase=='warm':
  assert 'lost connection: Disconnected' in t and 'left the game' in t
  assert len(re.findall(r'\[embedded\] logged in with entity id \d+',t))==2
  assert capture('actual Nether quiet').endswith('[]') and 'minecraft:the_nether' in capture('actual Nether quiet')
  assert capture('actual Overworld return no same-day replay').endswith('[]')
  assert 'event=riftstrata:blood_ambience.empty_bell, x=764.5, y=153.5, z=245.5' in capture('outdoor bell first')
  assert 'event=riftstrata:blood_ambience.old_boards, x=759.5, y=145.5, z=246.5' in capture('enter genuinely roofed other source')
  assert 'event=riftstrata:blood_ambience.empty_bell' in capture('next natural eligible day same-source positive')
  same=capture('new native connection on same-day')
  assert (same.endswith('[]') if folder=='fixed' else 'event=riftstrata:blood_ambience.empty_bell' in same)
 else:
  assert capture('cold same-day same UUID').endswith('[]')
  assert 'event=riftstrata:blood_ambience.old_boards, x=759.5, y=145.5, z=246.5' in capture('cold other source unconsumed')
 raw=(d/(f'synthetic-player-{phase}.dat')).read_bytes()
 _,n=read_nbt(decompress(raw))
 forge=n.get(b'ForgeData',(0,{}))[1]
 persisted=forge.get(b'PlayerPersisted',(0,{}))[1].get(b'riftstrataLongNightAmbience',(0,{}))[1]
 actual={k.decode():struct.unpack('>q',v)[0] for k,(tag,v) in persisted.items() if tag==4}
 assert actual==want
 truth[f'{folder}-{phase}']={'log_SHA256':meta['log_SHA256'],'classlog_SHA256':meta['classlog_SHA256'],'NBT_SHA256':sha256(raw).hexdigest(),'source_days':actual}
print(json.dumps({'tested':truth,'no_live_process':True},ensure_ascii=False,indent=2))
