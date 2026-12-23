#!/usr/bin/env bash
set -euo pipefail
test "${1:-}" = --confirmed-light-slot
D=$(dirname "$(realpath "$0")")
C=qa-common/compile
S=/tmp/rift-watchtower-final-build
M="$S/mapped.jar"; P="$S/PRIVATE-IMMERSION-b7952dce-complete.jar"
echo "e4ec7bacd549d988a0d6f8f45d8f319fa66e790c9b0a8b98f93a15677ade3a64  $M"|sha256sum -c
echo "bd5be8d14dc42110fe46610b27e9539c35746700405dd173495325a5c5a530d8  $P"|sha256sum -c
for _ in 1 2; do test "$(awk '/^MemAvailable:/ {print $2}' /proc/meminfo)" -ge 3670016; sleep .8;done
J=$(dirname "$(find qa-common/jdk -name javac -print -quit)")
test ! -e "$D/build"; mkdir -p "$D/build/classes"
"$J/javac" -J-Xmx350m -J-XX:ActiveProcessorCount=1 -proc:none -cp "$M:$C/cp/*" -d "$D/build/classes" "$D/src/privateqa/natural61/NaturalSurvey.java"
cp -R "$D/src/META-INF" "$D/src/pack.mcmeta" "$D/build/classes/"
"$J/jar" --create --file "$D/build/mapped.jar" -C "$D/build/classes" .
libs=(); for j in "$C"/cp/*.jar; do libs+=(--lib "$j"); done
"$J/java" -Xmx385m -XX:ActiveProcessorCount=1 -jar "$C/tools/renamer-2.0.4-all.jar" --input "$D/build/mapped.jar" --output "$D/build/NEVER-SHIP-NaturalSurvey61.jar" --names "$C/tools/mappings.tsrg" --lib "$M" "${libs[@]}" > "$D/build/srg.log" 2>&1
unzip -t "$D/build/NEVER-SHIP-NaturalSurvey61.jar"
sha256sum "$D/build/NEVER-SHIP-NaturalSurvey61.jar" | tee "$D/build/SHA256SUMS"
