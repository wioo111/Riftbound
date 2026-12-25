#!/usr/bin/env python3
"""Verify every actual custom structure set is covered exactly once.
This is a source contract, not evidence of successful natural generation.
"""
from pathlib import Path
import json,re
root=Path(__file__).resolve().parents[2]
p=root/'src/main/resources/data/riftstrata/worldgen/structure_set'
actual={str(i.relative_to(p)).removesuffix('.json') for i in p.rglob('*.json')}
s=(root/'src/main/java/dev/riftstrata/world/reshape/NativeStructureProtection.java').read_text()
def roster(name):
    m=re.search(r'List<String> '+name+r'=List.of\((.*?)\);',s,re.S);assert m,name
    return re.findall(r'"riftstrata:([^"]+)"',m.group(1))
over=roster('OVERWORLD_PRIORITY');far=roster('FAR_RIFT_PRIORITY')
assert len(over+far)==len(set(over+far)) and set(over+far)==actual,(actual-set(over+far),set(over+far)-actual)
assert over[0]=='far_rift_gate' and over[1]=='wild_badlands_settlement' and over[2]=='abyss_trench'
assert far[0]=='far_rift_relay'
for order in (over,far):
    edges=[(x,y) for i,x in enumerate(order) for y in order[:i]]
    assert all(order.index(v)<order.index(u) for u,v in edges)
    assert len(edges)==len(order)*(len(order)-1)//2
assert 'if(otherworld(caller)!=otherworld(target))return Verdict.CLEAR;' in s
assert 'checkDirected(caller,target,search,8,ownLogical,relation,NativeStructureProtection::knownDirected)' in s
assert 'if(plan.verdict()!=Verdict.CLEAR)return plan.verdict();' in s
print(f'PASS {len(actual)} actual custom set identities; {len(over)} Overworld/{len(far)} Far Rift; acyclic within-dimension directed edges: {len(over)*(len(over)-1)//2+len(far)*(len(far)-1)//2}; no actual geometry claim')
