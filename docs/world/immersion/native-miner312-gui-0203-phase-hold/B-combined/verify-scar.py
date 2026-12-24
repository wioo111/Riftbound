"""Native read-only combined-B scar and interruption evidence; screenshot visual audit remains human."""
import argparse,hashlib,json,re
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument('lane',type=Path);a=p.parse_args();q=a.lane.resolve()
s=(q/'client-console.log').read_text(errors='replace')
def H(f):return hashlib.sha256(f.read_bytes()).hexdigest()
states=[];render=[]
for line in s.splitlines():
 if line.startswith(('MINER312_GUI_STATE ','MINER312_GUI_RENDER ')):
  time=int(re.search(r'time=(\d+)',line)[1]);scar=re.search(r'scar=Optional(?:\[([^\]]*)\]|\.empty) face=([^ ]+)',line)
  if scar:
   r=dict(time=time,wall=scar[1],face=scar[2],line=line)
   (states if line.startswith('MINER312_GUI_STATE ')else render).append(r)
picks=[int(t)for t in re.findall(r'MINER312_GUI_PICK time=(\d+)',s)]
impacts=[int(t)for t in re.findall(r'MINER312_GUI_REAL_SNOWBALL time=(\d+)',s)]
target='BlockPos{x=13066, y=-11, z=23545}'
right=lambda r:r['wall']==target and r['face'].lower()=='west'
wrong=[r for r in states+render if r['wall']==target and r['face'].lower()!='west']
assert not wrong,wrong
episodes=[]
for impact in impacts:
 previous=[r for r in states if r['time']<=impact and right(r)]
 quiet=[r for r in states if impact<=r['time']<=impact+20 and r['wall'] is None and 'work=Optional.empty' in r['line']]
 stop=quiet[0]['time']if quiet else None
 resumed=None;renderOff=[];renderOn=[]
 if stop is not None:
  now=[r for r in states if r['time']>stop and right(r)]
  resumed=now[0]['time']if now else None
  renderOff=[r['time']for r in render if r['time']>=stop and (resumed is None or r['time']<resumed) and r['wall']is None]
  renderOn=[r['time']for r in render if resumed is not None and r['time']>=resumed and right(r)]
 episodes.append(dict(impact=impact,realActiveBefore=bool(previous),stop=stop,resumed=resumed,quietPicks=[t for t in picks if stop is not None and stop<t<(resumed if resumed is not None else stop+10)],clientRenderOff=renderOff[:20],clientRenderOn=renderOn[:20],nativeStopAndReturn=bool(previous and stop is not None and resumed is not None and resumed-stop>=10 and not any(stop<t<resumed for t in picks))))
res=dict(scope='actual native observed state only; independent screenshots must establish real visible mark',realPicks=len(picks),activeClientRender=sum(map(right,render)),activeServer=sum(map(right,states)),impacts=impacts,episodes=episodes,sourceLog=H(q/'client-console.log'),candidate=json.loads((q/'inputs-receipt.json').read_text())['sha256'],nativeStopReturnPass=any(x['nativeStopAndReturn'] for x in episodes),clientEmptyRenderObserved=any(x['clientRenderOff'] for x in episodes),screenFiles={x.name:H(x)for x in sorted((q/'screenshots').glob('*scar*.png'))})
print(json.dumps(res,indent=2))
