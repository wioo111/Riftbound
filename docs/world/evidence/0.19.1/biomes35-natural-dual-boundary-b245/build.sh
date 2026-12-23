#!/usr/bin/env bash
set -euo pipefail
test "${1:-}" = --confirmed-light-slot
D=$(dirname "$(realpath "$0")")
C=qa-common/compile
S=qa-integrated-20261223/offline-62407f22-full
M="$S/mapped.jar"; P="$S/riftstrata-0.19.1-candidate-complete.jar"
echo "69070a1321b40c5314befaa28c1a130c9fb4bbd5690ee0587c285750ff14ce40  $M"|sha256sum -c
echo "b24535f0ca65caaec3efab5f711bb0225237595ded2ab26d9a2513d015d012b0  $P"|sha256sum -c
for _ in 1 2; do test "$(awk '/^MemAvailable:/ {print $2}' /proc/meminfo)" -ge 3670016; sleep .8;done
J=$(dirname "$(find qa-common/jdk -name javac -print -quit)")
test ! -e "$D/build"; mkdir -p "$D/build/classes"
"$J/javac" -J-Xmx350m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$M:$C/cp/*" -d "$D/build/classes" "$D/src/privateqa/boundary35/BoundaryWalk.java"
cp -R "$D/src/META-INF" "$D/src/pack.mcmeta" "$D/build/classes/"
"$J/jar" --create --file "$D/build/mapped.jar" -C "$D/build/classes" .
libs=(); for j in "$C"/cp/*.jar; do libs+=(--lib "$j"); done
"$J/java" -Xmx385m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" --input "$D/build/mapped.jar" --output "$D/build/NEVER-SHIP-BoundaryWalk61.jar" --names "$C/tools/mappings.tsrg" --lib "$M" "${libs[@]}" > "$D/build/srg.log" 2>&1
unzip -t "$D/build/NEVER-SHIP-BoundaryWalk61.jar"
sha256sum "$D/build/NEVER-SHIP-BoundaryWalk61.jar" | tee "$D/build/SHA256SUMS"
