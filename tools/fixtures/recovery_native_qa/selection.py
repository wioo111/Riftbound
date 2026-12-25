"""Recovered independent native selection oracle. No Minecraft or result fabrication."""
import hashlib,json,re,zipfile
from pathlib import Path
D=Path(__file__).resolve().parent
MANIFEST_SHA='8197f2102c1c4c198ea71ad720b0cb93f7ab5d6a0a946269d40385687df9658f'
def sha(p):
    with Path(p).open('rb')as f:return hashlib.file_digest(f,'sha256').hexdigest()
def cohort(index):
    path=D/'unbiased_cohort_v1.json';assert sha(path)==MANIFEST_SHA
    m=json.loads(path.read_text());row=m['rows'][index]
    dig=hashlib.sha256((m['domain']+'|'+str(index)).encode()).digest()
    assert row==dict(index=index,sha256=dig.hex(),seed=int.from_bytes(dig[:8],'big',signed=True),placementRegionCenter=[int.from_bytes(dig[8:12],'big')%33-16,int.from_bytes(dig[12:16],'big')%33-16])
    return row
class JavaRandom:
    def __init__(self,seed):self.seed=(seed^0x5deece66d)&((1<<48)-1)
    def next(self,bits):self.seed=(self.seed*0x5deece66d+11)&((1<<48)-1);return self.seed>>(48-bits)
    def below(self,n):
        assert n>0
        if n&(n-1)==0:return n*self.next(31)>>31
        while True:
            bits=self.next(31);v=bits%n
            if bits-v+n-1<1<<31:return v
    def long(self):
        def signed(v):return v if v<1<<31 else v-(1<<32)
        return (signed(self.next(32))<<32)+signed(self.next(32))
def roots(package,index):
    row=cohort(index);seed=row['seed'];cx,cz=row['placementRegionCenter']
    with zipfile.ZipFile(package)as jar:
        cfg=json.loads(jar.read('data/riftstrata/worldgen/structure_set/wild_badlands_settlement.json'))
    assert cfg['structures']==[dict(structure='riftstrata:wild_badlands_settlement',weight=1)]
    p=cfg['placement'];assert p['type']=='minecraft:random_spread' and p.get('spread_type','linear')=='linear'
    assert (p['spacing'],p['separation'],p['salt'])==(48,20,25701337)
    assert p.get('exclusion_zone')==dict(other_set='minecraft:villages',chunk_count=7)
    out=[]
    for r in range(9):
        for x in range(cx-r,cx+r+1):
            for z in range(cz-r,cz+r+1):
                if max(abs(x-cx),abs(z-cz))!=r:continue
                rand=JavaRandom(seed+x*341873128712+z*132897987541+p['salt'])
                out.append((x*48+rand.below(28),z*48+rand.below(28)))
    assert len(out)==len(set(out))==289
    return out
CAND=re.compile(r'RECOVERY_QA CANDIDATE i=(\d+) root=(-?\d+),(-?\d+) placement=(true|false) biome=(true|false) surfaceY=(-?\d+)$')
FIRST=re.compile(r'RECOVERY_QA FIRST_ELIGIBLE root=(-?\d+),(-?\d+) noReplacement=true$')
def verify_prefix(package,index,lines):
    wanted=roots(package,index);rows=[];selected=[];terminal=[]
    for line in lines:
        if 'RECOVERY_QA CANDIDATE 'in line:
            m=CAND.search(line)
            if not m:return dict(exact=False,reason='malformed candidate')
            i=int(m[1]);q=(int(m[2]),int(m[3]))
            if i!=len(rows)or i>=289 or q!=wanted[i]or selected:return dict(exact=False,reason='candidate order or substitution')
            rows.append((q,m[4]=='true',m[5]=='true',int(m[6])))
        elif 'RECOVERY_QA FIRST_ELIGIBLE 'in line:
            m=FIRST.search(line)
            if not m:return dict(exact=False,reason='malformed selected root')
            selected.append((int(m[1]),int(m[2])))
        elif 'RECOVERY_QA DETACHED 'in line or 'RECOVERY_QA SELECTED_HOLD 'in line or 'RECOVERY_QA NO_ELIGIBLE 'in line:
            terminal.append(line)
    eligible=[q for q,p,b,_ in rows if p and b]
    exact=len(terminal)==1 and ((len(selected)==1 and eligible==selected and rows[-1][0]==selected[0] and 'NO_ELIGIBLE'not in terminal[0])or(not selected and not eligible and len(rows)==289 and 'NO_ELIGIBLE'in terminal[0]))
    return dict(exact=bool(exact),examined=len(rows),selected=list(selected[0])if len(selected)==1 else None,terminal=terminal,rows=rows)
