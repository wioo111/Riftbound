"""Bind a genuine current native village cold donor; read only, no force or placement.
Requires a root/QA-issued clean physical receipt with exact world tree and source/package.
"""
import argparse,contextlib,fcntl,gzip,hashlib,json,re,sys,uuid
from pathlib import Path
from run import SOURCE,sha,put
D=Path(__file__).resolve().parent;sys.path.insert(0,str(D.parent/'far_rift_life'))
from collect_saved_population import read_chunk,Terrain,palette,nbt_lite
ID='riftstrata:long_night/lost_village';WITNESS='RiftstrataLostVillageProduction'
TARGETS=((70,32,17),(98,32,11),(83,15,38));STANDS=((69,32,17),(97,32,11),(84,15,38))
ACTOR='8d13075b-f95f-4f7e-8eb2-2de54d342288'
FIELDS=('VillageRootX','VillageRootZ','VillageOrigin','VillageTurn','VillageVersion','VillageApproachEnd','VillageApproachMode','VillageApproachEndX')
@contextlib.contextmanager
def stopped(world):
 with (world/'session.lock').open('rb')as f:
  fcntl.lockf(f,fcntl.LOCK_SH|fcntl.LOCK_NB)
  yield
def manifest(world):
 result={}
 for p in sorted(world.rglob('*')):
  assert not p.is_symlink(),p
  if p.is_file()and p.name!='session.lock':result[p.relative_to(world).as_posix()]=sha(p)
 assert 'level.dat'in result
 return result
def signed(n,b):return n-(1<<b)if n&(1<<(b-1))else n
def pos(n):return signed((n>>38)&((1<<26)-1),26),signed(n&4095,12),signed((n>>12)&((1<<26)-1),26)
def packchunk(x,z):return signed((x&0xffffffff)|((z&0xffffffff)<<32),64)
def world(tag,local):
 x,y,z=local;r=tag['VillageTurn'];a,b,c=pos(tag['VillageOrigin'])
 dx,dz={'NONE':(x,z),'CLOCKWISE_90':(143-z,x),'CLOCKWISE_180':(143-x,143-z),'COUNTERCLOCKWISE_90':(z,143-x)}[r]
 return a+dx,b+y,c+dz
def bound(tag,local,size):
 a=world(tag,local);b=world(tag,tuple(x+y-1 for x,y in zip(local,size)))
 return [min(x,y)for x,y in zip(a,b)]+[max(x,y)for x,y in zip(a,b)]
def identity(root,st):
 assert st['id']==ID and (st['ChunkX'],st['ChunkZ'])==root
 rows=st['Children'];first=rows[0];tag={k:first[k]for k in FIELDS}
 x,y,z=pos(tag['VillageOrigin']);assert (tag['VillageRootX'],tag['VillageRootZ'])==root and (x,z)==(root[0]*16-64,root[1]*16-64)
 mode=tag['VillageApproachMode'];end=tag['VillageApproachEnd'];assert tag['VillageVersion']==1 and mode in (1,2,3)and -394<=end<=374 and 66<=tag['VillageApproachEndX']<=77
 assert len(rows)==(83 if mode==3 else 82)
 for i,row in enumerate(rows):
  assert row['id']=='riftstrata:lost_village_production_piece'and row['VillagePart']==i and all(row[k]==v for k,v in tag.items())
  if i<81:want=bound(tag,(i//9*16,0,i%9*16),(16,64,16))
  else:
   lo=min(24,end);hi=max(24,end)+3;want=bound(tag,(48,lo,144 if i==81 else 160),(32,hi-lo+1,16))
  assert row['BB']==want,(i,row['BB'],want)
 return tag
def check_sources(donor,root,tag,spent=False):
 cache={}
 def terrain(q):
  x,y,z=q;k=x>>4,z>>4
  if k not in cache:
   c=read_chunk(donor/'region',*k);assert c and c['Status'].split(':')[-1]=='full'
   witness=c[WITNESS];assert all(witness[f]==tag[f]for f in FIELDS)and witness['LocalChunkX']==k[0]and witness['LocalChunkZ']==k[1]and witness['Dimension']=='minecraft:overworld'and witness['LateVerified']==1
   assert packchunk(*root)in c['structures']['References'][ID]
   cache[k]=(c,Terrain(c))
  return cache[k]
 out=[]
 for i,(t,s)in enumerate(zip(TARGETS,STANDS)):
  q=world(tag,t);feet=world(tag,s);c,_=terrain(q)
  def block(q):
   _,v=terrain(q);x,y,z=q;section=v.section.get(y//16,{}).get('block_states');return palette(section,(y%16)*256+(z%16)*16+x%16,4)if section else {'Name':'minecraft:air'}
  target=block(q);stand=block(feet);head=block((feet[0],feet[1]+1,feet[2]));floor=block((feet[0],feet[1]-1,feet[2]))
  assert stand['Name']==head['Name']=='minecraft:air'and floor['Name']in {'minecraft:grass_block','minecraft:coarse_dirt','minecraft:mossy_stone_bricks'}
  bes=[b for b in c.get('block_entities',[])if (b['x'],b['y'],b['z'])==q]
  if i<2:
   assert block((q[0],q[1]-1,q[2]))['Name']=='minecraft:mossy_cobblestone'
   if spent:assert target['Name']=='minecraft:gravel'and not bes
   else:assert target['Name']=='minecraft:suspicious_gravel'and len(bes)==1 and bes[0]['id']=='minecraft:brushable_block'and bes[0]['LootTable']=='riftstrata:archaeology/village'and 'item'not in bes[0]
  else:
   face={'NONE':'east','CLOCKWISE_90':'south','CLOCKWISE_180':'west','COUNTERCLOCKWISE_90':'north'}[tag['VillageTurn']]
   assert target['Name']=='minecraft:chest'and target['Properties']['facing']==face and target['Properties']['type']=='single'and len(bes)==1 and bes[0]['id']=='minecraft:chest'
   if spent:assert 'LootTable'not in bes[0]and not bes[0].get('Items')
   else:assert bes[0]['LootTable']=='riftstrata:chests/reshape/lost_village/crypt_relic'and not bes[0].get('Items')
  out.append(dict(scene=i,local=t,target=q,stand=feet,block=target['Name'],be=bes[0]if bes else None))
 return out
def main():
 p=argparse.ArgumentParser(description=__doc__);p.add_argument('--donor',type=Path,required=True);p.add_argument('--native-receipt',type=Path,required=True);p.add_argument('--native-receipt-sha',required=True);p.add_argument('--production-sha',required=True);p.add_argument('--root',nargs=2,type=int,required=True);p.add_argument('--output',type=Path,required=True);a=p.parse_args()
 donor=a.donor.resolve(strict=True);receipt=a.native_receipt.resolve(strict=True);o=a.output.resolve()
 assert not o.is_relative_to(donor)and not o.exists()and sha(receipt)==a.native_receipt_sha
 r=json.loads(receipt.read_text());assert r['passed']and r['clean']and r['mode']in ('physical','cold') and tuple(r['root'])==tuple(a.root)
 bind=r['bind'];assert bind['source']==SOURCE and bind['production']==a.production_sha
 assert re.fullmatch('[0-9a-f]{64}',a.production_sha)and sha(receipt.parent/'native.log')==r['rawSHA']
 root=tuple(a.root)
 with stopped(donor):
  before=manifest(donor);assert before==r['worldFiles'] and not any(k.startswith('playerdata/'+ACTOR+'.')for k in before)
  data=nbt_lite(gzip.decompress((donor/'level.dat').read_bytes()))['Data'];assert data['WorldGenSettings']['seed']==bind['seed'] and data['WorldGenSettings']['generate_features']
  c=read_chunk(donor/'region',*root);assert c and c['Status'].split(':')[-1]=='full'
  tag=identity(root,c['structures']['starts'][ID]);sites=check_sources(donor,root,tag)
  assert manifest(donor)==before
 put(o,dict(schema=1,source=SOURCE,production=a.production_sha,nativeReceipt=a.native_receipt_sha,donor=str(donor),tree=before,seed=bind['seed'],levelName=data['LevelName'],root=root,instance=tag,sites=sites,scope='genuine saved unopened source admission only; no interaction or gameplay claim'))
 print('CRAFT_VILLAGE_PLAN_SOURCE_VERIFIED scenes=3 current exact donor immutable')
if __name__=='__main__':main()
