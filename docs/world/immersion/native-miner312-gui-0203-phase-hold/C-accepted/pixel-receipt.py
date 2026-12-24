"""Read-only comparison of a predeclared fixed-camera wall ROI; image content must still be reviewed."""
from pathlib import Path
import argparse,json,hashlib
from PIL import Image
p=argparse.ArgumentParser();p.add_argument('--on1',type=Path,required=True);p.add_argument('--off',type=Path,required=True);p.add_argument('--on2',type=Path,required=True)
p.add_argument('--roi',nargs=4,type=int,required=True,metavar=('X','Y','W','H'));p.add_argument('--control',nargs=4,type=int,metavar=('X','Y','W','H'));a=p.parse_args()
files=[a.on1,a.off,a.on2]
imgs=[Image.open(f).convert('RGB')for f in files]
assert len({i.size for i in imgs})==1
def region(r):
 x,y,w,h=r;assert x>=0 and y>=0 and w>0 and h>0 and x+w<=imgs[0].width and y+h<=imgs[0].height
 data=[list(i.crop((x,y,x+w,y+h)).getdata())for i in imgs]
 def delta(p,q):return max(abs(i-j)for i,j in zip(p,q))
 diff1=[delta(p,q)for p,q in zip(data[0],data[1])]
 diff2=[delta(p,q)for p,q in zip(data[2],data[1])]
 stable=[delta(p,q)for p,q in zip(data[0],data[2])]
 candidate={(n%w,n//w)for n,(i,j,k) in enumerate(zip(diff1,diff2,stable))if i>=12 and j>=12 and k<=5}
 comps=[]
 while candidate:
  start=candidate.pop();todo=[start];points=[start]
  while todo:
   u,v=todo.pop()
   for t in [(u+1,v),(u-1,v),(u,v+1),(u,v-1)]:
    if t in candidate:candidate.remove(t);todo.append(t);points.append(t)
  if len(points)>=3:comps.append(dict(pixels=len(points),bbox=[x+min(t[0]for t in points),y+min(t[1]for t in points),x+max(t[0]for t in points),y+max(t[1]for t in points)]))
 return dict(roi=r,area=w*h,meanOn1Off=sum(diff1)/(w*h),meanOn2Off=sum(diff2)/(w*h),meanOn1On2=sum(stable)/(w*h),stableChangedComponents=sorted(comps,key=lambda c:c['pixels'],reverse=True))
print(json.dumps(dict(scope='pixel comparison supports but does not prove scar identity; actual native logs and visible wall face required',screenshots={f.name:hashlib.sha256(f.read_bytes()).hexdigest()for f in files},wall=region(a.roi),control=region(a.control)if a.control else None),indent=2))
