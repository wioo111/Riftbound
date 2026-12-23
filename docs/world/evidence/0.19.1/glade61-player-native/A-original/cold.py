import json,sys
from pathlib import Path
D=Path(__file__).resolve().parent;R=D.parent
sys.path.insert(0,str(R/'qa-landform61-guard-worker/glade-fallback/rotated'))
import run as rot
b=rot.batch
seed=12001; site=('glade',seed,31,-126,505,64,-2010,0)
def arm(w):
    assert b.seed(w)==seed and not b.force(w)
    return rot.inspect(site,w)
def compare(a,b):
    assert a['full_chunks']==b['full_chunks']==9 and not a['qualified'] and b['qualified']
    q=b['observed']; assert q['origin']==[502,64,-2010] and q['turn']==1 and q['native_six_hosts']
    A=a['typed_center']; B=b['typed_center']; assert A.keys()==B.keys()
    footprint=q['typed_footprint']; assert len(footprint)==30 and all(A[k]['Name'] in rot.batch.AIR and B[k]==v for k,v in footprint.items())
    extra={k:[A[k],B[k]] for k in A if A[k]!=B[k] and k not in footprint}
    return dict(qualified=not extra,shape_changed=30,unchanged_rest=not extra,typed_extra_delta=extra,actual=q)
if __name__=='__main__':
    args=[arm(Path(n)) for n in sys.argv[1:]]
    result=compare(*args) if len(args)==2 else args[0]
    print(json.dumps(result,indent=2)); raise SystemExit(int(len(args)==2 and not result['qualified']))
