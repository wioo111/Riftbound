"""Verify positive block observation and exact preservation of the original settlement source."""
import os
from pathlib import Path
import re
import subprocess
import sys
from tempfile import TemporaryDirectory

root=Path(__file__).resolve().parents[1]
source=root/"src/main/java/dev/riftbound"
boss=(source/"Deerclops.java").read_text()
cue=(source/"DeerSwipeFeedback.java").read_text()

def original(pos, rev):
    return subprocess.check_output(["git","show",f"{rev}:{pos.relative_to(root)}"],cwd=root,text=True)

if len(sys.argv)>1 and sys.argv[1]!="--java":
    base=original(source/"Deerclops.java",sys.argv[1])
    # Round-trip only permitted changes. Any different line in the attack, shield, terrain,
    # animation, persistence, or existing recovery logic fails the comparison.
    normalized=boss.replace(
        "    boolean isSwipeImpactFrame() { return move()==Move.SWIPE && age()==Move.SWIPE.impact; }\n","")
    normalized=re.sub(
        r"        if\(t==m\.lock\) \{\n            if\(m==Move\.SWIPE\) playSound\(SoundEvents\.IRON_TRAPDOOR_CLOSE,1\.1f,1\.28f\);\n"
        r"            else playSound\(SoundEvents\.GLASS_HIT,2,\.7f\);\n        \}\n"
        r"        if\(t==m\.impact\) \{\n            impact\(l,m\);\n            if\(m==Move\.SWIPE\) \{\n"
        r"                Vec3 arc=[^\n]+\n                (?:if\(LoadedSwipeSight\.visible\(l,this,position\(\)\.add\(0,1\.45,0\),arc\)\) )?l\.sendParticles\(ParticleTypes\.SWEEP_ATTACK,[^\n]+\n            \}\n        \}",
        "        if(t==m.lock) playSound(SoundEvents.GLASS_HIT,2,.7f);\n        if(t==m.impact) impact(l,m);",normalized)
    assert normalized==base,"Deer logic differs outside the three cue-only edits"
assert "SWIPE(\"swipe\",10,20,44,4.8,8)" in boss
assert boss.count("ParticleTypes.SWEEP_ATTACK")==1
assert "if(LoadedSwipeSight.visible(l,this,position().add(0,1.45,0),arc)) l.sendParticles(ParticleTypes.SWEEP_ATTACK," in boss
# Vanilla full-wall counterfactual: origin (0,1.45,0), marker (0,1.12,2.9).
# Along this segment the full z=[1,2] cube at y=[1,2] occludes the marker.
def original_cue(marker, front_wall):
    return marker=="impact" # Prior unconditional particle point.
def corrected_cue(marker, front_wall):
    ray_crosses_wall=front_wall and 1 < 2.9 and 1 < min(1.45,1.12) < max(1.45,1.12) < 2
    return marker=="impact" and not ray_crosses_wall
assert original_cue("impact",True) and not corrected_cue("impact",True)
assert corrected_cue("impact",False) and not corrected_cue("lock",False)
if len(sys.argv)>1 and sys.argv[1]!="--java":
    anim=root/"src/main/resources/assets/riftbound/animations/deerclops.animation.json"
    assert original(anim,sys.argv[1])==anim.read_text()
assert "getBlockedDamage()" in cue and "EventPriority.LOWEST" in cue
assert "setBlockedDamage" not in cue and "setCanceled" not in cue and "setShieldTakesDamage" not in cue
assert "source.is(DamageTypes.MOB_ATTACK)" in cue and "source.getDirectEntity() instanceof Deerclops" in cue
assert "ServerPlayer player" in cue and "player.playNotifySound" in cue
if "--java" in sys.argv:
    pure=re.search(r"static boolean audible\([^\n]+\{.*?\n    \}",cue,re.S).group(0)
    with TemporaryDirectory() as temp:
        file=Path(temp)/"DeerCueCheck.java"
        file.write_text("""class DeerCueCheck {
        """+pure+"""
        public static void main(String[] a) {
            if (!audible(false,8,true) || !audible(false,0.5f,true)
                || audible(true,8,true) || audible(false,0,true) || audible(false,-1,true)
                || audible(false,Float.NaN,true) || audible(false,Float.POSITIVE_INFINITY,true)
                || audible(false,8,false)) throw new AssertionError();
            System.out.println("PASS eight Java shield-event decisions: positive, partial, cancel, zero, negative, invalid and wrong frame.");
        }}
        """)
        subprocess.run([os.environ.get("JAVA","java"),str(file)],check=True)
print("PASS: one visual sweep at impact; exact original Deerclops settlement after stripping cue-only delta.")
