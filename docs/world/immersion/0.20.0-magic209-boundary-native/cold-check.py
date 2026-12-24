"""Independent saved actor resources/bolt UUID/ticket readback, no JVM."""
import gzip,hashlib,json,re,sys,uuid,struct,fcntl
from pathlib import Path
D=Path(__file__).resolve().parent;R=D/'warm';w=R/'Boundary209Synthetic'
sys.path.insert(0,'qa-repo/tools/fixtures/far_rift_life')
from collect_saved_population import nbt_lite,read_chunk
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def tree(p):return {str(f.relative_to(p)):sha(f) for f in p.rglob('*') if f.is_file() and f.name!='session.lock'}
def nb(p):return nbt_lite(gzip.decompress(p.read_bytes()))
with (w/'session.lock').open('rb') as lock:
 fcntl.lockf(lock,fcntl.LOCK_SH|fcntl.LOCK_NB)
 t=json.loads((R/'terminal.json').read_bytes());assert t['passed'] and t['exit']==0 and t['dimensions']==4 and t['eof'] and t['source_untouched'] and t['world_after']==tree(w)
 assert sha(R/'native.log')==t['raw_sha']
 raw=(R/'native.log').read_text()
 m=re.search(r'BOUND209_PASS uuid=([\da-f-]+) normal_server_tick=true viewerHP=([\d.]+) noOwner=true noImpact=true secondPaidMP=([\d.]+) wear=(\d+)',raw);assert m
 ids=re.findall(r'BOUND209_BORN ([\da-f-]+) owner=',raw);assert len(ids)==2 and len(set(ids))==2 and m[1]==ids[1]
 caster=nb(w/'playerdata/d131a265-a7ed-4247-b355-e2baeabcdd35.dat');viewer=nb(w/'playerdata/d131a265-a7ed-4247-b355-e2baeabcdd36.dat')
 items={s['id']:s for s in caster['Inventory']};assert set(items)=={'riftstrata:prism_lance','riftstrata:starlight_staff'}
 assert items['riftstrata:prism_lance']['Count']==items['riftstrata:starlight_staff']['Count']==1
 assert items['riftstrata:prism_lance'].get('tag',{}).get('Damage',0)==0 and items['riftstrata:starlight_staff']['tag']['Damage']==int(m[4])==2
 cap=caster['ForgeCaps']['riftstrata:player_progression'];assert abs(cap['currentMana']-float(m[3]))<.0001
 assert viewer['Health']==float(m[2])
 force=w/'data/chunks.dat';assert not force.exists() or not nb(force)['data'].get('Forced',[])
 count=0; found=[]
 for p in (w/'entities').glob('r.*.*.mca'):
  _,rx,rz,_=p.name.split('.');rx,rz=int(rx),int(rz)
  with p.open('rb') as f:header=f.read(4096)
  for i in range(1024):
   if not int.from_bytes(header[4*i:4*i+3],'big'):continue
   c=read_chunk(p.parent,rx*32+i%32,rz*32+i//32);count+=1;assert count<=1000
   for e in c.get('Entities',[]):
    if e.get('UUID') and str(uuid.UUID(bytes=struct.pack('>iiii',*e['UUID']))) in ids:found.append(e['UUID'])
 assert not found
 result={'production':sha(R/'mods/Riftstrata.jar'),'rawSha':t['raw_sha'],'boltUUIDs':ids,'absentSavedEntities':True,'scannedExistingEntityChunks':count,'casterMana':cap,'casterItems':items,'viewerHP':viewer['Health'],'noForced':True}
 (R/'cold-proof.json').write_text(json.dumps(result,indent=2)+'\n');print(json.dumps(result,indent=2))
