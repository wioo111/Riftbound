"""Read genuine saved Anvil of the one combined seed12001 fresh joint case."""
from pathlib import Path
import json,sys,hashlib,runpy
W=Path.cwd();D=Path(__file__).resolve().parent
archive=Path(sys.argv[1]).resolve()
assert archive.name=='Abyss33JointFresh'
src=W/'close-crafts/rechart-natural/read_map_persistence.py'
sys.argv=[str(src),str(archive)]
exec(src.read_text().split("d=root/")[0])
c=load('region',22,-34);s=c['structures']['starts']['riftstrata:abyss_trench'];origin=(345,15,-550)
piece,=s['Children'];assert c['Status']=='minecraft:full' and piece['rotation']=='NONE' and piece['pool_element']['location']=='riftstrata:abyss/trench_living' and tuple(piece[k] for k in ('PosX','PosY','PosZ'))==origin
cache={}
def read(q):
 x,y,z=q;k=(x>>4,z>>4)
 if k not in cache:
  ch=load('region',*k);assert ch['Status']=='minecraft:full'
  cache[k]=(ch,{s['Y']:s['block_states'] for s in ch['sections'] if 'block_states' in s})
 ch,ss=cache[k];a=ss[y>>4];p=a['palette'];bits=max(4,(len(p)-1).bit_length());i=(y%16)*256+(z%16)*16+x%16;n=64//bits
 return p[(a['data'][i//n]>>(bits*(i%n)))&((1<<bits)-1) if 'data'in a else 0]
def globalize(q):return tuple(x+y for x,y in zip(q,origin))
g=runpy.run_path(str(D/'abyss.py'))
base=runpy.run_path(str(W/'qa-abyss-bell-sign/tools/world/abyss.py'))
b=g['deep_beast_relic'](base['generate'](False,True))
for q,(block,props) in b.items():
 actual=read(globalize(q))
 assert actual==dict(Name='minecraft:'+block,**({'Properties':props} if props else {})),(q,actual)
sign=globalize((4,49,13));read(sign)
data=[o for o in cache[(sign[0]>>4,sign[2]>>4)][0]['block_entities'] if (o['x'],o['y'],o['z'])==sign]
assert len(data)==1
key=lambda name:{"translate":"riftstrata.abyss.sign."+name}
for face in ('front_text','back_text'):assert list(map(json.loads,data[0][face]['messages']))==[key(k) for k in ('reef','blue_down','bell_under','bubbles')]
for q in [(20,16,16),(20,16,15),(20,16,14),(21,16,14),(21,15,14),(21,14,14),(21,13,14)]:
 for dy in (0,1):assert read(globalize((q[0],q[1]+dy,q[2])))['Name']=='minecraft:water'
f=archive/'data/chunks.dat'
if f.exists():assert NBT(gzip.decompress(f.read_bytes())).root()['data']['Forced']==[]
print(json.dumps(dict(seed=12001,start=[22,-34],origin=origin,box=piece['BB'],sampled_FULL=sorted(cache),both_sign_faces=sign,third_key='riftstrata.abyss.sign.bell_under',verified_landmark_blocks=len(b),two_high_water_checks=14,forced=[],scope='actual closed saved native sample only; no GUI visibility or real input inferred'),indent=2))
