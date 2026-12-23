#!/usr/bin/env bash
set -euo pipefail -o noclobber
b=/tmp/rift271-boss-worker/wall79-native-portal
prod=/workspace/scratch/8b668d397669/qa-integrated-20261223/offline-57d816cb-full-r2/riftstrata-0.19.1-candidate-complete.jar
source="$b/native-wall79-portal-cold-r8-7504/Route271"
run="$b/native-wall79-portal-cold-r9-7504"
log="$b/cold-r9-7504-driver.log"
p=7504f7fe19d8858cc70d8f6c0cad4f69af429774e8e202f1670cb16864a319fb
[[ ${1:-} == --check || ${1:-} == --root-approved ]]
printf '%s  %s\n' "$p" "$prod" bcb4f9926cc5b457b3e9d3e74a6c7bd95e474f093684752745487924af194c21 "$source/level.dat" 07fb7dd86e8ef3562b279572a6edd0960940a04c6f79d0f9666370c5b185a324 "$b/native-wall79-portal-cold-r8-7504/terminal.raw.log" | sha256sum -c -
(cd "$b"; sha256sum -c compact-r9-7504-probe.SHA256)
printf '%s  %s\n' 1b8a4cc3fc81b0e04d4452bdb0735e78c3a9e5cc314775df5467224ff381f8ba "$source/playerdata/79797900-0000-4000-8000-000000018961.dat" 473a91396737bb715339acb0a4f07112ac547963f4d3a9afb171f04dce90c5ea "$b/cold-r8-7504-driver.log" e6b454aa030558160970a406945da602af4b4b7f732e58d42892f64b72cbfcb4 "$b/compact-r7-cold/route12001.json" | sha256sum -c -
grep -Fq 'WALLPORTAL_ACTUAL_PATH_FROM_GENERATED_DOOR restoredActor=79797900-0000-4000-8000-000000018961 pos=(-228.58076825797218, 32.0, -26.50012654843023) expectedReturnSteps=95' "$b/cold-r8-7504-driver.log"
grep -Fq "TERMINAL {'passed': False, 'rc': 0, 'eof': True" "$b/cold-r8-7504-driver.log"
[[ ! -e "$run" && ! -e "$log" ]]
python -B - <<'PY'
import socket
with socket.socket() as s:s.bind(('127.0.0.1',25738))
PY
[[ $1 == --root-approved ]] || exit 0
for i in 1 2;do m=$(awk '/^MemAvailable:/{print $2}' /proc/meminfo);echo "MEMORY_GATE $m";test "$m" -ge 4400000 || exit 23;sleep 2;done
donor(){ (cd "$source";find . -type f ! -name session.lock -print0 | sort -z | xargs -0 sha256sum) | sha256sum; }
before=$(donor)
s=0
python -B "$b/run_portal_compact_r9.py" cold-r9-7504 "$prod" > "$log" 2>&1 || s=$?
after=$(donor)
cat "$log"
[[ $before == "$after" ]] || { echo "HOLD portal R8 donor mutated";exit 31; }
echo "SEALED_R8_DONOR_UNCHANGED $after"
[[ -f "$run/terminal.raw.log" ]] || exit "$((s==0?2:s))"
python -B "$b/check-cold-portal-r9.py" "$run/terminal.raw.log" "$log"
exit "$s"
