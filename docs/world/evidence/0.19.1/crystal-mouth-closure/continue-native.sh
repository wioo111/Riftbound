#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
if [[ -e native-B-native1 ]]; then echo "Refusing duplicate B-native1"; exit 3; fi
for tick in $(seq 1 220); do
  if [ -s native-A-native1/directory-cold.json ]; then break; fi
  if [ -s native-A-native1/receipt.json ] && grep -q '"failure": "' native-A-native1/receipt.json; then
    echo "A-stock failed; no B started"; exit 2
  fi
  sleep 1
done
python -B - <<'PY'
import json
from pathlib import Path
p=Path('native-A-native1')
r=json.loads((p/('receipt-corrected.json' if (p/'receipt-corrected.json').exists() else 'receipt.json')).read_text())
c=json.loads((p/'directory-cold.json').read_text())
assert r['arm']=='A' and r['exit']==0 and r['save_dimension_count']==4 and r['stop_eof'] and r['removed_tickets'] and r['failure'] is None
assert c['expectation']==False and not c['cold_directory_matches'] 
PY
go() {
  for i in $(seq 1 100); do
    m=$(awk '/MemAvailable/{print $2}' /proc/meminfo)
    if [ "${m:-0}" -ge 3670016 ]; then python -B run.py "$@"; return $?; fi
    sleep 1
  done
  echo "No launch: startup RAM minimum was not met"; return 1
}
go B native1 12001 false 0 .19 archived
go B native2 2029 true 3 .38 archived
