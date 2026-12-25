"""Aggregate JFR samples only for a real fixed-root interval, retaining unabridged raw stacks."""
from pathlib import Path
from collections import Counter
import argparse,hashlib,json,re,subprocess
from restore_toolchain import WORK,digest
D=Path(__file__).resolve().parent
def main():
 p=argparse.ArgumentParser();p.add_argument('--closed-receipt',type=Path,required=True);p.add_argument('--receipt-sha',required=True);a=p.parse_args()
 r=a.closed_receipt.resolve(strict=True);assert r.is_relative_to(WORK.resolve())and digest(r)==a.receipt_sha and subprocess.run(['pgrep','-x','java'],stdout=subprocess.DEVNULL).returncode==1
 d=r.parent;b=json.loads(r.read_bytes());assert b['clean']and b['passed']and b['mode']=='detached'
 assert json.loads((d/'input.json').read_bytes())['profiledSeparately']
 jf=d/'native-qa.jfr';markers=json.loads((d/'native-profile-window.json').read_bytes())
 assert markers['root']==b['root']and 0<markers['elapsedNanos']<1800*10**9 and 0<jf.stat().st_size<64*1024**2
 t1=markers['firstEligibleReadUTCns'];t2=markers['generateDoneReadUTCns'];delta=markers['elapsedNanos'];assert abs(t2-t1-delta)<250_000_000,'pipe boundary uncertainty exceeds 250ms'
 j=Path(json.loads((WORK/'jdk-receipt.json').read_bytes())['java_home'])/'bin/java';J=d/'native-server-window-stacks.tsv'
 with J.open('xb')as out:subprocess.run([j,'-Xms32m','-Xmx220m','-XX:ActiveProcessorCount=1',D/'WindowProfile.java',jf,str(t1),str(t2)],stdout=out,check=True)
 lines=J.read_text().splitlines();tag,total,srv,none=lines[0].split('\t');assert tag=='WINDOW'
 maps=WORK/'mappings/mappings.tsrg';assert digest(maps)=='bedbe39c5d32a2b2f59889b25eab290db3b0f5c82cdc3ece9ba24a28dfb16c15'
 cls='';mapped={};glob={}
 for l in maps.read_text().splitlines()[1:]:
  if not l.startswith('\t'):cls=l.split()[0].replace('/','.');continue
  if l.startswith('\t\t'):continue
  cols=l.strip().split()
  if len(cols)==3 and cols[1].startswith('('):mapped[cls+'#'+cols[2]]=cols[0];glob.setdefault(cols[2],set()).add(cols[0])
 costs=Counter();inclusive=Counter();owners=Counter();leaves=Counter();visible=0;stacks=[]
 for l in lines[1:]:
  n,typ,s=l.split('\t',2);n=int(n);frames=[]
  for f in s.split(';'):
   c,m=f.rsplit('#',1);m=mapped.get(f,next(iter(glob[m]))if m in glob and len(glob[m])==1 else m);frames.append(c+'#'+m)
  names=[f.split('#',1)[1] for f in frames]
  cats=set()
  if 'getBaseColumn'in names:cats.add('noiseColumn')
  if 'getBaseHeight'in names or 'getFirstFreeHeight'in names or 'getFirstOccupiedHeight'in names:cats.add('height')
  if any('NativeStructureProtection' in f for f in frames):cats.add('nativeProtectedStructureSurvey')
  if any('BadlandsProductionTown$Relation' in f for f in frames):cats.add('relation')
  # Vanilla structure frames below the project protection resolver, or specific stock structure generator frames.
  if any(f.startswith('net.minecraft.world.level.levelgen.structure.structures.')or f.startswith('net.minecraft.world.level.levelgen.structure.pools.')for f in frames):cats.add('vanillaStockStructure')
  if not cats:cats.add('other')
  for c in cats:inclusive[c]+=n
  direct=next((c for c in('noiseColumn','height','vanillaStockStructure','relation','nativeProtectedStructureSurvey','other')if c in cats),'other');costs[direct]+=n
  owned=next((f for f in frames if f.startswith('dev.riftstrata.')),None)
  if owned:visible+=n;owners[owned]+=n
  if frames:leaves[frames[0]]+=n
  stacks.append(dict(count=n,kind=typ,stack=frames))
 data=dict(root=b['root'],source=b['bind']['source'],rawRecordingSHA=digest(jf),receiptSHA=a.receipt_sha,actualDurationNanos=delta,pipeDeltaErrorNanos=t2-t1-delta,recordingSamplesInWindow=int(total),serverThreadSamples=int(srv),serverNoStack=int(none),riftOwnedFrameSamples=visible,exclusive=dict(costs),inclusiveOverlapping=dict(inclusive),closestProjectFrame=dict(owners.most_common(35)),leaf=dict(leaves.most_common(35)),rawSymbolized=stacks,limitations='JFR CPU sampling; blocked I/O/JIT GC/wait may not be sampled. Not exact per-method elapsed milliseconds. Prefixes are descriptive; raw stacks authoritative.')
 assert sum(costs.values())==int(srv)-int(none)
 with (d/'native-profile-summary.json').open('x')as f:json.dump(data,f,indent=2)
 print('NATIVE_PROFILE',data['root'],data['actualDurationNanos'],srv,data['exclusive'],data['closestProjectFrame'])
if __name__=='__main__':main()
