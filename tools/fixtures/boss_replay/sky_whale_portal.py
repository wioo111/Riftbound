"""Test exact Java method bodies with deterministic adapters, outside the mod.

Requires Python 3 and a Java 17 'java' executable. From the repository root:
    python tools/fixtures/boss_replay/sky_whale_portal.py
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


guard = method("boss/skywhale/SkyWhale.java", "static boolean allowsNativePortal(")
run(r"""
class Probe {
""" + guard + r"""
    public static void main(String[] args){
        for(int flags=0;flags<8;flags++){
            boolean vanilla=(flags&1)!=0, managed=(flags&2)!=0, realm=(flags&4)!=0;
            boolean expected=(flags==1 || flags==3 || flags==5);
            if(allowsNativePortal(vanilla,managed,realm)!=expected) throw new AssertionError("Flags "+flags);
        }
        System.out.println("8 managed portal cases passed; no server started");
    }
}
""")
