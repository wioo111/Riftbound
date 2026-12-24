#!/usr/bin/env bash
set -euo pipefail
D=$(cd "$(dirname "$0")"&&pwd); P=$(dirname "$D"); W=/workspace/scratch/8b668d397669
[[ "${1:-}" == --root-compile-slot && $# == 5 ]] || { echo 'usage: BUILD.sh --root-compile-slot mapped.jar map_sha production.jar prod_sha';exit 2; }
MAP=$(realpath "$2"); MSHA=$3; PROD=$(realpath "$4"); PSHA=$5
[[ "$MSHA" == c83ab02b75f5b4dd8b4d0653873995f99718e18db39301e32d5e63ee8be837ba && "$PSHA" == 54805db600e592e626e5ea0e66023682d00a904b96d5c282c793027896eb16bf ]]
echo "$MSHA  $MAP"|sha256sum -c; echo "$PSHA  $PROD"|sha256sum -c
J="$W/qa-common/jdk/jdk-17.0.21.1+2/bin"; C="$W/qa-common/compile"; O="$D/build"
check(){ local m; m=$(awk '/^MemAvailable:/{print $2}' /proc/meminfo);((m>=3670016));}
check;sleep 2;check; [[ ! -e "$O" ]]; mkdir -p "$O"/{production,observer/META-INF}
N="$P/new/src/main/java/dev/riftstrata"
"$J/javac" -J-Xmx380m -J-XX:ActiveProcessorCount=1 --release 17 -encoding UTF-8 -proc:none -cp "$MAP:$C/cp/*" -d "$O/production" "$N/Riftstrata.java" "$N/world/dungeon/FullIceTempleStructure.java" "$N/world/dungeon/FullIceSeamGuard.java" "$N/world/wayfinding/WayfindingTargets.java" > "$O/production-compile.log" 2>&1
check
"$J/javac" -J-Xmx310m -J-XX:ActiveProcessorCount=1 --release 17 -encoding UTF-8 -proc:none -cp "$O/production:$MAP:$C/cp/*" -d "$O/observer" "$D/FullIceDetachedProbe.java" > "$O/observer-compile.log" 2>&1
cp "$D/mods.toml" "$O/observer/META-INF/"
(cd "$O/production";python -B -m zipfile -c "$O/production-mapped.jar" *)
(cd "$O/observer";python -B -m zipfile -c "$O/observer-mapped.jar" *)
libs=();for f in "$MAP" "$C"/cp/*.jar;do libs+=(--lib "$f");done
check
"$J/java" -Xmx380m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" --input "$O/production-mapped.jar" --output "$O/production-srg.jar" --map "$C/tools/mappings.tsrg" --threads 1 "${libs[@]}" > "$O/production-remap.log" 2>&1
check
"$J/java" -Xmx330m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" --input "$O/observer-mapped.jar" --output "$O/NEVER-SHIP-observer.jar" --map "$C/tools/mappings.tsrg" --threads 1 "${libs[@]}" > "$O/observer-remap.log" 2>&1
python -B "$D/overlay.py" "$PROD" "$PSHA" "$MSHA"
