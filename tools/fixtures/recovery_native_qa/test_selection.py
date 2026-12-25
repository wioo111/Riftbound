"""Independent source-model checks; no native claim."""
import json,tempfile,zipfile
from pathlib import Path
from selection import cohort,roots,verify_prefix
with tempfile.TemporaryDirectory()as d:
    p=Path(d)/'test.zip'
    with zipfile.ZipFile(p,'w')as z:z.writestr('data/riftstrata/worldgen/structure_set/wild_badlands_settlement.json',json.dumps(dict(structures=[dict(structure='riftstrata:wild_badlands_settlement',weight=1)],placement=dict(type='minecraft:random_spread',spacing=48,separation=20,salt=25701337,exclusion_zone=dict(other_set='minecraft:villages',chunk_count=7)))))
    for i in range(6):
        assert cohort(i)['index']==i
        rs=roots(p,i);x,z=rs[0]
        first=f'RECOVERY_QA CANDIDATE i=0 root={x},{z} placement=true biome=true surfaceY=64'
        done=[first,f'RECOVERY_QA FIRST_ELIGIBLE root={x},{z} noReplacement=true','RECOVERY_QA DETACHED digest=EXAMPLE_ONLY']
        assert verify_prefix(p,i,done)['exact']
        assert not verify_prefix(p,i,[first.replace('i=0','i=1'),*done[1:]])['exact']
        x2,z2=rs[1];assert not verify_prefix(p,i,done+[f'RECOVERY_QA CANDIDATE i=1 root={x2},{z2} placement=true biome=true surfaceY=64'])['exact']
        no=[f'RECOVERY_QA CANDIDATE i={j} root={x},{z} placement=true biome=false surfaceY=64'for j,(x,z)in enumerate(rs)]
        assert verify_prefix(p,i,no+['RECOVERY_QA NO_ELIGIBLE fixed289=true'])['exact']
print('PASS six valid positives, six no-result, twelve negative prefix/substitution model cases; no native execution')
