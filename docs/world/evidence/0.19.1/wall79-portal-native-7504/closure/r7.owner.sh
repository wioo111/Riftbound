#!/usr/bin/env bash
set -euo pipefail -o noclobber
b=/tmp/rift271-boss-worker/wall79-native-portal
prod=/workspace/scratch/8b668d397669/qa-integrated-20261223/offline-57d816cb-full-r2/riftstrata-0.19.1-candidate-complete.jar
source="$b/native-wall79-portal-compact-r6-7504/Route271"
run="$b/native-wall79-portal-cold-r7-7504"
log="$b/cold-r7-7504-driver.log"
p=7504f7fe19d8858cc70d8f6c0cad4f69af429774e8e202f1670cb16864a319fb
[[ ${1:-} == --check || ${1:-} == --root-approved ]]
printf '%s  %s\n' "$p" "$prod" 9256274155ef4bd8288aee589dbfd257868518d0c347c9eb441cfbc8e4a3da2a "$source/level.dat" f98da03d0d59e7a744a1019644a3ffd8f1ab5b0892d88695060e88dc11d4cad2 "$b/native-wall79-portal-compact-r6-7504/terminal.raw.log" | sha256sum -c -
(cd "$b"; sha256sum -c compact-r7-7504-probe.SHA256)
printf '%s  %s\n' 1a44292993f379c040a596a0405786d65162ffc5320a422d9276b1a4db092991 "$source/playerdata/79797900-0000-4000-8000-000000018961.dat" 910fb4f082941c7190d1bab1b2a2d1c2976821311b5e39ac0ab8a8296d063833 "$b/compact-r6-7504-driver.log" e6b454aa030558160970a406945da602af4b4b7f732e58d42892f64b72cbfcb4 "$b/compact-r7-cold/route12001.json" | sha256sum -c -
grep -Fq 'WALLPORTAL_NETHER_ARRIVAL same=79797900-0000-4000-8000-000000018961' "$b/compact-r6-7504-driver.log"
grep -Fq "TERMINAL {'passed': False, 'rc': 0, 'eof': True" "$b/compact-r6-7504-driver.log"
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
python -B "$b/run_portal_compact_r7.py" cold-r7-7504 "$prod" > "$log" 2>&1 || s=$?
after=$(donor)
cat "$log"
[[ $before == "$after" ]] || { echo "HOLD portal R6 donor mutated";exit 31; }
echo "SEALED_R6_DONOR_UNCHANGED $after"
[[ -f "$run/terminal.raw.log" ]] || exit "$((s==0?2:s))"
python -B "$b/check-cold-portal-r7.py" "$run/terminal.raw.log" "$log"
exit "$s"
