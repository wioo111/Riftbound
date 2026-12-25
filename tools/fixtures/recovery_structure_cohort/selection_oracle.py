"""Independent fixed region order, weighted member prefix, and terminal result audit."""
import json,re,zipfile,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parent.parent/'recovery_native_qa'))
from selection import cohort,JavaRandom,sha
FAMILIES={
 'BADLANDS':('wild_badlands_settlement','wild_badlands_settlement'),
 'LOST':('long_night_villages','long_night/lost_village'),
 'COURT':('ancient_waystations','ancient_waystation'),
 'MINE':('expansion_mine','expansion_mine'),
 'WRECK':('abyss_large_wrecks','abyss/large_wreck'),
 'CITY':('abyss_trench','abyss_trench'),
 'CRIMSON':('crimson_nest','crimson_nest'),
 'FAR_RIFT':('far_rift_collapsed_palace','far_rift/sites/collapsed_palace')}
def roots(package,family,index):
    row=cohort(index);seed=row['seed'];cx,cz=row['placementRegionCenter'];setid,target=FAMILIES[family]
    with zipfile.ZipFile(package)as z:cfg=json.loads(z.read('data/riftstrata/worldgen/structure_set/'+setid+'.json'))
    assert any(e['structure']=='riftstrata:'+target for e in cfg['structures'])
    p=cfg['placement'];assert p['type']=='minecraft:random_spread' and p.get('spread_type','linear')=='linear'
    spacing,separation,salt=p['spacing'],p['separation'],p['salt'];out=[]
    for d in range(9):
        for x in range(cx-d,cx+d+1):
            for z in range(cz-d,cz+d+1):
                if max(abs(x-cx),abs(z-cz))!=d:continue
                r=JavaRandom(seed+x*341873128712+z*132897987541+salt)
                out.append((x*spacing+r.below(spacing-separation),z*spacing+r.below(spacing-separation)))
    assert len(out)==len(set(out))==289
    return out,cfg['structures'],'riftstrata:'+target
def members_order(entries,seed,root):
    if len(entries)==1:return [entries[0]['structure']]
    r=JavaRandom(seed);a,b=r.long(),r.long();r=JavaRandom(root[0]*a ^ root[1]*b ^ seed)
    entries=list(entries);result=[]
    while entries:
        n=r.below(sum(e['weight'] for e in entries))
        for i,e in enumerate(entries):
            n-=e['weight']
            if n<0:result.append(entries.pop(i)['structure']);break
    return result
def parse(package,family,index,lines):
    desired,members,target=roots(package,family,index);seed=cohort(index)['seed']
    rows=[];hosts=[];selected=[];actual=[];fixed=[];results=[];foot=[];native=[]
    for line in lines:
        line=line.split('STRUCTURE_COHORT ',1)[-1].strip()
        if m:=re.fullmatch(r'CANDIDATE i=(\d+) root=(-?\d+),(-?\d+) placement=(true|false)',line):
            assert not selected and not results
            q=(int(m[2]),int(m[3]));assert int(m[1])==len(rows)+1 and len(rows)<289 and q==desired[len(rows)]
            if rows and rows[-1][1]:assert hosts and hosts[-1][0]==rows[-1][0]
            rows.append((q,m[4]=='true'))
        elif m:=re.fullmatch(r'HOST root=(-?\d+),(-?\d+) holders=\[(.*?)\] members=\[(.*?)\] probe=(CLEAR|CONFLICT|UNKNOWN) result=(YES|NO|UNKNOWN)',line):
            q=(int(m[1]),int(m[2]));assert rows and rows[-1]==(q,True) and not selected and not results and (not hosts or hosts[-1][0]!=q)
            h=m[6]
            if h!='UNKNOWN':assert m[3] and '<unbound>' not in m[3] and m[4]==('true' if h=='YES' else 'false') and m[5]=='CLEAR'
            hosts.append((q,h))
        elif m:=re.fullmatch(r'FIRST_TARGET_HOST root=(-?\d+),(-?\d+) target=(\S+) noReplacement=true',line):
            q=(int(m[1]),int(m[2]));assert not selected and m[3]==target and hosts[-1]==(q,'YES') and rows[-1][0]==q
            selected.append(q)
        elif m:=re.fullmatch(r'NATIVE_MEMBER root=(-?\d+),(-?\d+) id=(\S+) valid=(true|false)',line):
            q=(int(m[1]),int(m[2]));assert selected==[q] and not any(v for _,v in actual)
            order=members_order(members,seed,q);assert len(actual)<len(order) and m[3]==order[len(actual)]
            actual.append((m[3],m[4]=='true'))
        elif m:=re.fullmatch(r'FIXED_ROOT root=(-?\d+),(-?\d+)',line):fixed.append((int(m[1]),int(m[2])))
        elif m:=re.fullmatch(r'FOOTPRINT chunk=(-?\d+),(-?\d+)',line):foot.append((int(m[1]),int(m[2])))
        elif m:=re.fullmatch(r'DETACHED_NATIVE root=(-?\d+),(-?\d+) member=(\S+) pieces=(\d+) digest=([a-f0-9]{64})',line):
            native.append(((int(m[1]),int(m[2])),m[3],int(m[4]),m[5]))
        elif m:=re.fullmatch(r'RESULT outcome=(NO_HOST|HOST_UNKNOWN|NATIVE_INVALID|OTHER_MEMBER|DETACHED_TARGET) examined=(\d+) noReplacement=true',line):results.append((m[1],int(m[2])))
        elif line.startswith(('CANDIDATE ','HOST ','FIRST_TARGET_HOST ','NATIVE_MEMBER ','FIXED_ROOT ','FOOTPRINT ','DETACHED_NATIVE ','RESULT ')):
            raise AssertionError('malformed '+line)
    assert len(results)==1 and results[0][1]==len(rows)
    assert rows and [q for q,p in rows if p]==[q for q,h in hosts]
    end=rows[-1][0];outcome=results[0][0]
    assert len(foot)==len(set(foot))<=289 and all(max(abs(x-end[0]),abs(z-end[1]))<=8 for x,z in foot)
    if outcome=='NO_HOST':
        assert len(rows)==289 and all(h=='NO' for _,h in hosts) and not selected and not fixed and not actual and not native and not foot
    elif outcome=='HOST_UNKNOWN':
        assert hosts[-1]==(end,'UNKNOWN') and all(h=='NO' for _,h in hosts[:-1]) and fixed==[end] and not selected and not actual and not native and foot==[end]
    else:
        assert selected==fixed==[end] and hosts[-1]==(end,'YES') and all(h=='NO' for _,h in hosts[:-1]) and end in foot
        if outcome=='NATIVE_INVALID':assert len(actual)==len(members) and not any(v for _,v in actual) and not native and foot==[end]
        else:
            assert actual and actual[-1][1] and len(native)==1 and native[0][0]==end and native[0][1]==actual[-1][0]
            assert (native[0][1]==target)==(outcome=='DETACHED_TARGET') and native[0][2]>0
    return dict(outcome=outcome,examined=len(rows),root=list(fixed[0]) if fixed else None,footprint=sorted(foot),
        member=native[0][1] if native else None,pieces=native[0][2] if native else None,digest=native[0][3] if native else None,candidates=rows,hosts=hosts,nativeMembers=actual)
