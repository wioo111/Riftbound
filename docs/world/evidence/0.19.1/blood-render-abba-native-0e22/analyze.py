"""Parse exact private probe output and normal Java unified GC logs; no new process/screenshot."""
import argparse,csv,json,math,re,statistics
from pathlib import Path
p=argparse.ArgumentParser()
p.add_argument('samples',type=Path);p.add_argument('console',type=Path);p.add_argument('--gc',type=Path)
a=p.parse_args()
rows={s:{i:[] for i in range(1,5)} for s in ('frame','server_tick')}
with a.samples.open() as f:
 for row in csv.DictReader(f,delimiter='\t'):
  assert row['kind'] in rows and int(row['window']) in (1,2,3,4)
  assert int(row['duration_ns'])>0
  rows[row['kind']][int(row['window'])].append(int(row['duration_ns'])/1e6)
raw=a.console.read_text()
assert 'BLOOD279_QA EXPORT' in raw and 'BLOOD279_QA HOLD' not in raw
expected={1:'true',2:'false',3:'false',4:'true'}
start={};end={}
for match in re.finditer(r'BLOOD279_QA (BEGIN|END) nano=(\d+) uptimeMs=(\d+) id=(\d+) enabled=(true|false)([^\n]*)',raw):
 edge,nano,up,i,enabled,rest=match.groups(); i=int(i)
 assert expected[i]==enabled
 if edge=='BEGIN':
  assert i not in start;start[i]=int(up)
 else:
  assert i not in end;end[i]=int(up)
  assert 'stillDeep=true' in rest
  m=re.search(r'draws=(\d+) fogs=(\d+)',rest); assert m
  draw,fog=map(int,m.groups())
  assert (draw>0 and fog>0) if expected[i]=='true' else (draw==fog==0)
assert len(start)==len(end)==4
def quant(values,pct):
 s=sorted(values);return s[math.ceil(len(s)*pct)-1]
def report(values):
 return {'n':len(values),'mean_ms':statistics.mean(values),'p50_ms':quant(values,.50),
  'p95_ms':quant(values,.95),'p99_ms':quant(values,.99),'max_ms':max(values)}
out={}
for kind,v in rows.items():
 for i in v: assert len(v[i])>=(120 if kind=='frame' else 160) and end[i]-start[i]>=10000
 out[kind]={i:report(x) for i,x in v.items()}
 out[kind+'-paired_percent_on_minus_off']=[{k:round((out[kind][on][k]/out[kind][off][k]-1)*100,2)
     for k in ('mean_ms','p50_ms','p95_ms','p99_ms')} for on,off in ((1,2),(4,3))]
if a.gc:
 marks=[(float(x)*1000,l) for l in a.gc.read_text().splitlines() if (m:=re.search(r'\[([\d.]+)s\].*?\bPause\b',l)) for x in [m[1]] if re.search(r'\d+(?:\.\d+)?ms\s*$',l)]
 out['gc_completed_pauses']={i:[l for t,l in marks if start[i]<=t<=end[i]] for i in range(1,5)}
out['guard']='compare F3 entity counts, heap, camera and loaded chunks before accepting attribution'
print(json.dumps(out,ensure_ascii=False,indent=2))
