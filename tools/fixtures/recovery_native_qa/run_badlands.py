"""Ordered native fixed-root QA. A stage can only consume the exact original same-JAR receipts."""
import argparse,json,re,subprocess,sys
from pathlib import Path
from restore_toolchain import WORK,digest
D=Path(__file__).resolve().parent
def main():
    p=argparse.ArgumentParser();p.add_argument('--sole-java-slot',required=True);p.add_argument('--index',type=int,default=0,choices=range(6));p.add_argument('--profile-native',action='store_true');p.add_argument('--port',type=int,default=32252);p.add_argument('--through',choices=['detached','physical','cold'],default='cold');p.add_argument('--detached-spawn',type=Path);p.add_argument('--detached-spawn-sha');a=p.parse_args()
    assert re.fullmatch('[a-f0-9]{40}|[a-f0-9]{64}',a.sole_java_slot)and 1024<=a.port<=65533
    rev=a.sole_java_slot;O=WORK/('actual-'+rev[:12]);F=O/'official-receipt.json';r=json.loads(F.read_bytes());assert r['sourceCommit']==rev and not r['ship']
    D0=O/'observer-built';M=D0/'observer-manifest.json';m=json.loads(M.read_bytes());J=Path(json.loads((WORK/'jdk-receipt.json').read_bytes())['java_home'])/'bin/java'
    assert m['mapped']==r['mapped'] and m['javaSource']==digest(D/'NativeRecovery.java')
    pins=dict(java=(J,r['java']),production=(O/'private-complete.jar',r['production']),mapped=(O/'mapped.jar',r['mapped']),observer=(D0/'observer-srg.jar',m['observer']),**{'observer-manifest':(M,digest(M)),'official-receipt':(F,digest(F))})
    pre=('profile-'if a.profile_native else '')+('first-fixed-seed-' if a.index==0 else f'fixed-seed-{a.index}-');W=O/(pre+'authored-world.tsv');Wm=O/(pre+'authored-world.json')
    def call(args):subprocess.run([sys.executable,'-B',*map(str,args)],check=True)
    prior=None
    for idx,mode in enumerate(('detached','physical','cold')):
        run=O/(pre+mode);R=run/'receipt.json'
        bind=dict(source=rev,production=r['production'],mapped=r['mapped'],observer=m['observer'],index=a.index)
        if not R.exists():
            cmd=[D/'run.py','--confirmed-sole-java-slot','--workspace',WORK,'--runtime',run,'--forge',WORK/'forge-runtime','--source-sha',rev,'--mode',mode,'--index',a.index,'--port',a.port+idx,'--heap-mib',1280]
            # Keep the selected lineage, but profile only detached Structure.generate itself.
            # Physical and cold preserve the original unprofiled workload for matched comparisons.
            if a.profile_native and mode=='detached':cmd+=['--profile-native']
            if mode=='detached' and (a.detached_spawn is not None or a.detached_spawn_sha is not None):
                assert a.detached_spawn and a.detached_spawn_sha;cmd+=['--detached-spawn',a.detached_spawn,'--detached-spawn-sha',a.detached_spawn_sha]
            for name,(path,h)in pins.items():cmd+=['--'+name,path,'--'+name+'-sha',h]
            if prior:cmd+=['--prior',prior,'--prior-sha',digest(prior),'--witnesses',W,'--witnesses-sha',digest(W)]
            try:call(cmd)
            except subprocess.CalledProcessError:
                if mode=='physical' and R.is_file():
                    fr=json.loads(R.read_bytes())
                    if fr['clean']and not fr['passed'] and fr['witnessSHA']==digest(W)and fr['rawSHA']==digest(run/'native.log'):
                        out=run/'failed-independent-cold-anvil.json'
                        if not out.exists():
                            tmp=subprocess.run([sys.executable,'-B',str(D/'cold_readback.py'),'--diagnose-failed','--receipt',str(R),'--receipt-sha',digest(R),'--witnesses',str(W),'--witness-sha',digest(W),'--out',str(out)])
                            assert tmp.returncode==2 and out.exists()and json.loads(out.read_bytes())['passed']is False
                raise
        rr=json.loads(R.read_bytes());assert rr['mode']==mode and rr['passed'] and rr['clean'] and all(rr['bind'][k]==v for k,v in bind.items()) and rr['rawSHA']==digest(run/'native.log')
        print('VERIFIED_NATIVE_STAGE',mode,digest(R),rr.get('root'),flush=True)
        if mode=='detached':
            if not Wm.exists():call([WORK/('source-'+rev[:12])/'tools/generate_badlands_native_witnesses.py','--receipt',R,'--receipt-sha',digest(R),'--native-log',run/'native.log','--out',W,'--manifest',Wm])
            wm=json.loads(Wm.read_bytes());assert wm['descriptor']['receiptSHA']==digest(R)and wm['tsvSHA']==digest(W)
        else:
            out=run/'closed-anvil-readback.json'
            if not out.exists():call([D/'cold_readback.py','--receipt',R,'--receipt-sha',digest(R),'--witnesses',W,'--witness-sha',digest(W),'--out',out])
            read=json.loads(out.read_bytes());assert read['passed']and read['nativeReceiptSHA']==digest(R)and read['witnessSHA']==digest(W)
        if mode==a.through:break
        prior=R
if __name__=='__main__':main()
