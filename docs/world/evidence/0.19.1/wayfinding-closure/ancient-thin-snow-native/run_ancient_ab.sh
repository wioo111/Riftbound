#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
f=qa-route271-gui
base=qa-gui-sequence/Full-route271-latest/instance/mods/riftstrata-0.19.1-candidate-complete.jar
patch=$f/ancient-locator-build/NEVER-SHIP-ancient-closure-B.jar
case "${1-}" in
 A) jar=$base; sha=484a53f67e8b4683f1c38e4edcf009b20076ef97980c702d6876d48a763aefc2; run=AncientA-484a53-12001;;
 B) jar=$patch; sha=38fbe1f85092621d0f5a3e6a5fc75c95a983752a49d403f0948631a926bcea10; run=AncientB-38fbe1-12001;;
 *) exit 64;;
esac
python3 "$f/run_locator.py" ancient_waystation "$jar" "$sha" "$f/$run" --spec "$f/native-spec-ancient_waystation.json" --port 25676 | tee "$f/$run.launch.log"
python3 - "$f/$run/receipt.json" "$1" <<'PY'
from pathlib import Path
import json,sys
d=json.loads(Path(sys.argv[1]).read_text())
assert d['exit']==0 and d['eof'] and len(d['dimensions'])==4 and d['forced_zero_readback']
goal='phase=ENTRANCE evidence=verified_ancient anchor=BlockPos{x=11, y=115, z=3070}' if sys.argv[2]=='B' else 'phase=AREA evidence=generated_structure_area'
assert all(goal in line for line in d['probe_results']) and d['probe_results']
print("ANCIENT NATIVE",sys.argv[2],"PASS",d['jar_sha'])
PY
