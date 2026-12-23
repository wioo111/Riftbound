#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
D=qa-abyss33-perf
C=qa-common/compile
J=$(find qa-common/jdk -name javac | head -1)
test ! -e "$D/NEVER-SHIP-AbyssPerf33.jar"
mkdir -p "$D/classes"
"$J" -J-Xmx300m -J-XX:ActiveProcessorCount=1 -proc:none \
 -cp "$C/cp/*" -d "$D/classes" "$D/src/privateqa/abyssperf/AbyssPerf.java"
cp -R "$D/src/META-INF" "$D/classes/"
"${J%javac}jar" --create --file "$D/mapped.jar" -C "$D/classes" .
set --
for i in "$C"/cp/*.jar; do set -- "$@" --lib "$i"; done
"${J%javac}java" -Xmx380m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" \
 --input "$D/mapped.jar" --output "$D/NEVER-SHIP-AbyssPerf33.jar" --names "$C/tools/mappings.tsrg" "$@" > "$D/remap.log" 2>&1
"${J%javac}jar" --list --file "$D/NEVER-SHIP-AbyssPerf33.jar"
sha256sum "$D/NEVER-SHIP-AbyssPerf33.jar"
