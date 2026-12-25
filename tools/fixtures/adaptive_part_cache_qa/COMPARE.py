#!/usr/bin/env python3
"""Independent raw readback paired controlled native cache receipt, not a gameplay benchmark."""
import argparse,json,re,zipfile
from pathlib import Path
from RUN import sha,tree,log_audit,cold_world,source_pins,IDENTITY,DIMS,SEED
def exact_package_delta(a,b):
    prefix='dev/riftstrata/world/reshape/AdaptiveSurfacePiece'
    required={prefix+'.class',prefix+'$Geometry.class',prefix+'$CompositeEntry.class'}
    added={prefix+'$LocalComposite.class',prefix+'$PartEntry.class'}
    with zipfile.ZipFile(a)as x,zipfile.ZipFile(b)as y:
        aa=set(x.namelist());bb=set(y.namelist())
        # Directory entries or member ZIP transport metadata are not source
        # bytes. All ordinary payloads, including embedded dependencies and
        # source assets, must remain byte-identical outside the exact classes.
        aa={n for n in aa if not n.endswith('/')};bb={n for n in bb if not n.endswith('/')}
        changed={n for n in aa&bb if x.read(n)!=y.read(n)}
        assert not aa-bb and bb-aa==added
        if 'META-INF/MANIFEST.MF'in changed:
            # Only timestamp values of the exact standard line are permitted.
            norm=lambda z:re.sub(br'(?mi)^Implementation-Timestamp: [^\r\n]+',b'Implementation-Timestamp: <build>',z)
            assert norm(x.read('META-INF/MANIFEST.MF'))==norm(y.read('META-INF/MANIFEST.MF'))
            changed.remove('META-INF/MANIFEST.MF')
        assert changed==required,(changed,required)
    return dict(changed=sorted(required),added=sorted(added),removed=[])
def compare(a,b,a_source,a_prod,b_source,b_prod):
    assert a['bind']['arm']=='A'and b['bind']['arm']=='B'
    match=('observer','observerManifest','observerMapped','java','forgeArgs','donor','donorTree','seed','heap','cpu','sourcePins')
    assert all(a['bind'][k]==b['bind'][k]for k in match)
    assert a['bind']['seed']==SEED and a['bind']['source']==a_source and b['bind']['source']==b_source
    assert a['bind']['production']==a_prod and b['bind']['production']==b_prod and a_prod!=b_prod and a_source!=b_source
    assert a['audit']['identity']==list(IDENTITY['A'])and b['audit']['identity']==list(IDENTITY['B'])
    aa=a['audit']['summary'];bb=b['audit']['summary']
    return dict(scope='paired controlled native source-manager cohort only, not natural game memory/client/TPS',
                before=aa,after=bb,actualSourceRows=[a['audit']['identity'][0],b['audit']['identity'][0]],
                retainedHeapDifference=bb['retainedHeap']-aa['retainedHeap'],growthHeapDifference=bb['deltaHeap']-aa['deltaHeap'],
                retainedRSSDifference=bb['retainedRSS']-aa['retainedRSS'],growthRSSDifference=bb['deltaRSS']-aa['deltaRSS'],
                exactFixtureAndRuntimeEqual=True,cleanBoth=True)
def load(path,expected,arm):
    path=path.resolve(strict=True);assert sha(path)==expected
    r=json.loads(path.read_text());raw=path.parent/'native.log';world=path.parent/'AdaptiveCacheParityQA'
    assert r['passed']and r['clean']and r['javaExit']==0 and r['eof']and r['donorUnchanged']and set(r['dimensions'])==DIMS
    assert r['rawSHA']==sha(raw)and r['worldFiles']==tree(world)and r['coldAfter']==cold_world(world)==r['coldBefore']
    assert r['coldAfter']['seed']==SEED and not any(r['coldAfter']['forced'].values())and r['coldAfter']['slots']==dict(checked=867,present=[],allAbsent=True)
    actual=log_audit(raw,arm)
    # JSON receipt converts Python tuples to lists; normalize only representation.
    assert actual['passed']and json.loads(json.dumps(actual))==r['audit']
    return r
def main():
    p=argparse.ArgumentParser()
    for arm in ('a','b'):
        p.add_argument('--'+arm,type=Path,required=True)
        for name in ('sha','source','production'):p.add_argument('--'+arm+'-'+name,required=True)
    p.add_argument('--a-package',type=Path,required=True);p.add_argument('--b-package',type=Path,required=True)
    x=p.parse_args();a=load(x.a,x.a_sha,'A');b=load(x.b,x.b_sha,'B')
    assert sha(x.a_package)==x.a_production and sha(x.b_package)==x.b_production
    assert source_pins(x.a_package)==a['bind']['sourcePins']==b['bind']['sourcePins']==source_pins(x.b_package)
    changes=exact_package_delta(x.a_package,x.b_package)
    result=compare(a,b,x.a_source,x.a_production,x.b_source,x.b_production)
    result.update(receipts=[x.a_sha,x.b_sha],exactPackageDelta=changes);print(json.dumps(result,indent=2))
if __name__=='__main__':main()
