"""Read real resource identifiers from every packaged native structure palette, preserving namespaces."""
from pathlib import Path
import argparse,collections,gzip,json,re,sys,zipfile
from restore_toolchain import WORK,digest
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'world'))
from check_abyss import nbt_lite
ID=re.compile(r'[a-z0-9_.-]+:[a-z0-9/._-]+')
def main():
    p=argparse.ArgumentParser();p.add_argument('--official',required=True,type=Path);p.add_argument('--receipt-sha',required=True);p.add_argument('--output',required=True,type=Path);a=p.parse_args()
    r=a.official.resolve(strict=True);o=a.output.resolve();assert r.is_relative_to(WORK.resolve())and o.is_relative_to(WORK.resolve())and not o.exists() and digest(r)==a.receipt_sha
    rec=json.loads(r.read_bytes());jar=r.parent/'private-complete.jar';assert rec['ship'] is False and digest(jar)==rec['production']
    failures=[];allRows=0;roots={};counts=collections.Counter()
    with zipfile.ZipFile(jar)as z:
        for n in z.namelist():
            if not n.startswith('data/')or not n.endswith('.nbt'):continue
            doc=nbt_lite(gzip.decompress(z.read(n)));pals=doc['palettes']if 'palettes'in doc else [doc['palette']]if 'palette'in doc else None
            if pals is None:
                if '/structures/'in n:failures.append(dict(file=n,reason='native structure has no valid palette'))
                counts['non-paletted-data-nbt']+=1;continue
            kind='native-structure'if '/structures/'in n else 'other-data-nbt-with-palette'
            counts[kind]+=1
            roots[n]=dict(kind=kind,lists=len(pals),entries=sum(map(len,pals)));allRows+=roots[n]['entries']
            for i,pal in enumerate(pals):
                for j,state in enumerate(pal):
                    v=state.get('Name');q=v if isinstance(v,str)and ':' in v else 'minecraft:'+v if isinstance(v,str) else ''
                    if not ID.fullmatch(q):failures.append(dict(file=n,palette=i,index=j,unmodifiedName=v,reason='invalid Minecraft resource location'))
    assert counts['native-structure']>0
    data=dict(source=rec['sourceCommit'],receiptSHA=a.receipt_sha,production=rec['production'],totalPaletteEntries=allRows,files=roots,counts=dict(counts),invalid=failures,passed=not failures,scope='Format of every block resource location in real packaged data NBT palettes only; does not prove existence, natural spawning or world load.')
    with o.open('x')as f:json.dump(data,f,indent=2)
    print('NATIVE_PALETTES',dict(counts),allRows,failures)
    return 2 if failures else 0
if __name__=='__main__':raise SystemExit(main())
