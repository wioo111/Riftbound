"""Two explicitly allocated cloud-only, non-performance measurement lanes; same machine, separate CPU affinities."""
import argparse,fcntl,hashlib,json,os,re,resource,shutil,signal,subprocess,sys,time
from pathlib import Path
from restore_toolchain import WORK,ROOT
FLOOR=5*1024**3
CORES={'combat':{0,1,2},'validation':{3,4,5,6}}
def memory():return int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])*1024
def dump(p,data):p.write_text(json.dumps(data,indent=2)+'\n')
def main():
    p=argparse.ArgumentParser();p.add_argument('--lane',required=True,choices=CORES);p.add_argument('--id',required=True);p.add_argument('command',nargs=argparse.REMAINDER);a=p.parse_args()
    if a.command[:1]==['--']:a.command=a.command[1:]
    assert re.fullmatch(r'[a-z0-9][a-z0-9-]{3,119}',a.id)and a.command and sys.platform.startswith('linux')
    assert CORES[a.lane]<=os.sched_getaffinity(0) and memory()>=int(3.5*1024**3)
    assert shutil.disk_usage(WORK).free>FLOOR+(256 if a.lane=='combat'else 384)*1024**2
    # All active launchers use the same checkout-specific persistent locks;
    # lookup via pgrep alone cannot see a sibling shell's Linux PID namespace.
    locks=WORK/'cloud-lanes';locks.mkdir(exist_ok=True);key=locks/(a.lane+'.lock')
    with key.open('a+b') as f:
        fcntl.flock(f,fcntl.LOCK_EX|fcntl.LOCK_NB)
        assert fcntl.fcntl(f,fcntl.F_GETFD)>=0
        src=(locks/(a.id+'.input.json'));final=locks/(a.id+'.receipt.json')
        assert not src.exists() and not final.exists()
        cmd=a.command;assert Path(cmd[0]).name in ('python','python3','bash') and not any(x in ('-c','-m')for x in cmd[1:3])
        os.sched_setaffinity(0,CORES[a.lane]);aff=sorted(os.sched_getaffinity(0));assert aff==sorted(CORES[a.lane])
        env={**os.environ,'RIFT_QA_LANE':a.lane,'RIFT_QA_LANE_LOCK':str(key),'RIFT_QA_LANE_INPUT':str(src)}
        begin=dict(lane=a.lane,cpu=aff,exclusivePerformance=False,argv=cmd,guardDiskFloor=FLOOR,guardDiskCushion=128*1024**2,guardMinimumMemAvailable=1536*1024**2,utc=time.time())
        dump(src,begin); proc=subprocess.Popen(cmd,env=env,start_new_session=True);lowDisk=shutil.disk_usage(WORK).free;lowMem=memory();why=None;stop=None
        try:
            while proc.poll() is None:
                d=shutil.disk_usage(WORK).free;m=memory();lowDisk=min(lowDisk,d);lowMem=min(lowMem,m)
                if not why and (d<FLOOR+128*1024**2 or m<1536*1024**2):
                    why='disk'if d<FLOOR+128*1024**2 else'memory';stop=time.monotonic();os.killpg(proc.pid,signal.SIGINT)
                if stop and time.monotonic()-stop>6:os.killpg(proc.pid,signal.SIGTERM)
                if stop and time.monotonic()-stop>15:os.killpg(proc.pid,signal.SIGKILL)
                time.sleep(.2)
        except BaseException:
            if proc.poll()is None:
                os.killpg(proc.pid,signal.SIGTERM)
                try:proc.wait(timeout=10)
                except subprocess.TimeoutExpired:os.killpg(proc.pid,signal.SIGKILL)
            raise
        finally:
            rc=proc.wait();dump(final,dict(inputSHA=hashlib.sha256(src.read_bytes()).hexdigest(),code=rc,guardStop=why,minFreeBytes=lowDisk,minAvailableMemoryBytes=lowMem,utc=time.time(),nonPerformance=True))
        return rc if rc>=0 else 128-rc
if __name__=='__main__':raise SystemExit(main())
