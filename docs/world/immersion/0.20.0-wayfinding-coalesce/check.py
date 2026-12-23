"""Pure source and state-model check; no Minecraft execution or Java assertions."""
from pathlib import Path
import json
d=Path(__file__).parent
import subprocess
root=d.parents[3]
rel='src/main/java/dev/riftstrata/world/wayfinding/Wayfinding.java'
old=subprocess.check_output(['git','-C',str(root),'show','1e64f83724f2b99e495c47accd2e3713234e0bb934c5b254cf6792453bfe2802:'+rel],text=True);new=(root/rel).read_text()
def method(s,start,end):return s.split(start,1)[1].split(end,1)[0]
r0=method(old,'public static Result resolve(','/** Use a different observed entrance')
r1=method(new,'public static Result resolve(','/** Use a different observed entrance')
assert r0==r1
assert r0.index('return answer.result();')<r0.index('state.active.containsKey(key)')
a=method(old,'public static Result request(','private static boolean candidateNowLoaded')
b=method(new,'public static Result request(','private static boolean candidateNowLoaded')
assert 'if (candidateNowLoaded(level,present)) present = unavailable(level,"area_recheck");' in a
assert 'state.active.containsKey(key)' not in a
assert b.index('state.active.containsKey(key)')<b.index('state.active.size() >= MAX_JOBS')<b.index('state.active.put(key, job)')<b.index('state.queue.addLast(job)')
assert 'state.answers.remove' not in b and 'unindex' not in b
# Isolate the exact admission decisions represented in the source, presuming
# the existing cached candidate stays valid but its root just loaded.
# This models the source race handler, not an observed live Minecraft event.
def model(fixed):
 active={};queue=[];admitted=0;known={'A':'placement_candidate'};root_loaded={'A'}
 def req(k):
  nonlocal admitted
  if k not in known and k in active:return 'pending'
  present=known.get(k,'not_requested')
  if present=='placement_candidate' and k in root_loaded:present='area_recheck'
  if present not in ('not_requested','area_recheck'):return present
  if fixed and k in active:return 'pending'
  if len(active)>=6:return 'queue_full'
  admitted+=1
  j=(k,admitted)
  active[k]=j;queue.append(j);return 'pending'
 for _ in range(500):assert req('A')=='pending'
 duplicate_queue=len(queue);active_count=len(active)
 for k in 'BCDEF':assert req(k)=='pending'
 assert req('G')=='queue_full'
 assert req('A')==('pending' if fixed else 'queue_full')
 assert known['A']=='placement_candidate'
 first=queue.pop(0);active.pop(first[0]);stale_a=sum(x[0]=='A' for x in queue)
 return {'first_500_requests':duplicate_queue,'active_after_500':active_count,
         'peak_queue':len(queue)+1,'remaining_unindexed_A_after_first_completion':stale_a,
         'other_five_admitted':True,'seventh_denied':True,'original_cached_area_preserved':True}
res={'old':model(False),'fixed':model(True),'test_kind':'static control-flow and isolated admission model; no real chunk events or performance measurement'}
assert res['old']['first_500_requests']==500 and res['old']['remaining_unindexed_A_after_first_completion']==499
assert res['fixed']['first_500_requests']==1 and res['fixed']['peak_queue']==6 and res['fixed']['remaining_unindexed_A_after_first_completion']==0
print(json.dumps(res,indent=2))
