"""Freeze a newline-complete native log prefix plus every observed wrong source coordinate; no live world read."""
import argparse,collections as c,datetime,hashlib,json,re,shutil
from pathlib import Path
from restore_toolchain import WORK,digest
def main():
 p=argparse.ArgumentParser();p.add_argument('--run',type=Path,required=True);p.add_argument('--out',type=Path,required=True);a=p.parse_args()
 d=a.run.resolve(strict=True);out=a.out.resolve();assert d.is_relative_to(WORK.resolve())and out.is_relative_to(WORK.resolve())and not out.exists()
 out.mkdir();wb=(d/'witnesses.tsv');bi=json.loads((d/'input.json').read_bytes());assert digest(wb)==bi['witnessSHA']
 rg=r'chunk=\[(-?\d+), (-?\d+)\]';wr=re.compile(r'RECOVERY_QA WITNESS id=(\S+) pos=(-?\d+),(-?\d+),(-?\d+) kind=(\S+) actual=(\S+) exact=(true|false)$')
 field=c.defaultdict(lambda:c.defaultdict(list));actual={};total=0;full=set();gaps=0;unknown=[];log=d/'native.log';matches=[];outRaw=out/'native-prefix.log';observed=set()
 with log.open('rb')as f,outRaw.open('xb')as o:
  end=log.stat().st_size
  while f.tell()<end:
   b=f.readline(end-f.tell());assert b
   if not b.endswith(b'\n'):break
   o.write(b);line=b.decode('utf-8').rstrip()
   if 'RECOVERY_QA WITNESS 'in line:
    m=wr.search(line);assert m;total+=1
    if m[7]=='false':ident=m[1];assert ident not in actual;actual[ident]=(int(m[2]),int(m[3]),int(m[4]),m[5],m[6])
   elif 'RECOVERY_QA FULL chunk='in line:
    foo=re.search(r'FULL chunk=(-?\d+),(-?\d+)$',line);full.add((int(foo[1]),int(foo[2])))
   elif 'RIFTSTRATA_BADLANDS_'in line:
    kind=re.search(r'RIFTSTRATA_BADLANDS_(\w+)',line)[1];cm=re.search(rg,line)
    if not cm:unknown.append(line);continue
    q=(int(cm[1]),int(cm[2]));observed.add(q);me=re.search(r'checked=(\d+) edits=(\d+)',line);why=line.partition('reason=')[2];field[q][kind].append(dict(checked=int(me[1]),edits=int(me[2]))if me else {'reason':why}if why else {})
 variants=c.Counter();per=c.Counter();exact=out/'all-wrong-states.tsv'
 with exact.open('x')as h:
  h.write('id\tx\ty\tz\tchunkX\tchunkZ\tkind\texpected\tactual\tlateEdits\tfirstEdits\tfirstHold\tfirstSkipped\n')
  for line in wb.open():
   if line.startswith('#'):continue
   i,x,y,z,k,w=line.rstrip().split('\t')
   if i not in actual:continue
   nx,ny,nz,ak,b=actual.pop(i);q=nx//16,nz//16;assert (nx,ny,nz,ak)==(int(x),int(y),int(z),k)
   variants[(k,w,b)]+=1;per[q]+=1;fr=field[q]
   vals=[i,x,y,z,*q,k,w,b,','.join(str(a['edits']) for a in fr['LATE_READBACK']),','.join(str(a['edits']) for a in fr['FIRST_LOAD_READBACK']),';'.join(z['reason']for z in fr['FIRST_LOAD_HOLD']),';'.join(z['reason']for z in fr['FIRST_LOAD_SKIPPED'])]
   h.write('\t'.join(map(str,vals))+'\n')
 assert not actual
 stage={}
 keys=sorted({k for item in field.values()for k,v in item.items()if v})
 for k in keys:
  rows=[(q,v)for q,cs in field.items()for v in cs[k]]
  me=[(v['edits'],q,v['checked']) for q,v in rows if 'edits'in v]
  stage[k]=dict(rows=len(rows),chunks=len({q for q,v in rows}),checked=sum(a[2]for a in me),edits=sum(a[0]for a in me),maximum=sorted(me,reverse=True)[:5],reasons=dict(c.Counter(v['reason']for q,v in rows if 'reason'in v)))
 blocks={f'{q[0]},{q[1]}':dict(wrong=per[q],hasActualFull=q in full,events={k:v for k,v in field[q].items()if v})for q in sorted(observed|full)}
 outj=dict(input=bi,utc=datetime.datetime.now(datetime.timezone.utc).isoformat(),sourceRawPrefixLength=outRaw.stat().st_size,sourceRawPrefixSHA=digest(outRaw),completedLiveReadChunks=len(full),observedRows=total,mismatches=sum(per.values()),wrongStatesSHA=digest(exact),stages=stage,variants=[dict(kind=k,expected=w,actual=b,count=n)for(k,w,b),n in variants.most_common()],chunks=blocks,otherMessages=unknown)
 (out/'diagnosis.json').write_text(json.dumps(outj,indent=2)+'\n');print('NATIVE_PREFIX',outj['completedLiveReadChunks'],outj['observedRows'],outj['mismatches'],outj['sourceRawPrefixSHA'],outj['variants'][:18],flush=True)
if __name__=='__main__':main()
