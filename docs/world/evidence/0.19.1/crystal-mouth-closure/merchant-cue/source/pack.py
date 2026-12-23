from pathlib import Path
import copy,sys,hashlib,zipfile
p=Path(__file__).resolve().parent
original=p.parent/'candidate-private.jar'
target='dev/riftstrata/world/longnight/VillageWaypointTrades.class'
with zipfile.ZipFile(original) as base,zipfile.ZipFile(p/'prod-runtime.jar') as t,zipfile.ZipFile(p/'observer-runtime.jar') as o:
 delta=t.read(target)
 qa={k:o.read(k) for k in o.namelist() if k.endswith('.class')}
 assert len(qa)==3 and all(k.startswith('dev/riftstrata/world/wayfinding/CrystalMerchantNativeQA') for k in qa)
 before={i.filename:base.read(i) for i in base.infolist() if not i.is_dir()}
 assert target in before and before[target]!=delta and not qa.keys()&before.keys()
 for arm in ('A','B'):
  dest=p/(arm+'-never-ship.jar')
  with zipfile.ZipFile(dest,'w',zipfile.ZIP_DEFLATED) as out:
   for i in base.infolist():out.writestr(copy.copy(i),delta if arm=='B' and i.filename==target else base.read(i))
   for k,v in qa.items():out.writestr(k,v)
  with zipfile.ZipFile(dest) as z:
   assert z.testzip() is None
   assert {k for k in before if z.read(k)!=before[k]}==({target} if arm=='B' else set())
  print(hashlib.sha256(dest.read_bytes()).hexdigest(),dest.name)
