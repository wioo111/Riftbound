#!/usr/bin/env bash
set -euo pipefail
test "${1:-}" = --confirmed-light-slot
D=$(dirname "$(realpath "$0")")
C=qa-common/compile
S=immersion-spec-20261224/qa-77c836e7
M="$S/mapped.jar"; P="$S/PRIVATE-IMMERSION-77c836e7-complete.jar"
echo "51664c947f075c3471ee0b35898a48b68173fb58a48b1eac645fd7fc3bedcaa3  $M"|sha256sum -c
echo "a1ff7a0eaf2906b98ae41c277d770f479d1e3767b1a73c3049c6ae6d9a89271a  $P"|sha256sum -c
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
