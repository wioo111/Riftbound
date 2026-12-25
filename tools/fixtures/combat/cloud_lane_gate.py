"""QA wrapper's actual exclusive combat-lane authorization. Never use for performance.
Only checks a live cloud allocation; this code does not create or grant one.
"""
from pathlib import Path
import fcntl,hashlib,json,os,re,subprocess,sys

def need(ok,why):
    if not ok:raise ValueError(why)

def locked(path):
    if not path.is_file() or path.is_symlink():return False
    with path.open('rb')as f:
        try:fcntl.flock(f,fcntl.LOCK_EX|fcntl.LOCK_NB)
        except BlockingIOError:return True
        else:fcntl.flock(f,fcntl.LOCK_UN);return False

def verify_cloud_slot(workspace,isolated):
    need(sys.platform.startswith('linux'),'cloud Linux only')
    root=workspace.resolve(strict=True)/'worktrees/qa/.local/recovery-toolchain/cloud-lanes'
    if not isolated:
        need(not any(locked(root/(lane+'.lock'))for lane in ('combat','validation')),'exclusive-performance/sole-Java test cannot overlap an assigned lane')
        need(subprocess.run(['pgrep','-x','java'],stdout=subprocess.DEVNULL).returncode==1,'single cloud JVM lease')
        return dict(mode='sole',cpu=sorted(os.sched_getaffinity(0)),nonPerformance=True)
    need(os.environ.get('RIFT_QA_LANE')=='combat'and os.sched_getaffinity(0)=={0,1,2},'exact allocated combat CPU affinity required')
    lock=Path(os.environ.get('RIFT_QA_LANE_LOCK',''));inp=Path(os.environ.get('RIFT_QA_LANE_INPUT',''))
    need(lock.is_file()and not lock.is_symlink()and lock.resolve(strict=True)==root/'combat.lock','actual QA allocation lock must be exact cloud checkout path')
    need(inp.is_file()and not inp.is_symlink()and inp.parent.resolve(strict=True)==root and re.fullmatch(r'[a-z0-9][a-z0-9-]{3,119}\.input\.json',inp.name),'actual QA allocation input must be exact cloud checkout path')
    need(not inp.with_name(inp.name.replace('.input.json','.receipt.json')).exists(),'allocated run has already completed')
    data=json.loads(inp.read_bytes());need(data.get('lane')=='combat'and data.get('cpu')==[0,1,2]and data.get('exclusivePerformance')is False,'actual non-performance allocation')
    need(data.get('guardDiskFloor')==5*1024**3 and data.get('guardDiskCushion')>=128*1024**2 and data.get('guardMinimumMemAvailable')>=1536*1024**2,'QA allocation resource guard')
    args=data.get('argv',[]);pcs=[i for i,v in enumerate(args)if Path(v).name==Path(sys.argv[0]).name and Path(v).resolve()==Path(sys.argv[0]).resolve()]
    need(len(pcs)==1 and args[pcs[0]+1:]==sys.argv[1:],'actual allocated command must match this exact runner')
    # Independent descriptor: a free lock means this is not a currently held
    # wrapper allocation. The watcher owns the original exclusive descriptor.
    need(locked(lock),'QA allocation lock is not currently held')
    return dict(mode='combat',cpu=[0,1,2],nonPerformance=True,allocationSHA=hashlib.sha256(inp.read_bytes()).hexdigest(),allocationID=inp.name.removesuffix('.input.json'))
