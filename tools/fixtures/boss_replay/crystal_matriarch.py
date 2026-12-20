"""Test exact Java method bodies with deterministic adapters, outside the mod.

Requires Python 3 and a Java 17 'java' executable. From the repository root:
    python tools/fixtures/boss_replay/crystal_matriarch.py
These small tests do not start Forge or Minecraft or test audiovisual output.
"""
import argparse
import re
import subprocess
import tempfile
from pathlib import Path

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--root", default=".", type=Path)
parser.add_argument("--java", default="java")
args = parser.parse_args()
source = args.root / "src/main/java/dev/riftstrata"

def method(path, signature):
    src = (source / path).read_text(encoding="utf-8")
    found = list(re.finditer(re.escape(signature), src))
    if len(found) != 1:
        raise ValueError(f"{path}: expected exactly one {signature}")
    start = found[0].start()
    opening = src.index("{", start)
    depth = 1
    for i in range(opening+1, len(src)):
        if src[i] == "{":
            depth += 1
        elif src[i] == "}":
            depth -= 1
        if depth == 0:
            return src[start:i+1]
    raise ValueError(f"{path}: could not extract {signature}")

def run(java):
    with tempfile.TemporaryDirectory(prefix="riftstrata-boss-probe-") as tmp:
        path = Path(tmp) / "Probe.java"
        path.write_text(java, encoding="utf-8")
        result = subprocess.run([args.java, "--source", "17", str(path)], check=True, timeout=45)
        assert result.returncode == 0

body = method("matriarch/CrystalMatriarch.java", "@Override public void die(")
run(r"""
class Probe {
    enum Pose { STANDING, DYING }
    static class DamageSource {}
    static class Parent {
        boolean cancel;
        Pose pose=Pose.STANDING;
        Pose getPose(){return pose;}
        int calls;
        public void die(DamageSource source) {
            calls++;
            if(!cancel) pose=Pose.DYING;
        }
    }
    static class Matriarch extends Parent {
        static final int DEAD=6;
        int action=3, cleared, entered;
        class Bar { float progress=.625f; int changes; void setProgress(float amount){progress=amount;changes++;} }
        Bar bar=new Bar();
        void clearAttack(){cleared++;}
        void enter(int state){action=state;entered++;}
""" + body + r"""
    }
    static int count;
    static void check(boolean ok){if(!ok)throw new AssertionError("Case "+(count+1));count++;}
    public static void main(String[] a){
        var m=new Matriarch();var s=new DamageSource();
        m.cancel=true;m.die(s);check(m.pose==Pose.STANDING&&m.action==3&&m.cleared==0&&m.entered==0&&m.bar.progress==.625f&&m.bar.changes==0);
        m.cancel=false;m.die(s);check(m.pose==Pose.DYING&&m.action==6&&m.cleared==1&&m.entered==1&&m.bar.progress==0&&m.bar.changes==1);
        m.die(s);check(m.cleared==1&&m.entered==1&&m.bar.changes==1&&m.calls==3);
        System.out.println(count+" Crystal Matriarch method cases passed (no Forge process)");
    }
}
""")
