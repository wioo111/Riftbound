#!/bin/bash
set -euo pipefail -o noclobber
[[ ${1:-} == --root-compile-slot ]]
b="$(cd "$(dirname "$0")" && pwd)"
w=/workspace/scratch/8b668d397669
d="$w/qa-integrated-20261223/offline-8711bfb3-full"
echo "b8a8af496813d41cbafeb87b3e4330a74abb2bc1f49d2d9c9af87ffafbbedcbb  $d/riftstrata-0.19.1-candidate-complete.jar"|sha256sum -c -
echo "ef1932f721de053b60b857742800cd4becc4c5cb2303eb31798c84edd2c134d7  $d/mapped.jar"|sha256sum -c -
(cd "$b";sha256sum --quiet -c inputs.sha256)
for n in 1 2;do m=$(awk '/^MemAvailable:/{print $2}' /proc/meminfo);echo "$m";test "$m" -ge 3670016 || exit 23;sleep 1;done
j="$w/qa-common/jdk/jdk-17.0.21.1+2/bin"; t="$w/qa-common/compile/tools"
cl="$b/classes";mkdir -p "$cl/META-INF"
cp "/tmp/rift271-boss-worker/weapon52/classes/META-INF/mods.toml" "$cl/META-INF/"
libs=("$d/mapped.jar" "$w"/qa-common/compile/cp/*.jar); cp=$(IFS=:;echo "${libs[*]}")
"$j/javac" -J-Xmx170m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$cp" -d "$cl" "$b/MoonCombatNative.java" > "$b/javac.log" 2>&1
(cd "$cl"; python -B -m zipfile -c "$b/mapped.jar" *)
args=();for f in "${libs[@]}";do args+=(--lib "$f");done
"$j/java" -Xmx250m -XX:ActiveProcessorCount=1 -jar "$t/renamer-2.0.4-all.jar" --input "$b/mapped.jar" --output "$b/NEVER-SHIP-Rail36ColdArchive.jar" --map "$t/mappings.tsrg" --threads 1 "${args[@]}" >"$b/art.log" 2>&1
(cd "$b"; unzip -tq NEVER-SHIP-Rail36ColdArchive.jar; sha256sum NEVER-SHIP-Rail36ColdArchive.jar > observer.sha256;cat observer.sha256)
