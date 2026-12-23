"""Check trace before/after state against the exact typed Anvil data. No runtime."""
import json,re,sys
from pathlib import Path
D=Path(__file__).resolve().parent
p=Path(sys.argv[1]);j=json.loads((p/'receipt.json').read_text())
m=json.loads((D/'trace-manifest.json').read_text())
assert j['production_sha']==m['B_sha'] and j['exit']==0 and j['clean'] and not j['hold']
rows=[s.split('GLAD61TRACE ',1)[1] for s in (p/'raw.log').read_text().splitlines() if 'GLAD61TRACE ' in s]
assert sum(z.startswith('BEGIN ') for z in rows)==1
candidates=[z for z in rows if z.startswith('TRIAL ')]
chosen=[z for z in candidates if ' accepted=true ' in z]
assert len(chosen)==1 and ' low=true ' in chosen[0]
proof=[z for z in rows if z.startswith('PROOF ')]
assert len(proof)==1 and all(v in proof[0] for v in (' low=true ',' real_return=true ',' pre_air=15 ',' post_exact=15 ',' untouched_comparisons=5361 ',' other_delta=0'))
w=[z for z in rows if z.startswith('WRITE ')]
assert len(w)==15 and all(re.search(r' prior=Block\{minecraft:(?:air|cave_air|void_air)\} final=',z) and z.endswith(' exact=true') for z in w)
cold=j['cold']['low_observed'];assert len(cold)==1 and len(cold[0]['typed'])==15
assert set(cold[0]['typed'])=={re.search(r' xyz=(-?\d+,-?\d+,-?\d+) ',z)[1] for z in w}
print(json.dumps(dict(actual=cold[0], no_protected_changes=True, trials=candidates,
 proof=proof[0], writes=w, evidence_bounds='Immediate same Feature invocation, 5376 center block-state positions; cold verifies authored tiles, other game ticks are separate'),indent=2))
