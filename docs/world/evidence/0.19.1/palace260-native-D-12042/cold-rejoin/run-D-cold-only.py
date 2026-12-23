#!/usr/bin/env python3
"""D palace cold only. Exact immutable actual warm save; no fresh reroll or player positioning."""
from pathlib import Path
import argparse,hashlib,os,sys,subprocess,time
a=argparse.ArgumentParser()
a.add_argument("--verify-only",action="store_true",help="checks every exact input hash, launches no game")
a.add_argument("--port",type=int,default=25731)
args=a.parse_args()
here=Path(__file__).resolve().parent
root=here.parents[2]
base=here.parent.parent
runner=here.parent/"run-palace-v3.py"
prod=root/"qa-integrated-20261223/offline-2767b1f8-full/riftstrata-0.19.1-candidate-complete.jar"
fixture=here/"NEVER-SHIP-palace-loot260-v4.jar"
donor=here.parent/"runtime-20261223-024009/Wild275Synthetic"
warm=donor.parent/"native.log"
warmTerminal=here/"native-terminal-palace-fresh-D-20261223-024009.log"
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
expected={"product":"12042c9763970c7010fe7d2fe923329f1ea45f0f7e8703c567d734a3ce7c749b","fixture":"462080c5f2263aaeed1f05b78509ac559a63d931aa0f40561925c2116175095b","runner":"5f27a287b2b7e197f361a4f6a5b2fa2c9cf19d1de1d27deaff198f8e6a3d3ebb","warm":"844b27908cfeed4d9d398fab1c84e603068322868f4e5ea293714b027325ddde","warmTerminal":"d19cb44c3bd5a54dc10a67edebb06d8a92c3f6f754167c5189fdd1dc812286bd","player":"49e7454b95923df558546c0408d4620c031c44688acce03e03f481fb0db9525f","donorTree":"e695431b1587145d7733c765ff29384f409a151dff8b7796ea0c7c6af03b9522"}
def tree():
    files=[q for q in sorted(donor.rglob("*")) if q.is_file() and q.name!="session.lock"]
    digest=hashlib.sha256("".join(sha(q)+"  "+q.relative_to(donor).as_posix()+"\n" for q in files).encode()).hexdigest()
    return len(files),digest
assert sha(prod)==expected["product"] and sha(fixture)==expected["fixture"] and sha(runner)==expected["runner"]
assert sha(warm)==expected["warm"] and sha(warmTerminal)==expected["warmTerminal"]
assert "LOG_SHA "+expected["warm"] in warmTerminal.read_text() and "EXIT 0" in warmTerminal.read_text()
assert "reason=nativeFullRoundTripWithDrownedHeart mode=palace-fresh-D desiredDrownedHeart=true" in warm.read_text() and "All dimensions are saved" in warm.read_text()
assert sha(donor/"playerdata/6b458fee-ded2-4a59-80be-c3617df4e275.dat")==expected["player"]
assert tree()==(42,expected["donorTree"])
print("EXACT_COLD_INPUTS_VERIFIED",expected,"donorFiles",42,flush=True)
if args.verify_only:
    print("VERIFY_ONLY_NO_GAME",flush=True);sys.exit(0)
def mem():return int(next(l.split()[1] for l in Path("/proc/meminfo").read_text().splitlines() if l.startswith("MemAvailable:")))
m1=mem();time.sleep(2);m2=mem()
print("COLD_GATE_KIB",m1,m2,flush=True)
if min(m1,m2)<4400000:print("NO_START_GATE",flush=True);sys.exit(2)
env=os.environ.copy()
for name in ("WILD_QA_FAR_RIFT_SOURCE","WILD_QA_INITIAL_PLAYER_POS"):env.pop(name,None)
env.update(BELL_QA_SHA=expected["product"],WILD_QA_SUITE="palace-fresh-D:cold",WILD_QA_SEED="2029",WILD_QA_PORT=str(args.port))
cmd=[sys.executable,str(runner),str(prod),"2400",str(fixture),str(donor)]
status=subprocess.run(cmd,env=env,cwd=root).returncode
assert tree()==(42,expected["donorTree"]),"original warm donor changed"
print("ORIGINAL_DONOR_POST_COLD_TREE_UNCHANGED",expected["donorTree"],flush=True)
sys.exit(status)
