"""Test exact Java method bodies with deterministic adapters, outside the mod.

Requires Python 3 and a Java 17 'java' executable. From the repository root:
    python tools/fixtures/boss_replay/court_second_cue.py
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


p = "boss/courtlord/CourtLord.java"
src = (source / p).read_text(encoding="utf-8")
states = next(line.strip() for line in src.splitlines() if "FEINT=" in line and "FINALE=" in line)
aim = method(p, "static AimCue aimCue(")
impact = method(p, "static boolean impact(")
cue = method(p, "enum AimCue")
run(r"""
class Probe {
""" + states + cue + aim + impact + r"""
    public static void main(String[] args){
        int count=0;
        for(int state:new int[]{FEINT,FINALE,THRUST})for(int t=0;t<=80;t++){
            AimCue expected=state==FEINT&&t==9?AimCue.FEINT:state==FINALE&&t==7?AimCue.OPENING:state==FINALE&&t==29?AimCue.REPRISE:AimCue.NONE;
            boolean hit=state==THRUST&&t==7||state==FINALE&&(t==19||t==41);
            if(aimCue(state,t)!=expected||impact(state,t)!=hit||expected!=AimCue.NONE&&hit)
                throw new AssertionError("state "+state+" age "+t);
            count++;
        }
        if(!(AimCue.FEINT.pitch<AimCue.OPENING.pitch&&AimCue.OPENING.pitch<AimCue.REPRISE.pitch))throw new AssertionError("cue pitch");
        System.out.println(count+" phase/tick pairs passed (no Forge process)");
    }
}
""")
