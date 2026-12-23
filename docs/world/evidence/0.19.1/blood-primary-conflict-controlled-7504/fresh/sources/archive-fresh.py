from pathlib import Path
from hashlib import sha256
import json as j, re, shutil
p=Path(__file__).resolve().parent
A,B=[p/x for x in ('acquire-A-day10','acquire-B-short-day10')]
out=p/'native-evidence-fresh'; assert not out.exists()
def sha(p): return sha256(p.read_bytes()).hexdigest()
def read(p): return j.loads(p.read_text())
ta,tb=[read(q/'terminal.json') for q in (A,B)]; ia,ib=[read(q/'input.json') for q in (A,B)]
assert ia['original']==ib['original'] and len(ia['original'])==42
for t,i,q in zip((ta,tb),(ia,ib),(A,B)):
    assert t['verdict']=='PASS' and t['exit']==0 and t['eof'] and not t['forced'] and len(t['dimensions'])==4 and t['donor_unchanged']
    assert t['jar']==i['production'] and t['observer']==i['observer'] and t['raw_sha']==sha(q/'native.log')
a,b=[(q/'native.log').read_text() for q in (A,B)]
assert 'CONFLICT_NATIVE_CONTROLLED_DRAW bound=18 original=12 returned=0 dayTime=253100 game=1800 arm=acquire-A' in a
assert 'CONFLICT_NATIVE_ACTIONBAR riftstrata.world_event.cold_front.warn' in a and 'WorldEventKind:2' in next(x for x in ta['marker'] if 'CONFLICT_NATIVE_PASS' in x)
assert 'CONFLICT_NATIVE_CONTROLLED_DRAW' not in b and 'CONFLICT_NATIVE_ACTIONBAR riftstrata.world_event.cold_front' not in b
assert b.count('CONFLICT_NATIVE_ACTIONBAR riftstrata.world_event.blood.warn')==1 and b.count('CONFLICT_NATIVE_ACTIONBAR riftstrata.world_event.blood.start')==1
candidates=re.findall(r'CONFLICT_NATIVE_FRESH_OPPORTUNITY game=(\d+) dayTime=(\d+) candidate=(\S+) state=\{([^}]+)\}',b)
assert len(candidates)>=2 and len({x[2] for x in candidates})==1, candidates
assert any(int(x[1])%24000 < 13300 for x in candidates) and int(re.search(r'CONFLICT_NATIVE_PASS mode=acquire-B.+?clock=(\d+)', b)[1])%24000>=13300
assert all(x[3]=='Due:0L,Expires:0L,Manual:0b,Next:0L' for x in candidates)
data=B/'ColdConflictNativeSynthetic/data'
worldevent_files=list(data.glob('*world_event*'))
assert not worldevent_files, worldevent_files
out.mkdir()
for label,q in (('A',A),('B-short',B)):
    od=out/label; od.mkdir()
    for name in ('terminal.json','input.json','native.log'): shutil.copyfile(q/name,od/name)
src=out/'sources'; src.mkdir()
for nam,q in [('ColdConflictNative-A.java',p/'observer/ColdConflictNative.java'),('ColdConflictNative-B-short.java',p/'fresh-source/ColdConflictNative.java'),('WorldEvents-R2-on-V2-7504.patch',p.parent/'WorldEvents-R2-on-V2-7504.patch'),('START-FRESH-B.sh',p/'START-FRESH-B.sh'),('runner-fresh-B.py',p/'conflict-owner-fresh-short.py'),('runner-A.py',p/'conflict-owner.py'),('archive-fresh.py',Path(__file__))]:
    shutil.copyfile(q,src/nam)
(out/'independent-check.json').write_text(j.dumps(dict(same_42_file_inputs=True,candidates=candidates,A_live_marker=ta['marker'],B_live_marker=tb['marker'],B_cold_world_events_saveddata_present=False,B_cold_blood_saveddata_sha=sha(data/'riftstrata_blood_night.dat'),production_patch=sha(src/'WorldEvents-R2-on-V2-7504.patch')),indent=2)+'\n')
(out/'README.zh-CN.md').write_text('''# #59 极寒风暴：血月期间拒绝新分配
同一雪坡天然冷存档，42个输入文件逐字节相同；独立原生Forge专服、同一UUID、保持天然雨雪及掩体；测试布置时钟，之后原版连续走时。A在血月RISING阶段实际抽签12→0（私有受控输入）并发送极寒风暴提示、分配地点。B私有测试钩未执行，原生合格候选在完整抽签窗口内真实出现，没有新槽、冷却或提示；血月正常提示。B观察器缩短无分配等待，结果只证明该有界窗口；A在首次失败后按计划结束。两臂均正常保存四维、EOF、退出0，母本不变。B冷盘没有创建WorldEvents SavedData。测试钩和观察器不属于生产修复，不归档JAR。生产修复的独立交接回归见native-evidence-transition。
''')
(out/'SHA256SUMS').write_text(''.join(f'{sha(q)}  {q.relative_to(out)}\n' for q in sorted(out.rglob('*')) if q.is_file() and q.name!='SHA256SUMS'))
print(out,sha(out/'SHA256SUMS'))
