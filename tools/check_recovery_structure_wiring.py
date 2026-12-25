#!/usr/bin/env python3
"""Final generator guard for recovered adaptive world dispatch and native pools.

Only five exact reviewed historical JSON objects may be rewired with --apply.
Any other mismatch fails before any write. Source assets are never changed.
Use --verify-source-assets to require exact uncompressed archived source NBT.
"""
from pathlib import Path
import argparse,gzip,hashlib,json
R=Path(__file__).resolve().parents[1]
MANIFEST=Path(__file__).with_name('recovery_structure_wiring.json')
def validate(root,apply=False,strict_assets=False):
    m=json.loads(MANIFEST.read_text());assert m['format']==1
    data=root/'src/main/resources/data/riftstrata';world=data/'worldgen'
    pending={};fail=[]
    def read(path):
        try:return json.loads(path.read_text())
        except (OSError,ValueError) as exc:fail.append(f'{path.relative_to(data)}: {type(exc).__name__}');return None
    for key,expected in m['structures'].items():
        path=world/'structure'/f'{key}.json';actual=read(path)
        if actual==expected:continue
        if apply and key in m['legacy'] and actual==m['legacy'][key]:pending[path]=expected
        else:fail.append(f'structure/{key}: unexpected or historical dispatch')
    for key,expected in m['pools'].items():
        if read(world/'template_pool'/f'{key}.json')!=expected:fail.append(f'template_pool/{key}: changed weighted native roster/processor')
    for key,expected in m['sets'].items():
        actual=read(world/'structure_set'/f'{key}.json')
        if actual is None:continue
        normalized=dict(structures=actual.get('structures'),placement={k:v for k,v in actual.get('placement',{}).items()if k!='exclusion_zone'})
        if normalized!=expected:fail.append(f'structure_set/{key}: changed native placement/roster')
    for key,expected in m['sourceRawSHA256'].items():
        path=data/'structures'/f'{key}.nbt'
        try:
            if not path.is_file():raise FileNotFoundError(key)
            if strict_assets and hashlib.sha256(gzip.decompress(path.read_bytes())).hexdigest()!=expected:fail.append(f'structures/{key}: changed exact raw source NBT')
        except (OSError,EOFError):fail.append(f'structures/{key}: source missing/invalid')
    if fail:raise ValueError('; '.join(fail))
    for path,expected in pending.items():path.write_text(json.dumps(expected,ensure_ascii=False,indent=2)+'\n')
    return {'structures':len(m['structures']),'pools':len(m['pools']),'sets':len(m['sets']),
            'sourceAssets':len(m['sourceRawSHA256']),'exactSourceBytesChecked':strict_assets,'rewired':[str(p.relative_to(data))for p in pending]}
if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--root',type=Path,default=R);p.add_argument('--apply',action='store_true');p.add_argument('--verify-source-assets',action='store_true');a=p.parse_args()
    print(json.dumps(validate(a.root.resolve(),a.apply,a.verify_source_assets),indent=2))
