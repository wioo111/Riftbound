"""Independent read-only verifier: natural miner GUI, saved actor, actual audio+render alignment."""
import argparse,gzip,hashlib,json,math,re,subprocess,sys,uuid
from collections import Counter
from pathlib import Path
parser=argparse.ArgumentParser();parser.add_argument('lane',type=Path);parser.add_argument('--base',choices=('A','B'),required=True);a=parser.parse_args()
q=a.lane.resolve();root=Path('/workspace/scratch/8b668d397669')
receipt=json.loads((q/'inputs-receipt.json').read_text())
donor=Path(receipt['old_test_donor']);world=Path(receipt['clone'])
def H(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def manifest(w):return {p.relative_to(w).as_posix():H(p) for p in sorted(w.rglob('*')) if p.is_file() and p.name!='session.lock'}
def tree(m):return hashlib.sha256(json.dumps(m,sort_keys=True,separators=(',',':')).encode()).hexdigest()
orig=manifest(donor);now=manifest(world)
assert len(orig)==281 and tree(orig)=='3a870b0afcbac9bf837f2aad40013fd121d49699c4031c9d1262f4b7fd969743'
assert H(Path(receipt['source_jar']))==receipt['sha256']
assert H(q/receipt['production_mod'])==receipt['sha256'] and H(q/receipt['observer'])==receipt['observer_sha']
ACTOR='31200000-2026-4000-8000-000000000001';MINER='1bd43cdb-ccf0-49fd-b1df-b2a8ff67ee71'
args=sys.argv;sys.argv=[__file__,str(donor)]
scope={'__file__':str(root/'qa-route271-gui/read_cartographer_donors.py')}
exec((root/'qa-route271-gui/read_cartographer_donors.py').read_text().split('worlds=[]')[0],scope)
sys.argv=args;d=scope['d'];nbt=scope['nbt']
def uid(x):return str(uuid.UUID(bytes=b''.join(int(v).to_bytes(4,'big',signed=True)for v in x)))
def read(w):
 d['LEVEL']=w;d['chunk'].cache_clear()
 wd=nbt(gzip.decompress((w/'level.dat').read_bytes()))['Data']
 player=nbt(gzip.decompress((w/f'playerdata/{ACTOR}.dat').read_bytes()))
 assert wd['WorldGenSettings']['seed']==948123 and uid(player['UUID'])==ACTOR
 embedded=wd.get('Player')
 if embedded:assert uid(embedded['UUID'])==ACTOR and embedded['Pos']==player['Pos'] and embedded['Inventory']==player['Inventory']
 entities=[]
 for cx in range(815,818):
  for cz in range(1470,1474):
   c=d['chunk']('entities',cx,cz)
   if c:entities.extend(e for e in c.get('Entities',[]) if 'UUID'in e and uid(e['UUID'])==MINER)
 assert len(entities)==1;m=entities[0]
 assert m['id']=='riftstrata:silent_miner' and m['Health']==18 and m['PersistenceRequired']==1
 tile=scope['block'](13066,-11,23545)
 force={}
 for p in w.rglob('forcedchunks.dat'):
  val=nbt(gzip.decompress(p.read_bytes()));force[p.relative_to(w).as_posix()]=val
  assert not val.get('data',{}).get('Forced',[])
 return dict(gameTime=wd['Time'],player=dict(uuid=ACTOR,pos=player['Pos'],HP=player['Health'],mode=player['playerGameType'],inventory=player['Inventory'],embeddedVerified=embedded is not None),miner=dict(uuid=MINER,pos=m['Pos'],HP=m['Health'],persistent=m['PersistenceRequired']),wall=tile,forceRecords=force)
old=read(donor);end=read(world)
assert old['wall']==end['wall'] and old['wall']['Name']=='minecraft:deepslate_bricks'
assert old['miner']==end['miner'] and end['player']['HP']==20 and old['player']['inventory']==end['player']['inventory']
log=(q/'client-console.log').read_text(errors='replace')
driver=(q/'driver-session.log').read_text(errors='replace')
assert 'java exit 0' in driver and 'isolated Xorg/test client terminated' in driver
final=log[log.rfind('Stopping server'):]
dims=sorted(set(re.findall(r"Saving chunks for level '[^']*'/([\w:]+)",final)))
assert dims==['minecraft:overworld','minecraft:the_end','minecraft:the_nether','riftstrata:far_rift']
states=re.findall(r'MINER312_GUI_STATE time=([^\n]+)',log);assert states and all('force=0' in x and ACTOR in x and MINER in x for x in states)
picks=[int(t)for t in re.findall(r'MINER312_GUI_PICK time=(\d+)',log)]
intervals=Counter(b-a for a,b in zip(picks,picks[1:]))
render={}
for t,part,arm,fore,kit in re.findall(r'MINER312_GUI_RENDER time=(\d+).*?partial=([^ ]+).*?armX=([^ ]+).*?foreX=([^ ]+) kitX=([^ ]+)',log):
 render[int(t)]=[float(part)]+[float(x)*180/math.pi for x in (arm,fore,kit)]
def contact(s):_,arm,fore,kit=s;return kit>10 and -60<arm<30 and 5<fore<50
def windows(r):
 groups=[]
 for t in picks:
  samples={str(i):render[t+i]for i in range(-r,r+1)if t+i in render}
  if samples:groups.append(dict(pickTick=t,samples=samples,contact=any(contact(s)for s in samples.values())))
 return dict(radius=r,sampled=len(groups),matching=sum(g['contact']for g in groups),groups=groups)
w1,w2=windows(1),windows(2)
# Evaluate the actual frame phase against the authored source, including
# post-impact samples where the kit has already begun its return. Do not
# punish skipped contact frames on the software-rendered client.
import zipfile
with zipfile.ZipFile(q/receipt['production_mod']) as z:
 authored=json.loads(z.read('assets/riftstrata/animations/silent_miner.animation.json'))['animations']['dig']
assert authored['animation_length']==1.4
def expect(axis,t):
 keys=sorted((float(k)*20,-float(v[0]))for k,v in authored['bones'][axis]['rotation'].items())
 for (a,x),(b,y) in zip(keys,keys[1:]):
  if a<=t<=b:return x+(y-x)*(t-a)/(b-a)
 return keys[-1][1] if t>keys[-1][0] else keys[0][1]
samples=[]
for t in picks:
 for dt in range(-2,3):
  if t+dt not in render:continue
  part,arm,fore,kit=render[t+dt];phase=12+dt+part
  expected=[expect(k,phase)for k in ('arm_l','arm_l_fore','kit')]
  error=max(abs(o-e)for o,e in zip((arm,fore,kit),expected))
  samples.append(dict(pickTick=t,offset=dt,partial=part,phase=phase,actual=[arm,fore,kit],expected=expected,maxAbsDegError=error,match=error<=8))
near=[x for x in samples if abs(x['phase']-12)<=0.8]
near_contacts=sum(x['actual'][2]>10 and -60<x['actual'][0]<30 and 5<x['actual'][1]<50 for x in near)
phase_error_pass=len(samples)>=12 and sum(x['match']for x in samples)/len(samples)>=.90
near_pass=len(near)>=5 and near_contacts/len(near)>=.90

media={}
for f in sorted(q.glob('*.mkv')):
 probe=json.loads(subprocess.check_output(['ffprobe','-v','error','-show_entries','stream=codec_name,width,height,channels,avg_frame_rate,sample_rate:format=duration','-of','json',str(f)]))
 vol=subprocess.run(['ffmpeg','-nostdin','-hide_banner','-i',str(f),'-vn','-af','volumedetect','-f','null','-'],stdout=subprocess.PIPE,stderr=subprocess.PIPE,text=True,check=True).stderr
 media[f.name]=dict(sha256=H(f),probe=probe,meanDB=float(re.search(r'mean_volume: ([-\d.]+) dB',vol)[1]),peakDB=float(re.search(r'max_volume: ([-\d.]+) dB',vol)[1]))
options=dict(line.split(':',1)for line in(q/'instance/options.txt').read_text().splitlines()if ':' in line)
result=dict(scope='native independent phase comparison, actual cold donor/derivative and media; no claim natural human blind route',arm=a.base,production=receipt['sha256'],observer=receipt['observer_sha'],logs={k:H(q/k)for k in['driver-session.log','client-console.log','inputs-receipt.json']},originalTree=tree(orig),cloneTree=tree(now),cloneFileCount=len(now),old=old,end=end,dims=dims,allObservedForceZero=True,pickCount=len(picks),pickIntervals=dict(intervals),renderCount=len(render),phaseWindows1=w1,phaseWindows2=w2,phaseCriterion='Gecko axes from exact authored impact arm=-30,fore=+20,kit=+40 deg; broad contact envelope [arm−60..30,fore5..50,kit>10] sampled ±1 and ±2 game ticks',phasePass=phase_error_pass and near_pass,phaseErrorSamples=samples,phaseErrorPassing=sum(x['match']for x in samples),phaseErrorCount=len(samples),nearActualContactCount=near_contacts,nearActualFrames=len(near),media=media,settings={k:options[k]for k in ['showSubtitles','particles','soundCategory_master']},screenshots={s.name:H(s) for s in sorted((q/'screenshots').glob('*.png'))})
print(json.dumps(result,indent=2))
