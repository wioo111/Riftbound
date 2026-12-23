#!/bin/bash
set -euo pipefail -o noclobber
[[ ${1:-} == --check || ${1:-} == --root-approved ]]
cd "$(dirname "$0")"
p=/workspace/scratch/8b668d397669/qa-integrated-20261223/offline-1047bbfe-full/riftstrata-0.19.1-candidate-complete.jar
src=/tmp/rift271-boss-worker/matriarch64-stock/native-mat64-candidate2/Route271
u=6769967b-104e-4826-a1e8-821fa9c4d57e
a=64646401-0000-4000-8000-000000000064
donor(){ (cd "$1";find . -type f ! -name session.lock -print0|sort -z|xargs -0 sha256sum)|sha256sum|cut -f1 -d' '; }
check_actor(){ python -B - "$1" <<'PY'
from pathlib import Path
from read_entity import nbt
import gzip,sys
data=nbt(gzip.decompress(Path(sys.argv[1]).read_bytes()))
slot={x['Slot']:(x['id'],x['Count']) for x in data['Inventory']}
assert slot[1][0]=='minecraft:bow' and slot[3][0]=='minecraft:arrow'
print('ACTOR_ACTUAL NBT',data['UUID'],float(data['Health']),data['foodLevel'],data['Pos'],slot[1],slot[3],slot.get(4))
PY
}
printf '%s  %s\n' 98d39e2041c4a04246d5f798509b02368908c4570f542639f077497a3e99ff19 "$p" 5647aed28ab1348d9c88e501e386717a81ca3d02431ae340bfa51698da3c73e7 "${p%/*}/mapped.jar" |sha256sum -c -
sha256sum -c --quiet inputs.sha256
[[ $(donor "$src") == 55bfdfecf52db3f40fcdb966a0b7ee9ce8800e728e2273bbad6a784bc554e392 ]]
check_actor "$src/playerdata/$a.dat"
[[ $1 == --root-approved ]] || exit 0
sha256sum -c observer.sha256
r() { python -B run_active64.py "$1" "$p" mat "$2" "$3" "$u" "$a" 4 4; }
[[ ! -e native-active64-shell-warm-1047 && ! -e native-active64-shell-cold-1047 ]]
s=0;r shell-warm-1047 warm "$src" | tee warm.driver.log || s=$?
[[ $(donor "$src") == 55bfdfecf52db3f40fcdb966a0b7ee9ce8800e728e2273bbad6a784bc554e392 ]]
[[ $s == 0 ]]
d="$PWD/native-active64-shell-warm-1047/Route271"
python -B read_entity.py "$d/entities" "$u" > warm-typed-entity.json
python -B - <<'PY'
import json
[x]=json.load(open('warm-typed-entity.json'))
assert x['MatriarchShellBroken']==1 and 1<=x['MatriarchOpen']<=52 and 0<x['Health']<=82.56
print('ACTUAL_DISK_OPEN',x['MatriarchOpen'],x['Health'])
PY
check_actor "$d/playerdata/$a.dat"
before=$(donor "$d")
s=0;r shell-cold-1047 cold "$d" | tee cold.driver.log || s=$?
[[ $(donor "$d") == "$before" ]]
echo "CHAIN_DONOR_UNCHANGED $before"
[[ $s == 0 ]]
result=native-active64-shell-cold-1047/terminal.raw.log
timer=$(python -B -c "import json; print(json.load(open('warm-typed-entity.json'))[0]['MatriarchOpen'])")
grep -E "ACTIVE64_READ exactly $u .*phase=4 .*MatriarchOpen:$timer[,}]" "$result"
grep -F "ACTIVE64_OPEN_NATIVE_EXPIRES from=$timer " "$result"
python -B read_entity.py "native-active64-shell-cold-1047/Route271/entities" "$u" > cold-typed-entity.json
[[ $(cat cold-typed-entity.json) == '[]' ]]
sha256sum warm-typed-entity.json cold-typed-entity.json "$result"
