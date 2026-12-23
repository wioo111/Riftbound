#!/usr/bin/env bash
set -euo pipefail -o noclobber
b=/tmp/rift271-boss-worker/wall79-native-portal
prod=/workspace/scratch/8b668d397669/qa-integrated-20261223/offline-57d816cb-full-r2/riftstrata-0.19.1-candidate-complete.jar
source="$b/native-wall79-portal-cold-r7-7504/Route271"
run="$b/native-wall79-portal-cold-r8-7504"
log="$b/cold-r8-7504-driver.log"
p=7504f7fe19d8858cc70d8f6c0cad4f69af429774e8e202f1670cb16864a319fb
[[ ${1:-} == --check || ${1:-} == --root-approved ]]
printf '%s  %s\n' "$p" "$prod" 0803d604b5c2f267cfa947a621355f710fece3e12d7c45704e157e5101c90285 "$source/level.dat" 0818057eb0c5b9d300ed0c1060e612c28de6132ac507b17a1b743ad1f3a83784 "$b/native-wall79-portal-cold-r7-7504/terminal.raw.log" | sha256sum -c -
(cd "$b"; sha256sum -c compact-r8-7504-probe.SHA256)
printf '%s  %s\n' 6f7b17da8e60015d39d1093d6d7972785635dacdc80f030a40ca4cd17f947c8c "$source/playerdata/79797900-0000-4000-8000-000000018961.dat" 24c37edde65bc1298f30b115f2f055d298a1cb16e37830051732052e634e6a83 "$b/cold-r7-7504-driver.log" e6b454aa030558160970a406945da602af4b4b7f732e58d42892f64b72cbfcb4 "$b/compact-r7-cold/route12001.json" | sha256sum -c -
grep -Fq 'WALLPORTAL_WALK_OUT index=95 feet=(-228.58076825797218, 32.0, -26.50012654843023) hp=9.833334' "$b/cold-r7-7504-driver.log"
grep -Fq "TERMINAL {'passed': False, 'rc': 0, 'eof': True" "$b/cold-r7-7504-driver.log"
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
python -B "$b/run_portal_compact_r8.py" cold-r8-7504 "$prod" > "$log" 2>&1 || s=$?
after=$(donor)
cat "$log"
[[ $before == "$after" ]] || { echo "HOLD portal R7 donor mutated";exit 31; }
echo "SEALED_R7_DONOR_UNCHANGED $after"
[[ -f "$run/terminal.raw.log" ]] || exit "$((s==0?2:s))"
python -B "$b/check-cold-portal-r8.py" "$run/terminal.raw.log" "$log"
exit "$s"
