#!/usr/bin/env bash
set -euo pipefail
[[ ${1:-} == --root-approved ]]
D=$(cd "$(dirname "$0")"&&pwd); W=/workspace/scratch/8b668d397669
P=/tmp/rift-final-production-build/8f4f4d9b9d6a791e559667c99647e45e3472562d9a2401449c72d75d3a35923c
M="$P/mapped.jar"
[[ $(sha256sum "$M"|cut -d' ' -f1) == c83ab02b75f5b4dd8b4d0653873995f99718e18db39301e32d5e63ee8be837ba ]]
check(){ local m; m=$(awk '/^MemAvailable:/{print $2}' /proc/meminfo); ((m>=3670016)); }
check; sleep 2; check
[[ $(df -BM --output=avail /tmp|tail -1|tr -dc 0-9) -ge 170 ]]
J="$W/qa-common/jdk/jdk-17.0.21.1+2/bin"; T="$W/qa-common/compile/tools"; O="$D/build"
[[ ! -e "$O" ]]; mkdir -p "$O/observer/META-INF"
cp "$W/qa-events-20261223/r4/classes/META-INF/mods.toml" "$O/observer/META-INF/"
libs=("$M" "$W"/qa-common/compile/cp/*.jar); cpstr=$(IFS=:;printf '%s' "${libs[*]}")
"$J/javac" -J-Xmx310m -J-XX:ActiveProcessorCount=1 --release 17 -proc:none -encoding UTF-8 -cp "$cpstr" -d "$O/observer" "$D/HoundAlarmNative.java" >"$O/observer-javac.log" 2>&1
(cd "$O/observer" && python -B -m zipfile -c "$O/observer-mapped.jar" *)
args=();for f in "${libs[@]}";do args+=(--lib "$f");done
check
"$J/java" -Xmx330m -XX:ActiveProcessorCount=1 -jar "$T/renamer-2.0.4-all.jar" --input "$O/observer-mapped.jar" --output "$O/observer-remapped.jar" --map "$T/mappings.tsrg" --threads 1 --disable-abstract-param "${args[@]}" >"$O/observer-remap.log" 2>&1
sha256sum "$O/observer-remapped.jar"
