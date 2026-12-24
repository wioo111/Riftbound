import re,json,math,zipfile,collections
from pathlib import Path
q=Path('/tmp/rift312-wall-scar/B-gui');s=(q/'client-console.log').read_text()
rec=json.loads((q/'inputs-receipt.json').read_text())
with zipfile.ZipFile(rec['source_jar']) as z:anim=json.loads(z.read('assets/riftstrata/animations/silent_miner.animation.json'))['animations']['dig']
p=[int(t)for t in re.findall(r'MINER312_GUI_PICK time=(\d+)',s)]
r={int(t):[float(x)for x in(part,arm,fore,kit)]for t,part,arm,fore,kit in re.findall(r'MINER312_GUI_RENDER time=(\d+).*?partial=([^ ]+).*?armX=([^ ]+).*?foreX=([^ ]+) kitX=([^ ]+)',s)}
def expected(k,t):
 ks=sorted((float(k)*20,-float(v[0]))for k,v in anim['bones'][k]['rotation'].items())
 for (a,x),(b,y) in zip(ks,ks[1:]):
  if a<=t<=b:return x+(y-x)*(t-a)/(b-a)
 return ks[-1][1] if t>ks[-1][0]else ks[0][1]
samples=[]
for t in p:
 for dt in range(-2,3):
  if t+dt not in r:continue
  part,*v=r[t+dt];v=[math.degrees(x)for x in v];phase=12+dt+part
  e=[expected(k,phase)for k in ['arm_l','arm_l_fore','kit']]
  err=max(abs(x-y)for x,y in zip(v,e));samples.append((t,dt,part,v,e,err))
near=[x for x in samples if abs(x[1]+x[2])<=.8]
print('picks',len(p),'render',len(r),'interval',collections.Counter(b-a for a,b in zip(p,p[1:])))
print('phase frames',len(samples),'match',sum(x[5]<=8 for x in samples),'near',len(near),'contact',sum(x[3][2]>10 and -60<x[3][0]<30 and 5<x[3][1]<50 for x in near))
print(samples[-6:])
