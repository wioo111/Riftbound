#!/usr/bin/env python3
"""Strict evaluator of real raw native evidence; no server start and no product mutation."""
import sys,re,json,hashlib,pathlib,zipfile
p=pathlib.Path(sys.argv[1]).resolve(strict=True)
terminal=pathlib.Path(sys.argv[2]).resolve(strict=True)
raw=(p/"native.log").read_text(errors="replace")
run=terminal.read_text(errors="replace")
sha=lambda q: hashlib.sha256(q.read_bytes()).hexdigest()
expectedProd="07a71bb5f3f1050e5a4b13d45b7ff35d4d509ad5ee8cc9c5f0f6d177459e8b56"
expectedFixture="dc10f3e6b3a3d6d289f21ecae88f9d7d72581bb917e1a40cbf8c7c5c17de0cb3"
mods={q.name:sha(q) for q in (p/"mods").glob("*.jar")}
proven=list(re.finditer(r"NIGHT275_SPECIAL CASE_RESULT name=(\S+) status=(PASS|HOLD) detail=(.*?) realPlayerTicks=(\d+) hp=([0-9.]+) nativeMob=(\S+)",raw))
cases={
"mimic_sound":(r"nativeMimicSoundPackets=[1-9]\d* actionbarPackets=0 actualLOS=false",),
"shrieker_call":(r"preTargets=0 recruited=3 newMonsters=0 woolBlocked=true blockedTargetNull=true unblockedEligible=[34]",),
"coffin_fire":(r"frontalNativeSwordRejected=true actualFlintFire=true nativeFireDamage=true recovery=[1-9]\d*",),
"wraith_silver":(r"actualSilverProjectileHit=true visibility=true fleeTicks=[1-9]\d*",),
"wraith_salt":(r"actualSaltImpact=true fleeTicks=[1-9]\d* actualSlow=true visible=true",),
}
results=[]
for m in proven:
 name,status,detail,ticks,hp,mob=m.groups()
 results.append({"case":name,"status":status,"detail":detail,"playerTicks":int(ticks),"hp":float(hp),"mobUUID":mob,"strictDetail":name in cases and all(re.search(k,detail) for k in cases[name])})
expectedNames=list(cases)
dims=set(re.findall(r"ThreadedAnvilChunkStorage \(([^)]+)\): All chunks are saved",raw))
stop="Stopping server" in raw and "All dimensions are saved" in raw
normalExit=bool(re.search(r"^EXIT 0$",run,re.M)) and bool(re.search(r"^LOG_SHA "+sha(p/"native.log")+r"$",run,re.M))
result={"scope":"controlled actual Forge dedicated server, no natural spawn/no GUI claims","productExpected":expectedProd,"fixtureExpected":expectedFixture,"actualMods":mods,"logSHA256":sha(p/"native.log"),"runnerTerminalSHA256":sha(terminal),"rawNormalStop":stop,"normalExit":normalExit,"savedDimensionLines":sorted(dims),"cases":results}
result["pass"]=(set(mods.values())=={expectedProd,expectedFixture} and normalExit and stop and len(dims)>=4 and [x["case"] for x in results]==expectedNames and len(set(x["mobUUID"] for x in results))==5 and all(x["status"]=="PASS" and x["strictDetail"] and x["playerTicks"]>=80 and x["hp"]>0 for x in results) and "NIGHT275_SPECIAL SUMMARY pass=5 total=5 realControlledBehaviorOnly=true" in raw)
print(json.dumps(result,indent=2))
sys.exit(0 if result["pass"] else 1)
