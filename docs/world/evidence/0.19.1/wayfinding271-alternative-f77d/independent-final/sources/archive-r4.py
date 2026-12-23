from pathlib import Path
from hashlib import sha256
from subprocess import check_output
import json, shutil, sys
d=Path(__file__).resolve().parent; O=d/'native-evidence-R4'
assert not O.exists()
read=lambda p:json.loads(p.read_text())
sha=lambda p:sha256(p.read_bytes()).hexdigest()
build=read(d/'build/receipt.json'); manifest=None
res=[]
for a,m in [('A','direct'),('B','direct'),('A','menu'),('B','menu')]:
 n=f'{a}-{m}'; r=d/f'run-R4-{n}'; actual=read(r/'receipt.json'); proof=actual['experiments']
 assert actual['exit']==0 and actual['eof'] and actual['no_forceload'] and len(actual['dimensions'])==4 and actual['donor_unchanged']
 assert actual['jar_sha']==build['baseline' if a=='A' else 'repair'] and actual['observer_sha']==build['observer']
 assert sha(r/'terminal.raw.log')==actual['raw_sha'] and not any(' HOLD ' in l for l in proof)
 token='A_REPRODUCED' if n=='A-direct' else 'B_PASS' if n=='B-direct' else f'MENU_PASS arm={a}'
 assert any(token in l for l in proof)
 h=sha(r/'input.json')
 if manifest: assert h==manifest
 manifest=h
 cold=check_output([sys.executable,'-B',str(d/'read_r4_cold.py'),a,str(r)])
 parsed=json.loads(cold)
 assert parsed['known_far_anchor']==[128,98,-252]
 assert parsed['cold_replacement']==(None if m=='direct' else 6)
 res.append((n,r,cold))
O.mkdir()
for n,r,cold in res:
 od=O/n;od.mkdir()
 for f in ('terminal.raw.log','receipt.json','input.json'):shutil.copyfile(r/f,od/f)
 (od/'cold.json').write_bytes(cold)
sources=O/'sources';sources.mkdir()
for f in ('NativeAlternate.java','START.py','BUILD.sh','assemble.py','read_r4_cold.py','archive-r4.py'):
 shutil.copyfile(d/f,sources/f)
shutil.copyfile(d.parent/'alternate-recovery.patch',sources/'alternate-recovery.patch')
shutil.copyfile(d/'build/receipt.json',O/'build-receipt.json')
(O/'README.zh-CN.md').write_text("""# #271/#288 备用入口首次活体重新验证
天然 seed2029，同一冷存档逐文件一致的四个副本。用原版生存 broken-block API 拆最近梯的一格，再运行生产备用路径。未修改天然远梯，不强载，无新地图/资源系统。直接调用中 A 第一次空、第二次找到；B 第一次即可找到同坐标 (128,98,-252)，最近梯正常失效。独立制图台验证两端第一次看到的栏位均能取出正确地图：预览不扣，领取扣一个已缩放旧图和指南针，原图ID2仍在，保存新图ID6与目录指向准确坐标。不可将制图台称为 A 失败或宣称真人GUI。实际台面可发多次回调，与独立直接首调区分。4臂正常保存各四维/EOF/退出0、零强载、母本不变。冷读验证均使用原生保存和真实梯方块；候选和观察器不应单独发布。原三个 HOLD 控制留在原路径。
""")
(O/'SHA256SUMS').write_text(''.join(f'{sha(f)}  {f.relative_to(O)}\n' for f in sorted(O.rglob('*')) if f.is_file() and f.name!='SHA256SUMS'))
print(O,sha(O/'SHA256SUMS'))
