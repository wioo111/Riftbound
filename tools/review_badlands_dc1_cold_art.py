#!/usr/bin/env python3
"""Independent stopped Anvil review of the exact dc1 author grid.
No world modification, Java invocation, client, or survival inference.
"""
import argparse,collections,gzip,hashlib,json,subprocess,sys,zipfile
from pathlib import Path
import numpy as np
p=argparse.ArgumentParser()
for k in ('repo','qa','native-dir','out'):p.add_argument('--'+k,type=Path,required=True)
p.add_argument('--mode',choices=('physical','cold'),default='physical')
a=p.parse_args()
D=a.native_dir.resolve();P=D/('first-fixed-seed-'+a.mode);W=(P/'RecoveryBadlandsSynthetic').resolve()
O=a.out.resolve();assert not O.is_relative_to(W)
sys.path.insert(0,str(a.qa/'tools/fixtures/far_rift_life'))
from collect_saved_population import read_chunk,palette
def sha(b):return hashlib.sha256(b).hexdigest()
def filehash(f):
 h=hashlib.sha256()
 with f.open('rb')as s:
  for b in iter(lambda:s.read(1024*1024),b''):h.update(b)
 return h.hexdigest()
def snap():return {f.relative_to(W).as_posix():filehash(f)for f in sorted(W.rglob('*'))if f.is_file()and f.name!='session.lock'}
R=P/'receipt.json';C=P/'closed-anvil-readback.json';A=D/'first-fixed-seed-authored-world.json'
pins={'physical':('e1e94c521ba83ef5d598f10095163e93b9d06676743715f60f026e53cd06af14','93efc79137438e513d9c26f0a6621d10702af232d413933472396e36cb8bc807'),'cold':('eeca0161006719d541c59b939ec7385103d765a7153b4f24c5a069aa92599036','1c1b21359184b6ee3def9f6277c1ef40b9e5f55b9f71a37e4fb49644a47349e6')}
assert (filehash(R),filehash(C))==pins[a.mode]
r=json.loads(R.read_text());cold=json.loads(C.read_text());author=json.loads(A.read_text())
assert r['clean']and r['passed']and cold['passed']and cold['priorNativePassed'] and r['mode']==a.mode
if a.mode=='cold':assert r['priorSHA']==pins['physical'][0] and r['donorUnchanged']
assert r['root']==[-558,436]and r['pieceCount']==128 and len(r['footprint'])==197
assert r['bind']['source']=='dc1fc78d32bba87d36fcfaa9d1c6895abc05c5ebb7a9a32fe60aef92c9ae16eb'
assert all(not v for v in r['forces'].values())and r['javaExit']==0 and r['eof']
J=D/'private-complete.jar';assert filehash(J)==r['bind']['production']
before=snap();assert before==r['worldFiles']
art='art/world/badlands/'
def git(rev,name):return subprocess.check_output(['git','-C',str(a.repo),'show',rev+':'+art+name])
raw=git(r['bind']['source'],'grid.bin');pal=git(r['bind']['source'],'palette.txt').decode().splitlines()
assert sha(raw)==author['gridSHA']=='9df1b75c760c0230e0cf49adecbafa8ca65c0795e1e2aad3e23c9c4be8e4a568'
V=np.frombuffer(raw,'<u2').reshape(224,224,112)
oldraw=git('533b9dd9','grid.bin');oldpal=git('533b9dd9','palette.txt').decode().splitlines()
old=np.frombuffer(oldraw,'<u2').reshape(224,224,112)
assert oldpal==pal[:len(oldpal)]
source_manifest='data/riftstrata/badlands_production/source-manifest.json'
with zipfile.ZipFile(J)as z:
 m=json.loads(z.read(source_manifest));assert m['gridSHA']==sha(raw)
 mask=z.read('data/riftstrata/badlands_production/column-mask.bin.gz')
 assert sha(mask)=='6278f0d82ecb754c870d23b1285685ae4a9412df1bf8c9928b34480a9abff43c' and sha(gzip.decompress(mask))==m['columnMaskSHA']==author['columnMaskSHA']
origin=(-9040,36,6864);chunks={}
def world(q):return tuple(a+b for a,b in zip(q,origin))
def getchunk(q):
 if q not in chunks:
  f=W/'region'/f'r.{q[0]//32}.{q[1]//32}.mca';assert not f.is_symlink()
  c=read_chunk(W/'region',*q);assert c['Status']=='minecraft:full' and (c['xPos'],c['zPos'])==q
  chunks[q]=({k['Y']:k for k in c['sections']},c)
 return chunks[q]
def state(l):
 x,y,z=world(l);s=getchunk((x//16,z//16))[0][y//16]
 return palette(s['block_states'],(y%16)*256+(z%16)*16+x%16,4)
def src(q):x,y,z=q;return pal[V[x,z,y]]
def compare(q,e):
 v=state(q);b,_,props=e.partition(':');exp=dict(x.split('=')for x in props.split(',')if x)
 ok=(v['Name'] in ('minecraft:air','minecraft:cave_air','minecraft:void_air') if b=='air'
     else v['Name']=='minecraft:'+b and all(v.get('Properties',{}).get(k)==x for k,x in exp.items()))
 return {'local':q,'world':world(q),'expected':e,'actual':v,'matches':ok}
mechanisms=[compare(q,e)for q,e in author['mechanisms']]
assert len(mechanisms)==712 and all(x['matches']for x in mechanisms)
mechanism_counts=collections.Counter(x['expected'].split(':')[0]for x in mechanisms)
route_rows={};route_summary=[]
for name,groups in list(author['routes'].items())+[('sourceEntry',[author['sourceEntry']])]:
 seen=set();visit=0;levels=set()
 for g in groups:
  for dr in ('forward','reverse'):
   for x,y,z in g[dr]:
    visit+=1;levels.add(y)
    for h in (y,y+1,y+2):
     q=(x,h,z);seen.add(q)
     if q not in route_rows:route_rows[q]=compare(q,src(q))
 route_summary.append(dict(group=name,segments=len(groups),forwardReverseCenters=visit,distinctY=len(levels),uniqueRows=len(seen),mismatchCount=sum(not route_rows[q]['matches']for q in seen)))
assert all(x['mismatchCount']==0 for x in route_summary)
cache=[]
for c in author['all26Loot']:
 q=tuple(c['block']);x,y,z=world(q);cc=getchunk((x//16,z//16))[1]
 be=[b for b in cc.get('block_entities',[])if(b['x'],b['y'],b['z'])==(x,y,z)]
 actual=state(q);lid=state((q[0],q[1]+1,q[2]))
 assert len(be)==1 and actual['Name']=='minecraft:chest' and be[0]['id']=='minecraft:chest'and be[0]['LootTable']==c['table']and lid['Name']=='minecraft:air'
 cache.append(dict(local=q,world=(x,y,z),table=c['table'],actual=actual,blockEntityID=be[0]['id'],tableSeed=be[0].get('LootTableSeed'),lid=lid))
assert len(cache)==26
changed=[]
for x,z,y in np.argwhere(old!=V):
 q=(int(x),int(y),int(z));row=compare(q,src(q));row['beforeSource']=oldpal[old[x,z,y]];changed.append(row)
assert len(changed)==101 and all(x['matches']for x in changed)
faces=[]
for x,z in ((162,72),(164,72),(166,72),(169,69),(171,69),(173,69)):
 q=(x,40,z);foot=(x,39,74 if z==72 else 70)
 expected=[q,foot,(foot[0],40,foot[2]),(foot[0],41,foot[2]),(x,38,z+1),(x,38,z+2)]
 rows=[compare(r,src(r))for r in expected];assert all(r['matches']for r in rows)
 assert rows[0]['actual']['Properties']=={'lit':'true','facing':'south'}
 faces.append(dict(furnace=q,stand=foot,cells=rows))
for q in map(tuple,r['footprint']):getchunk(q)
root=getchunk(tuple(r['root']))[1];key='riftstrata:wild_badlands_settlement'
start=root['structures']['starts'][key];assert len(start['Children'])==128 and start['id']==key
assert snap()==before
body=dict(mechanisms=mechanisms,routeRows=list(route_rows.values()),caches=cache,changedSince533=changed,smelterFaces=faces)
data=(json.dumps(body,sort_keys=True,separators=(',',':'))+'\n').encode()
gz=gzip.compress(data,mtime=0)
summary=dict(scope='Exact unchanged stopped physical world, specified source state properties and native saved metadata; no client or player movement.',
  source=r['bind']['source'],gridSHA=sha(raw),production=r['bind']['production'],root=r['root'],origin=origin,seed=r['bind']['seed'],pieceDigest=r['digest'],actualSavedPieces=128,actualFull=len(r['footprint']),physicalReceiptSHA=filehash(R),priorColdReadbackSHA=filehash(C),authoredReceiptSHA=filehash(A),worldUnchanged=True,
  nativeSourceWitnesses=r['witnessAudit'],sourceMechanisms=len(mechanisms),mechanismCounts=dict(sorted(mechanism_counts.items())),mechanismMismatchCount=0,
  authoredRouteGroups=route_summary,routeUniqueSupportFeetHeadRows=len(route_rows),routeMismatchCount=0,cachesNativeUnopenedWithClearLid=26,changedSourceCellsSince533=101,changedMismatchCount=0,smelterFaces=6,rawEvidenceSHA=sha(gz),
  notCovered='Later 5e3ff4df and 18bae636 art source grids, real redstone state changes, player path execution, client lighting/visual recognition')
if a.mode=='cold':summary.update(scope='Exact reopened-and-cleanly-stopped cold clone, specified source state properties and saved native metadata; no client or player movement.',physicalReceiptSHA=pins['physical'][0],nativeColdReceiptSHA=filehash(R))
O.mkdir(parents=True,exist_ok=True);assert not(O/'actual-cold-art-rows.json.gz').exists()and not(O/'actual-cold-art-summary.json').exists()
(O/'actual-cold-art-rows.json.gz').write_bytes(gz)
(O/'actual-cold-art-summary.json').write_text(json.dumps(summary,indent=2)+'\n')
print(json.dumps(summary,indent=2))
