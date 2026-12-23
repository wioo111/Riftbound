#!/bin/bash
set -euo pipefail -o noclobber
[[ ${1:-} == --root-approved ]]
cd "$(dirname "$0")"
p=/workspace/scratch/8b668d397669/qa-integrated-20261223/offline-46b0d0dc-full/riftstrata-0.19.1-candidate-complete.jar
d=/workspace/scratch/8b668d397669/qa-summon-261/v2/run/world
a=64646400-0000-4000-8000-000000000064
donor(){ (cd "$1";find . -type f ! -name session.lock -print0|sort -z|xargs -0 sha256sum)|sha256sum|cut -f1 -d' '; }
printf '%s  %s\n' 470e92b6d3022f26f5fa2434c75452a47016d095d2f8474b7505ac6e282c7be5 "$p" 8c832cc41d503511919ac63f15595dd92b135e09be22e0203846d681577928a2 court-warm/NEVER-SHIP-court64-warm-observer.jar 60ebfc6c3261f8fdc20acd1da6b58b466bdc7a8e42cced6681a532924d9e241e NEVER-SHIP-active64-observer.jar | sha256sum -c -
[[ $(donor "$d") == 2b494069611a67428d178272b35c3c491fea7b0596a1c83c5c892f18ef570d7f ]]
s=0; python -B court-warm/run_court_warm.py warm-470e "$p" | tee court-warm-470e.driver.log || s=$?
[[ $(donor "$d") == 2b494069611a67428d178272b35c3c491fea7b0596a1c83c5c892f18ef570d7f ]]
echo COURT_NATURAL_DONOR_UNCHANGED
[[ $s == 0 ]]
raw=court-warm/native-court64-warm-470e/terminal.raw.log
for dim in minecraft:overworld minecraft:the_nether minecraft:the_end riftstrata:far_rift; do grep -Fq "/$dim" "$raw"; done
u=$(sed -n "s/.*COURT64_END PASS armed natural Court FEINT uuid=\([a-f0-9-]*\) actualAge=[3-9] HP=.* player=$a.*/\1/p" "$raw")
[[ $u =~ ^[a-f0-9-]{36}$ ]]
d="$PWD/court-warm/native-court64-warm-470e/Route271"
before=$(donor "$d")
s=0; python -B run_active64.py court-cold-470e "$p" court cold "$d" "$u" "$a" | tee court-cold-470e.driver.log || s=$?
[[ $(donor "$d") == "$before" ]]
echo "COURT_CHAIN_DONOR_UNCHANGED $before"
exit "$s"
