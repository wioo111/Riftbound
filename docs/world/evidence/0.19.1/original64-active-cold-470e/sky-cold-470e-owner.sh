#!/usr/bin/env bash
set -euo pipefail -o noclobber
b=/tmp/rift271-boss-worker/active64-470e
prod=/workspace/scratch/8b668d397669/qa-integrated-20261223/offline-46b0d0dc-full/riftstrata-0.19.1-candidate-complete.jar
d=/tmp/rift271-boss-worker/sky64-stock/native-sky64-cold3/Route271
a=64646402-0000-4000-8000-000000000064
e=624d47da-5c18-41fd-8828-6b893e177678
[[ ${1:-} == --check || ${1:-} == --root-approved ]]
printf '%s  %s\n' 470e92b6d3022f26f5fa2434c75452a47016d095d2f8474b7505ac6e282c7be5 "$prod" 60ebfc6c3261f8fdc20acd1da6b58b466bdc7a8e42cced6681a532924d9e241e "$b/NEVER-SHIP-active64-observer.jar" 6651b397a70531f2c5a3bfab5534e7f6c752b45ea2766ab32509b3e4a531143e "$d/level.dat" 3487a2635c0f8ee9d2b8483f0b7e0a28485f3f931ced713b2b5cd0a568eeb973 "$d/playerdata/$a.dat" 3f1537dcdc22ab923d6e0fa5d4aebe1d8272dc2e810d262efd250e9c87323e5b "$d/dimensions/riftstrata/far_rift/data/sky_whale.dat" | sha256sum -c -
printf '%s  %s\n' bdc172ed22ee657c258356561f4742aca3984c54e54778f3122aafd533e24185 "${prod%/*}/mapped.jar" | sha256sum -c -
( cd "$d"; sha256sum --quiet -c "$b/donor-files.sha256" )
grep -q "END PASS exact old loot physically picked up 7/2 distinct late natural repeat=$e subsequent genuine phases=\[0, 1, 2, 3, 4, 5\]" "$d/../terminal.raw.log"
log="$b/sky-cold-470e.driver.log"; raw="$b/native-active64-sky-cold-470e/terminal.raw.log"
[[ ! -e "$(dirname "$raw")" && ! -e "$log" ]]
python -B - <<'PY'
import socket
with socket.socket() as s:s.bind(('127.0.0.1',25725))
PY
[[ $1 == --root-approved ]] || exit 0
for i in 1 2;do m=$(awk '/^MemAvailable:/{print $2}' /proc/meminfo);echo "MEMORY_GATE $m";test "$m" -ge 4400000 || exit 23;sleep 2;done
donor(){ (cd "$d";find . -type f ! -name session.lock -print0|sort -z|xargs -0 sha256sum)|sha256sum; }
before=$(donor)
[[ ${before%% *} == $(sha256sum "$b/donor-files.sha256" | cut -d" " -f1) ]]
s=0; python -B "$b/run_active64.py" sky-cold-470e "$prod" sky cold "$d" "$e" "$a" >"$log" 2>&1 || s=$?
after=$(donor); cat "$log"; [[ $before == "$after" ]] || exit 31; echo "SEALED_DONOR_UNCHANGED $after"
[[ $s == 0 ]]
grep -E "ACTIVE64_READ exactly $e hp=83\.83999[0-9]* phase=3 " "$raw"
grep -F "ACTIVE64_REMOVE $e DISCARDED" "$raw"
grep -E "ACTIVE64_END PASS COLD sky uuid=$e restoredPhase=3 observedWithdraw=[0-9]+ removeTick=[0-9]+ nativeLoot=0 staleHarm=0" "$raw"
grep -F 'All dimensions are saved' "$raw" | tail -1
sha256sum "$raw"
