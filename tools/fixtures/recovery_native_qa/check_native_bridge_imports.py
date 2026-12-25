"""Fast preflight for the recovered world.reshape bridge imports; javac remains authoritative."""
from pathlib import Path
import argparse,re,subprocess
ROOT=Path(__file__).resolve().parents[3]
MASK=re.compile(r'//[^\n]*|/\*[\s\S]*?\*/|"(?:\\.|[^"\\])*"|\x27(?:\\.|[^\x27\\])*\x27')
def preflight(source):
    base=source/'src/main/java/dev/riftstrata';bridge='dev.riftstrata.world.reshape'
    names={f.stem for f in (base/'world/reshape').glob('*.java')};assert names,'missing reshape package'
    symbols=re.compile(r'(?<![\w.])('+'|'.join(map(re.escape,sorted(names)))+r')\b');issues=[]
    for f in sorted(base.rglob('*.java')):
        code=MASK.sub(' ',f.read_text());pkg=re.search(r'^package\s+([\w.]+);',code,re.M)
        if not pkg or pkg[1]==bridge:continue
        imports=set(re.findall(r'^import\s+([\w.*]+);',code,re.M))
        if bridge+'.*' in imports:continue
        for name in sorted(set(symbols.findall(code))):
            if bridge+'.'+name not in imports:issues.append(f'{f.relative_to(source)}: missing {bridge}.{name}')
    return issues
if __name__=='__main__':
    args=argparse.ArgumentParser();args.add_argument('--source',type=Path,default=ROOT);a=args.parse_args();problems=preflight(a.source)
    print(*problems,sep='\n');print('cross-package native symbols:',len(problems),'potential missing imports; full javac still required');raise SystemExit(bool(problems))
