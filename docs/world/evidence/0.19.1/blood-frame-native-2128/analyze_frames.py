"""Quantified Mesa frametime trace (preferred) or bounded vanilla FrameTimer graph."""
from pathlib import Path
import argparse,json,math,os,re,time
import numpy as np
from PIL import Image
p=argparse.ArgumentParser();s=p.add_subparsers(dest='mode',required=True)
for n in ('mark','mesa'):
 q=s.add_parser(n);q.add_argument('trace',type=Path)
 if n=='mesa':
  q.add_argument('start',type=Path);q.add_argument('end',type=Path);q.add_argument('--minimum',type=int,default=100)
q=s.add_parser('bars');q.add_argument('image',type=Path);q.add_argument('--viewport',nargs=4,type=int,default=(213,120,854,480));q.add_argument('--scale',type=int,default=1);q.add_argument('--minimum',type=int,default=180)
a=p.parse_args()
def mark(trace):
 t=trace.stat();return dict(inode=t.st_ino,dev=t.st_dev,offset=t.st_size,utc_unix_s=time.time())
def stats(values):
 v=np.asarray(values,dtype=float);assert len(v) and np.isfinite(v).all() and (v>0).all()
 return {'count':len(v),'p50_ms':float(np.percentile(v,50)),'p95_ms':float(np.percentile(v,95)), 'p99_ms':float(np.percentile(v,99)), 'mean_ms':float(np.mean(v)), 'max_ms':float(np.max(v))}
if a.mode=='mark':
 print(json.dumps(mark(a.trace)));raise SystemExit
if a.mode=='mesa':
 x,y=(json.loads(f.read_text()) for f in (a.start,a.end));z=mark(a.trace)
 assert (x['inode'],x['dev'])==(y['inode'],y['dev'])==(z['inode'],z['dev']) and x['offset']<y['offset']<=z['offset']
 assert y['utc_unix_s']-x['utc_unix_s']>=8,'minimum stable sample window 8s'
 with a.trace.open('rb') as f:
  f.seek(max(0,x['offset']-1));raw=f.read(y['offset']-max(0,x['offset']-1))
 if x['offset'] and not raw.startswith(b'\n'):raw=raw.split(b'\n',1)[-1]
 vals=[]
 for line in raw.split(b'\n')[:-1]:
  row=line.decode('ascii',errors='strict').strip()
  if not row:continue
  tokens=row.split()
  if len(tokens)!=1 or not re.fullmatch(r'[0-9]+(?:\.[0-9]+)?(?:[eE][+-]?[0-9]+)?',tokens[0]):raise ValueError(f'Unknown native dump shape: {row}')
  vals.append(float(tokens[0]))
 assert len(vals)>=a.minimum
 elapsed=y['utc_unix_s']-x['utc_unix_s']; frames_sec=elapsed/len(vals); calculated=np.mean(vals)/1000
 assert .45<calculated/frames_sec<2.2,('not per-frame ms or implausible active-capture span',calculated,frames_sec)
 print(json.dumps(dict(source='Mesa frametime raw ms (one sample per logged frame)',wall_interval_s=elapsed,start=x,end=y,stats=stats(vals)),indent=2));raise SystemExit
v=np.asarray(Image.open(a.image).convert('RGB'));x,y,w,h=a.viewport;s=a.scale
assert s in (1,2) and x>=0 and y>=0 and x+w<=v.shape[1] and y+h<=v.shape[0]
n=min(240,(w//s)//2); bot=y+(h//s)*s
r=v[bot-2*s:bot-s:s,x:x+n*s:s,:][0].astype(int)
vals=[]; rejected=0; max_visible=(bot-y)//s
for ci,col in enumerate(r):
 # Debug overlay bars are opaque green/yellow/red gradient (BG=0, R or G at or near255).
 if col[2]>4 or max(col[:2])<247:
  rejected+=1;continue
 rows=v[bot-s:bot-(max_visible+1)*s:-s,x+ci*s,:].astype(int)
 dist=np.max(np.abs(rows-col),axis=1)
 # Ignore one chart reference line in an otherwise solid column: permit at most two consecutive outliers.
 consecutive=0; last=0
 for i,d in enumerate(dist):
  if d<=3:consecutive=0;last=i
  else:
   consecutive+=1
   if consecutive>2:break
 height=last+1
 if height<2 or height>=len(rows)-3:rejected+=1;continue
 # Chart's fill starts bottom-height, bottom row may be overwritten by white chart border.
 vals.append(height)
assert len(vals)>=a.minimum and rejected<=max(35,n*.22),(len(vals),rejected,'chart obscured/clipped/unverified; use exact Mesa trace or new screenshot')
lo=np.array(vals)/1.8;hi=(np.array(vals)+1)/1.8
print(json.dumps(dict(source='Vanilla chart quantized bounds, client side only',expected_columns=n,retained=len(vals),rejected=rejected, lower_bounds=stats(lo), upper_bounds=stats(hi), note='requires visible vanilla FPS graph and stable capture; do not interpret quantized bars as precise ms'),indent=2))
