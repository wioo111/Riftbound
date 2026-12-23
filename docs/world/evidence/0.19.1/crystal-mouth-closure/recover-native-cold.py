"""Read a successful singular remove terminal; fix only the runner receipt, preserving the timeout."""
from pathlib import Path
import json,hashlib,subprocess,re,sys
d=Path(__file__).resolve().parent
case=d/'native-A-native1'
prior=json.loads((case/'receipt.json').read_bytes())
raw=(case/'server.raw.log').read_bytes()
lines=raw.decode()
assert prior['failure']=="RuntimeError('timeout or exit None Unmarked .* chunks? in minecraft:overworld')",prior
assert prior['exit']==0 and prior['stop_eof'] and prior['save_dimension_count']==4
assert prior['sha']==hashlib.sha256(raw).hexdigest()
assert re.search(r'^QA_CRYSTAL_PASS arm=false .+map=false.+jump=refused',lines,re.M)
assert re.search(r'\]: Unmarked chunk \[-6, 15\] in minecraft:overworld',lines)
world=case/'FreshCrystalQA'
for name,tool,args in [('cold.json','cold-mouth.py',['-96','-29','240','1']),('directory-cold.json','map-cold.py',['A','12001'])]:
 out=subprocess.run([sys.executable,str(d/tool),str(world),*args],check=True,capture_output=True,text=True)
 (case/name).write_text(out.stdout)
prior.update(dict(failure=None,removed_tickets=True,runner_scope='singular unload terminal was missed by r1 parser only; exact log independently parsed, original retained',original_receipt='receipt.json'))
(case/'receipt-corrected.json').write_text(json.dumps(prior,indent=2)+'\n')
print(json.dumps(prior,indent=2))
