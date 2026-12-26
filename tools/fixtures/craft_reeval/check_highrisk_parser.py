"""Synthetic evidence negatives, never runtime acceptance."""
from run_highrisk import parse,REPAIRS,STORM,DIMS
labels=[]
for n in range(76,88):
 for pre in ('native preview identity/name/damage/Mending ','native manual/shift smith consumes one each ','wrong solvent insertion refused ','native grind preview preserves original ','native grind take no repeat or refund, preserve Mending '):labels.append(pre+str(n))
for weapon in REPAIRS:
 for pre in ('native anvil preview durability ratio and level cost ','actual acquired repaired item ','native anvil only consumes one reagent + actual level cost ','full anvil item cannot consume materials '):labels.append(pre+weapon)
rows=[f'CRAFT6_NATIVE_ASSERT {i+1} {v}'for i,v in enumerate(labels)]+[f'CRAFT6_NATIVE_PASS total={len(labels)}']+['CRAFTS04_NATIVE_'+s for s in STORM]+[f"Saving chunks for level 'ServerLevel[CraftHighRiskSynthetic]'/{d}"for d in DIMS]+['All dimensions are saved']
def good(xs):
 try:return parse('\n'.join(xs))['passed']
 except (AssertionError,ValueError):return False
assert good(rows)
bad=[rows[1:],rows+['CRAFT6_NATIVE_HOLD failed'],rows+['CRAFTS04_NATIVE_FAIL omitted'],[v for v in rows if not v.endswith('/riftstrata:far_rift')],[v for v in rows if 'actual acquired repaired item prism_lance'not in v],rows+['CRAFTS04_NATIVE_COMPLETE'],[v.replace('CRAFTS04_NATIVE_COMPASS_FRAME_PASS','CRAFTS04_NATIVE_UNKNOWN')for v in rows], [v.replace('wrong solvent insertion refused 81','wrong solvent insertion refused 82')for v in rows]]
assert all(not good(x)for x in bad)
print(f'high-risk control parser {len(bad)} negatives PASS')
