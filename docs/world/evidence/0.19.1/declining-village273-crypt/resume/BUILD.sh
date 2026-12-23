#!/usr/bin/env bash
set -euo pipefail
D=$(cd "$(dirname "$0")" && pwd); W=$(cd "$D/../../.." && pwd)
[[ ${1:-} == --lightweight-slot-allocated ]] || exit 2
B="$W/qa-integrated-20261223/offline-22f100b8-full"; A="$B/riftstrata-0.19.1-candidate-complete.jar"; M="$B/mapped.jar"
[[ $(sha256sum "$A"|cut -d' ' -f1) == f77dca6f67d957d7c19041aa9b93053542ec7b6813b2ca32041a52e36b4425e9 ]]
check(){ local m; m=$(awk '/^MemAvailable:/{print $2}' /proc/meminfo); ((m>=3670016)); }
check; sleep 2; check
J="$W/qa-common/jdk/jdk-17.0.21.1+2/bin"; T="$W/qa-common/compile/tools"; O="$D/build"
[[ ! -e "$D/observer.sha256" ]]
mkdir -p "$O/classes" "$O/observer/META-INF"; cp "$D/mods.toml" "$O/observer/META-INF/"
libs=("$M" "$W"/qa-common/compile/cp/*.jar); cp=$(IFS=:;printf '%s' "${libs[*]}")
"$J/javac" -J-Xmx310m -J-XX:ActiveProcessorCount=1 --release 17 -proc:none -encoding UTF-8 -cp "$cp" -d "$O/classes" "$D/LostVillageQA.java" >"$O/javac.log" 2>&1
cp -R "$O/classes/privateqa" "$O/observer/"
args=();for f in "${libs[@]}";do args+=(--lib "$f");done
(cd "$O/observer" && python -B -m zipfile -c "$O/observer-mapped.jar" *)
check
"$J/java" -Xmx330m -XX:ActiveProcessorCount=1 -jar "$T/renamer-2.0.4-all.jar" --input "$O/observer-mapped.jar" --output "$D/NEVER-SHIP-LostChart271.jar" --map "$T/mappings.tsrg" --threads 1 --disable-abstract-param "${args[@]}" >"$O/remap.log" 2>&1
sha256sum "$D/NEVER-SHIP-LostChart271.jar" | cut -d' ' -f1 > "$D/observer.sha256"
