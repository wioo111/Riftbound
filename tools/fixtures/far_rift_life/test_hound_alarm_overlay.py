"""Verify the alert overlay cannot change the existing Rift Hound decision code or other clips."""
import json
from pathlib import Path
import subprocess

ROOT=Path(__file__).resolve().parents[3]
BASE="cd619e1e857c8b0a2ddf216b91547a17a51c94d8ff29137b90639fd8cadf8672"  # exact #74 tree, portable across local and GitHub commits
JAVA="src/main/java/dev/riftbound/world/riftlife/RiftHound.java"
A="src/main/resources/assets/riftbound/"
ANIM=A+"animations/rift_hound.animation.json"
GEO=A+"geo/rift_hound.geo.json"

def before(path):
    return subprocess.check_output(["git","show",f"{BASE}:{path}"],cwd=ROOT,text=True)

def current(path):
    return (ROOT/path).read_text(encoding="utf-8")

def function(src,start,end):
    return src.split(start,1)[1].split(end,1)[0]

base=before(JAVA)
now=current(JAVA)
alarm='''                    // Acknowledge only this existing accepted relay, never ordinary aggro or a blocked attempt.
                    ally.triggerAnim("signal", "answer_alarm");
'''
assert now.count(alarm)==1
assert "ally.alarmDelay = 100;\n"+alarm+"                    if (++alerted == 2) break;" in now
for start,end in [
    ("static boolean canSpawn","@Override public void registerControllers"),
    ("static AttributeSupplier.Builder attributes","static boolean canSpawn"),
]:
    assert function(base,start,end)==function(now.replace(alarm,""),start,end)
print("All attack, spawn, selection, visibility, relay cap/cooldown, movement and disengagement source byte-identical after removing one cue.")

old_clips=json.loads(before(ANIM))["animations"]
new_clips=json.loads(current(ANIM))["animations"]
extra={k:v for k,v in new_clips.items() if k not in old_clips}
assert set(extra)=={"answer_alarm"}
assert {k:new_clips[k] for k in old_clips}==old_clips
signal=extra["answer_alarm"]
assert signal["loop"] is False and signal["animation_length"]==22/20
assert set(signal["bones"])=={"left_alert_ear","right_alert_ear","hackles"}
for channels in signal["bones"].values():
    assert channels["rotation"]["0.0"]==channels["rotation"]["1.1"]==[0,0,0]
    assert any(sum(abs(value) for value in key)>40 for key in channels["rotation"].values())
assert not set(signal["bones"]).intersection({bone for x in old_clips.values() for bone in x["bones"]})

def geometry(path):
    return {b["name"]:b for b in json.loads(path)["minecraft:geometry"][0]["bones"]}

old_bones=geometry(before(GEO))
new_bones=geometry(current(GEO))
def boxes(bones,select):
    return sorted(json.dumps({k:v for k,v in c.items() if k!="uv"},sort_keys=True)
                  for b in bones.values() if select(b) for c in b["cubes"])
assert boxes(old_bones,lambda b:True)==boxes(new_bones,lambda b: b["name"]!="hackles")
assert len(new_bones["hackles"]["cubes"])==3
print("Existing physical geometry unchanged (except three visible plates); 22-tick wave isolated to three new bones, original animation keys unchanged.")
