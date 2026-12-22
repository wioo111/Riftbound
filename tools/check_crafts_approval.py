"""Check the approved production inventory without counting auxiliary variants."""
from pathlib import Path
from collections import Counter
import csv,re
root=Path(__file__).resolve().parents[1]
docs=root/'docs/crafts'
def read(name):
    with (docs/f'{name}-matrix.csv').open(encoding='utf-8') as f:
        return list(csv.DictReader(f))
recipes=read('recipe')
actions=read('interaction')
assert [r['number'] for r in recipes]==[f'{n:02d}' for n in range(1,118)]
assert [r['number'] for r in actions]==[f'I{n:02d}' for n in range(1,48)]
assert all(all(r.values()) for r in recipes+actions)
assert Counter(r['issue'] for r in recipes)=={'281':33,'282':28,'283':28,'285':6,'286':12,'287':10}
assert Counter(r['issue'] for r in actions)=={'284':2,'285':5,'286':10,'287':9,'288':8,'289':13}
assert len({r['registered_id'] for r in recipes})==117
identities=set(); variants=set()
for r in recipes:
    n=int(r['number'])
    ident=('potion:'+r['registered_id']) if n>=108 else re.search(r'(?:minecraft|riftstrata):[\w/]+',r['result'])[0]
    identities.add(ident)
    variants.add(ident+f' (mark {n})' if 76<=n<=87 else ident)
assert len(identities)==104 and len(variants)==105
native_files=list((root/'src/main/resources/data/riftstrata/recipes').rglob('*.json'))
assert len(native_files)==108, len(native_files)
print('117 approved routes (30 retained, 87 added), 47 distinct approved interactions.')
print('104 product registry identities, 105 variants counting the distinct armor marks; 108 native JSON files include three preexisting Long Night recipes, plus 10 approved base-brewing routes and 2 manual salvage routes outside JSON.')
print('Status counts:',Counter(r['status'] for r in recipes),Counter(r['status'] for r in actions))
