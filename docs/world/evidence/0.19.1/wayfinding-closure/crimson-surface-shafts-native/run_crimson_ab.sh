#!/bin/bash
# Run explicitly after root assigns a slot. Three separate cold children, sequential only.
set -euo pipefail
cd "$(dirname "$0")/.."
f=qa-route271-gui
base=qa-gui-sequence/Full-route271-latest/instance/mods/riftstrata-0.19.1-candidate-complete.jar
patch=$f/crimson-locator-build/NEVER-SHIP-crimson-closure-B.jar
a=484a53f67e8b4683f1c38e4edcf009b20076ef97980c702d6876d48a763aefc2
b=8496477453488fb7a4addec5e8589a77fd39653b69cf673458a002e12513dffd
arm=${1:?A, B or blocked required; no launch without deliberate phase}
case "$arm" in
 A) jar=$base; sha=$a; seed=948123; run=CrimsonA-484a53-948123;;
 B) jar=$patch; sha=$b; seed=948123; run=CrimsonB-849647-948123;;
 blocked) jar=$patch; sha=$b; seed=12001; run=CrimsonB-849647-blocked-12001;;
 *) exit 64;;
esac
[[ $(awk '/^MemAvailable:/{print $2}' /proc/meminfo) -ge 3670016 ]] || { echo "preflight insufficient, no launch"; exit 75; }
python3 "$f/run_locator.py" crimson_nest "$jar" "$sha" "$f/$run" --spec "$f/native-spec-crimson-$seed.json" --port 25676 | tee "$f/$run.launch.log"
python3 - "$f/$run/receipt.json" "$arm" <<'PY'
from pathlib import Path
import sys,json
d=json.loads(Path(sys.argv[1]).read_text())
assert d['exit']==0 and d['eof'] and len(d['dimensions'])==4 and d['forced_zero_readback']
expect='phase=ENTRANCE evidence=verified_crimson anchor=BlockPos{x=-274, y=64, z=1316}' if sys.argv[2]=='B' else 'phase=AREA evidence=generated_structure_area'
assert all(expect in p for p in d['probe_results']) and d['probe_results']
print("CRIMSON NATIVE",sys.argv[2],"PASS",d['jar_sha'])
PY
