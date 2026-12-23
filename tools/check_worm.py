"""Verify archived single-player encounter logs and the release archive."""
from pathlib import Path
import hashlib,re,subprocess
root=Path(__file__).resolve().parents[1]
archive="d6caa6873c7dd2d543c432cbacbc33200820e1e88a8578a9cddbed5e440e40b0"
folder="evidence/v0.5.0/"
def archived(path):
    return subprocess.check_output(["git","show",f"{archive}:{path}"],cwd=root)
historical_jars=[p for p in subprocess.check_output(["git","ls-tree","-r","--name-only",archive,"--","artifacts"],cwd=root).decode().splitlines() if p.endswith("-0.5.0.jar")]
assert len(historical_jars)==1
assert hashlib.sha256(archived(historical_jars[0])).hexdigest()=='25bbf2a0c3117e8d2b095e0c3cadc2ebede45c0a320392da450ef1a4338a21f4'
for mode,total in [('normal',67),('hard',72)]:
    log=archived(folder+mode+'.log').decode('utf-8')
    assert all(s in log for s in ('WORM_SUMMON','WORM_EVADE','WORM_PICKUP','All dimensions are saved'))
    trace=[tuple(map(int,r)) for r in re.findall(r'WORM t=(\d+) parts=(\d+) spit=(\d+) hp10=(\d+)',log)]
    assert [t for t,*_ in trace]==list(range(40,961,40))
    assert all(n==total-(t>340)-(t>560)-2*(t>900) for t,n,_,_ in trace)
    assert min(r[3] for r in trace)<200
    assert ('WORM_DEFLECT' in log)==(mode=='hard')
    assert all(f'CHAIN heads={h} bodies={b} tails={h}' in log for h,b in [(2,total-5),(3,total-8),(3,total-10)])
    print('PASS',mode,total,'segments, two splits, isolated head removal, contact/HP and final loot')
restore=archived(folder+'reload.log').decode('utf-8')
assert 'WORM_RESTORED' in restore and 'All dimensions are saved' in restore
print('PASS standalone reload after GLFW failure; original archived evidence only')
